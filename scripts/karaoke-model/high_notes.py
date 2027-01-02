"""Trains the small network that finds the voice above the karaoke model's range. Usage: high_notes.py <shared/src> <songs>

<songs> holds <name>.mix.raw and <name>.voice.raw for every song, 16-bit stereo at 44.1 kHz. Writes HighNoteWeights.kt.
It first prints the result on songs that the network was not trained with. Needs numpy, onnxruntime and torch. The inputs
must match HighNotes.kt.
"""

import base64
import pathlib
import sys

import numpy as np
import onnxruntime as ort
import torch

TRANSFORM, HOP, MODEL_TRANSFORM, COLUMNS = 4096, 1024, 6144, 128
ROWS = 121
CONTEXT = MODEL_TRANSFORM // 2
INPUT = ROWS * HOP + 2 * CONTEXT
HIDDEN = 32

# Removing music counts more than leaving voice, because missing hi-hats are easier to hear than a faint "s".
MUSIC_WEIGHT = 4.0

# The model's range in its own bins and in the mask's.
SIZES = {
    "FULL": (896, [93, 186, 279, 372, 426, 480, 536, 592], [592, 694, 796, 898, 1000, 1102, 1204, 1306, 1408]),
    "LIGHT": (640, [93, 186, 279, 372, 426], [426, 508, 592, 694, 796, 898, 1000, 1102, 1204, 1306, 1408]),
}


