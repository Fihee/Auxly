"""Fills a profile with downloaded songs. YouTube refuses to stream to data centers without a sign-in, so the
test plays files from disk. Details come from YouTube Music, sound from the MUSDB18-7 research excerpts."""
import json
import subprocess
import sys
import time
import urllib.request
import zipfile
from pathlib import Path

import imageio_ffmpeg
import numpy as np

RATE = 48000
SONGS = [("Kathang Isip", "Ben&Ben"), ("Mundo", "IV of Spades"), ("Through the Night", "IU"), ("Blinding Lights", "The Weeknd")]


def decode(path, stream):
    raw = subprocess.run(
        [imageio_ffmpeg.get_ffmpeg_exe(), "-v", "error", "-i", str(path), "-map", f"0:{stream}", "-ar", str(RATE), "-ac", "2", "-f", "f32le", "-"],
        check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype="<f4").reshape(-1, 2)


def prepare(work):
    """Returns the songs and the separate voice and music of the sound used for each."""
    from ytmusicapi import YTMusic
    url = "https://github.com/sigsep/sigsep-mus-db/releases/download/v0.4.0/MUSDB18-7-STEMS.zip"
    target = work / "stems.zip"
    request = urllib.request.Request(url, headers={"User-Agent": "auxly-test/1.0"})
    for attempt in range(4):
        try:
            r = urllib.request.urlopen(request, timeout=120)
            break
        except OSError as e:
            print("sound download:", e)
            time.sleep(15 * (attempt + 1))
    with r, open(target, "wb") as f:
        while chunk := r.read(1 << 20):
            f.write(chunk)
    with zipfile.ZipFile(target) as z:
        z.extractall(work / "stems")
    clips = []
    for path in sorted((work / "stems").rglob("*.stem.mp4"))[:24]:
        voice, mix = decode(path, 4), decode(path, 0)
        n = min(len(voice), len(mix))
        voice, mix = voice[:n], mix[:n]
        music = mix - voice
        level = lambda x: 10 * np.log10(np.mean(x ** 2) + 1e-9)
        clips.append((abs(level(voice) - level(music)), path.stem, voice, music, mix))
    clips.sort(key=lambda c: c[0])
    api = YTMusic()
    songs = []
    for (title, artist), (gap, name, voice, music, mix) in zip(SONGS, clips):
        found = next(r for r in api.search(f"{title} {artist}", filter="songs") if r.get("videoId"))
        seconds = found["duration_seconds"]
        file = work / f"{found['videoId']}.m4a"
        whole = np.tile(mix, (int(seconds * RATE / len(mix)) + 1, 1))[: seconds * RATE]
        subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "2", "-i", "-",
                        "-c:a", "aac", "-b:a", "192k", str(file)], input=whole.astype("<f4").tobytes(), check=True)
        songs.append(dict(id=found["videoId"], title=found["title"], artist=found["artists"][0]["name"], seconds=seconds,
                          album=(found.get("album") or {}).get("name"), thumb=found["thumbnails"][-1]["url"].split("=w")[0] + "=w544-h544-l90-rj",
                          file=file, voice=voice, music=music))
        print(f"{found['title']} ({found['videoId']}, {seconds} s) sounds like {name}, voice and music {gap:.1f} dB apart")
    return songs


def install(songs, profile):
    """Writes the same catalog the app writes after a download."""
    folder = profile / "data/metrolist/downloads"
    folder.mkdir(parents=True, exist_ok=True)
    state = profile / "state/metrolist"
    state.mkdir(parents=True, exist_ok=True)
    catalog = []
    for s in songs:
        target = folder / s["file"].name
        target.write_bytes(s["file"].read_bytes())
        catalog.append(dict(songId=s["id"], title=s["title"], artist=s["artist"], thumbnailUrl=s["thumb"], audioFilePath=str(target),
                            thumbnailFilePath=None, duration=s["seconds"], downloadDate=int(time.time() * 1000), album=s["album"], mimeType="audio/mp4"))
    (state / "downloads.json").write_text(json.dumps(catalog), encoding="utf-8")


def parts_heard(data, song):
    """How much of the voice and of the music is left in a recording, in dB."""
    heard = data.mean(axis=1)
    voice, music = song["voice"].mean(axis=1), song["music"].mean(axis=1)
    mix, n = voice + music, len(voice)
    got = []
    step = RATE // 2
    for start in range(0, len(heard) - step, step):
        piece = heard[start:start + step]
        padded = np.zeros(n)
        padded[:step] = piece
        lag = int(np.argmax(np.abs(np.fft.irfft(np.fft.rfft(mix, n).conj() * np.fft.rfft(padded), n))))
        index = (np.arange(step) - lag) % n
        basis = np.stack([voice[index], music[index]], axis=1)
        gains = np.linalg.lstsq(basis, piece, rcond=None)[0]
        weight = np.mean(basis ** 2, axis=0)
        got.append((gains, weight))
    g = np.array([x[0] for x in got]); w = np.array([x[1] for x in got])
    share = np.sqrt((g ** 2 * w).sum(0) / w.sum(0))
    return [round(20 * float(np.log10(max(x, 1e-4))), 1) for x in share]


if __name__ == "__main__":
    import tempfile
    songs = prepare(Path(tempfile.mkdtemp()))
    s = songs[0]
    test = np.tile(s["voice"] * 0.1 + s["music"] * 0.9, (2, 1))[12345:12345 + 5 * RATE]
    print("self check, expect about -20 and -0.9:", parts_heard(test, s))