def separate(session, samples, bins):
    """The voice in INPUT samples, as VocalSeparator finds it."""
    window = np.hanning(MODEL_TRANSFORM + 1)[:-1].astype(np.float32)
    padded = np.pad(samples, ((CONTEXT, CONTEXT), (0, 0)), "reflect")
    frames = np.stack([padded[i * HOP : i * HOP + MODEL_TRANSFORM] * window[:, None] for i in range(COLUMNS)])
    spectrum = np.fft.rfft(frames, axis=1)[:, :bins]
    spectrum[:, :3] = 0
    parts = np.stack([spectrum[..., 0].real, spectrum[..., 0].imag, spectrum[..., 1].real, spectrum[..., 1].imag])
    left, left_i, right, right_i = session.run(None, {"input": parts.transpose(0, 2, 1)[None].astype(np.float32)})[0][0]
    full = np.zeros((COLUMNS, MODEL_TRANSFORM // 2 + 1, 2), np.complex64)
    full[:, 1:bins] = np.stack([left + 1j * left_i, right + 1j * right_i], -1).transpose(1, 0, 2)[:, 1:]
    voice = np.zeros_like(padded)
    for i, frame in enumerate(np.fft.irfft(full, axis=1) * window[:, None] * 1.035 / (6 * 0.375)):
        voice[i * HOP : i * HOP + MODEL_TRANSFORM] += frame
    return voice[CONTEXT:-CONTEXT]


def spectra(samples):
    window = np.sin(np.pi * (np.arange(TRANSFORM) + 0.5) / TRANSFORM)
    starts = range(CONTEXT - HOP - TRANSFORM // 2, INPUT - TRANSFORM + 1, HOP)
    return np.fft.rfft(np.stack([samples[i : i + TRANSFORM] * window[:, None] for i in starts]), axis=1)


def bands(power, edges):
    return np.stack([power[:, a:b].sum(1) for a, b in zip(edges[:-1], edges[1:])], 1)


def power(spectrum):
    return (np.abs(spectrum) ** 2).sum(2)


def level(power):
    return np.log10(power + 1e-5)


def rows(session, mix, voice, bins, heard, unheard):
    """Inputs, and the power of the real voice and music, for every row of a song."""
    result = []
    frames = len(mix)
    for start in range(0, frames, ROWS * HOP):
        indices = np.arange(start - CONTEXT, start - CONTEXT + INPUT)
        outside = (indices < 0) | (indices >= frames)
        piece, singer = (np.where(outside[:, None], 0, x[np.clip(indices, 0, frames - 1)]) for x in (mix, voice))
        total, found, real = spectra(piece), spectra(separate(session, piece, bins)), spectra(singer)
        # Rows -1 to ROWS + 1 of the piece. The one before the first is used twice.
        middle = np.arange(1, ROWS + 1)
        sung, rest = bands(power(found), heard)[middle], bands(power(total - found), heard)[middle]
        reference = level(sung.sum(1) + rest.sum(1))[:, None]
        everything = bands(power(total), unheard)
        common = bands(2 * (total[..., 0] * total[..., 1].conj()).real, unheard)[middle] / (everything[middle] + 1e-9)
        now, before, after = (level(everything[np.maximum(middle + i, 0)]) for i in (0, -2, 2))
        inputs = [level(sung) - reference, level(rest) - reference, now - reference, common, before - now, after - now]
        keep = min(ROWS, (frames - start) // HOP)
        row = np.concatenate(inputs, 1), bands(power(real), unheard), bands(power(total - real), unheard)
        result.append([row[0][:keep], row[1][middle][:keep], row[2][middle][:keep]])
    return [np.concatenate(x).astype(np.float32) for x in zip(*result)]


def train(inputs, ideal, weight):
    torch.manual_seed(0)
    network = torch.nn.Sequential(
        torch.nn.Linear(inputs.shape[1], HIDDEN), torch.nn.ReLU(), torch.nn.Linear(HIDDEN, ideal.shape[1]), torch.nn.Sigmoid()
    )
    optimizer = torch.optim.AdamW(network.parameters(), 2e-3, weight_decay=0.05)
    schedule = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, 30)
    for _ in range(30):
        for batch in torch.randperm(len(inputs)).split(256):
            error = network(inputs[batch]) - ideal[batch]
            loss = (weight[batch] * torch.where(error > 0, MUSIC_WEIGHT, 1.0) * error**2).mean()
            optimizer.zero_grad()
            loss.backward()
            optimizer.step()
        schedule.step()
    return network


def report(name, shares, voice, music, song):
    """Averages over songs, in dB."""
    left = (1 - shares) ** 2
    results = []
    for i in np.unique(song):
        v, m, gain = voice[song == i], music[song == i], left[song == i]
        if v.sum() > 1e-4 and m.sum() > 1e-4:
            loud = m.sum(1) >= np.quantile(m.sum(1), 0.9)
            results.append([(gain * v).sum() / v.sum(), (gain * m).sum() / m.sum(), (gain * m)[loud].sum() / m[loud].sum()])
    results = 10 * np.log10(np.array(results) + 1e-6)
    print(f"{name}: voice {results[:, 0].mean():.1f}, music {results[:, 1].mean():.1f}, loudest music {results[:, 2].mean():.1f},"
          f" in the worst tenth of songs {np.percentile(results[:, 2], 10):.1f}")


def encode(array):
    """16-bit whole numbers in Base64, and what one step is worth."""
    step = float(np.abs(array).max()) / 32767
    text = base64.b64encode(np.round(array / step).astype("<i2").tobytes()).decode()
    lines = " +\n            ".join(f'"{text[i : i + 110]}"' for i in range(0, len(text), 110))
    return f"{step:.9e}f,\n            {lines},"


def main():
    root, songs = pathlib.Path(sys.argv[1]), sorted(pathlib.Path(sys.argv[2]).glob("*.mix.raw"))
    resources = root / "jvmSharedMain/resources/karaoke"
    model = b"".join((resources / f"{name}.onnx").read_bytes() for name in ("vocals", "layers32"))
    session = ort.InferenceSession(model)
    source = ["package com.metrolist.shared.karaoke", "", "// Written by scripts/karaoke-model/high_notes.py."]
    for size, (bins, heard, unheard) in SIZES.items():
        data = []
        for path in songs:
            mix, voice = (
                np.fromfile(file, "<i2").reshape(-1, 2).astype(np.float32) / 32768
                for file in (path, path.with_name(path.name.replace(".mix.", ".voice.")))
            )
            frames = min(len(mix), len(voice))
            data.append(rows(session, mix[:frames], voice[:frames], bins, heard, unheard))
        song = np.concatenate([[i] * len(rows[0]) for i, rows in enumerate(data)])
        inputs, voice, music = (np.concatenate(x) for x in zip(*data))
        weight = (voice + music) ** 0.5
        for i in np.unique(song):
            weight[song == i] /= weight[song == i].mean() + 1e-3
        mean, spread = inputs.mean(0), inputs.std(0) + 1e-3
        tensors = [torch.tensor(x.astype(np.float32)) for x in ((inputs - mean) / spread, voice / (voice + music + 1e-9), weight)]
        shares = np.zeros_like(voice)
        for part in range(3):
            unseen = song % 3 == part
            network = train(*(x[torch.tensor(~unseen)] for x in tensors))
            with torch.no_grad():
                shares[unseen] = network(tensors[0][torch.tensor(unseen)]).numpy()
        report(f"{size}, songs it has not heard", shares, voice, music, song)
        network = train(*tensors)
        first, second = ([x.detach().numpy() for x in network[i].parameters()] for i in (0, 2))
        # The network then takes the inputs as they are.
        layers = [first[0] / spread, first[1] - first[0] @ (mean / spread), *second]
        source += ["", f"internal val {size}_HIGH_NOTES =", "    HighNotes(", f"        heard = intArrayOf({', '.join(map(str, heard))}),"]
        source += [f"        unheard = intArrayOf({', '.join(map(str, unheard))}),"]
        for name, layer in zip(("inputWeights", "inputOffsets", "outputWeights", "outputOffsets"), layers):
            source += [f"        {name} =", "            decode(", f"            {encode(layer)}", "            ),"]
        source += ["    )"]
    (root / "commonMain/kotlin/com/metrolist/shared/karaoke/HighNoteWeights.kt").write_text("\n".join(source) + "\n")


if __name__ == "__main__":
    main()
