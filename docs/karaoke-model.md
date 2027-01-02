# Karaoke model

Karaoke needs to know which part of a song is the singer. A neural network, `UVR_MDXNET_9482` from Ultimate Vocal Remover, finds the voice on the device. Android and desktop run it with ONNX Runtime, from `vocals.onnx` with the weights and one of two `layers` files in `shared/src/jvmSharedMain/resources/karaoke/`. iOS builds a Core ML package from the files in `shared/src/iosMain/composeResources/files/karaoke/` and runs it on the Neural Engine where iOS allows it. Each takes 12 MB. The [notices](../shared/src/commonMain/composeResources/files/licenses/karaoke/NOTICE.md) list the sources and licenses.

`KaraokeSeparation` works through the playing song in pieces of 2.6 to 2.8 seconds, up to 45 seconds ahead of the player, then prepares the first 15 seconds of the next song. The first 10 seconds ahead and the first 5 of the next song come first, so an early skip is ready too. Only those 10 seconds are urgent. On Android the rest runs as background work, which the system keeps on the low-power cores, unless a piece then takes more than 70% of its playing time. It uses the same complete local copy of a song as Mix, with the same mobile data setting. All of it runs on the device, so a downloaded song needs no connection. Nothing runs while karaoke is off. The model and masks stay in memory for a minute after that, so turning it on again continues at once.

`VocalSeparator` feeds the model a stereo spectrum of 6,144 samples per window and 128 windows. It compares the returned voice with the song and keeps only a `VocalMask`: for every 1,024 samples and each note, the share that is voice. `VocalReducer` applies the mask while playing, so the slider acts at once. A mask takes about 1.4 MB per minute in memory. `SavedVocalMasks` keeps the masks in the cache folder, at about 0.5 MB per minute on Android and desktop, up to 150 MB. A song that plays again needs neither the model nor its decoder. Subtracting the separated voice itself would be slightly cleaner, but it needs the player and the separation to agree to the sample. A mask still works when two decoders differ by several milliseconds.

The model expects 44.1 kHz. Songs at 48 kHz go in unchanged, which sounds 9% slower to the model, and the result stays within 0.5 dB.

## Above the model's range

Hi-hats and cymbals share the range above 6.4 kHz with the "s" of a singer. `HighNotes` is a neural network of about 1,800 numbers that runs once per 1,024 samples. It compares the voice and music that the model found below with the loudness of the song above, whether that changes suddenly and whether both channels share it. Using the share of the highest notes below for everything above, as before, took the hi-hats out whenever the singer was loud.

In the 6 to 15 kHz range, the loudest tenth of the drums now loses 1.0 dB on average and 1.9 dB or more in the worst tenth of 144 songs. Before, it was 1.6 and 4.2 dB, and with the original model 1.0 and 2.3 dB. With 640 frequencies it went from 2.9 and 6.6 dB to 1.0 and 1.7 dB. The voice up there falls by 6.4 dB, against 6.7 before. `high_notes.py` trained the network on the same songs. On songs left out of its training, the loudest tenth of all music up there loses 1.1 dB on average and 2.7 dB in the worst tenth of songs, against 1.6 and 5.1 dB before.

The simpler filter, which plays when no mask is ready, stops at 7 kHz for the same reason.

## Cost

Nearly all the work is the model; the live filter takes under 1% of a core. The original model needs 56 billion multiplications per piece. Two changes lower that, and `convert.py` makes both:

- It keeps the lowest 896 of 2,048 frequencies, up to 6.4 kHz. The layers that mix all frequencies get the average of what they lost instead. `HighNotes` finds the voice above that range, see below.
- On newer 64-bit ARM processors the convolutions run in 16-bit floats, from `layers16.onnx`. Everything else runs in 32 bits. Other processors, including 32-bit ARM and all from Intel and AMD, use `layers32.onnx`. ONNX Runtime 1.22.0 could run 16-bit layers there too, but it would convert the weights again in every run.

A device that twice needs more than half of a piece's playing time for it switches to the lowest 640 frequencies, up to 4.6 kHz, until karaoke has been off for a minute. That takes about 28% less work. Core ML always uses 896. A device that still needs longer than the music lasts gives up and uses the simpler filter.

With ONNX Runtime 1.22.0 on one Arm Neoverse N2 core, a piece of 2.8 seconds took 2.71 seconds of processor time with the original model, 1.13 with the lower frequencies alone and 0.75 with an earlier file that ran all layers in 16 bits and still converted some weights in every run. The current files have not been timed on ARM. Phones and the Google TV Streamer have not been measured either.

Running most layers in 8 bits is not worth it. With eight layers left in 32 bits, 41 of the 144 songs below kept at least 2 dB more of the voice than with the original model. Leaving fourteen in 32 bits took 0.74 seconds, so nothing was saved.

## Results

On excerpts of [MUSDB18-7](https://zenodo.org/records/3270814), the app's own code lowered the voice by 18.9 dB and the music by 0.5 dB (average of all 144 songs), against 19.3 and 0.5 with the original model. The signal-to-distortion ratio of the music fell from 12.9 to 12.4 dB. The filter used without a mask managed 11 dB and 2.2 dB on 24 of them. With 640 frequencies it is 18.6 and 0.5 dB, and the ratio 12.2 dB. In 23 songs the voice stays at least 2 dB louder than with the original model, mostly because that one hears higher notes. Check a change on all songs, because the median of a few hides this.

## Converting the model

Download `UVR_MDXNET_9482.onnx` from Ultimate Vocal Remover's model repository, then run:

```sh
python scripts/karaoke-model/convert.py UVR_MDXNET_9482.onnx shared/src songs
```

`songs` holds short excerpts that set the averages. The app's files used 20 from MUSDB18-7, which are among the 144 above.

After a change of the model or its range, train `HighNotes` again. This needs PyTorch and writes `HighNoteWeights.kt`:

```sh
python scripts/karaoke-model/high_notes.py shared/src songs
```

Here `songs` holds `<name>.mix.raw` and `<name>.voice.raw` for every song, in the same format.

Change `COMPILED_MODEL` in `CoreMlVocalModel.kt` with the model, because iPhones keep the compiled copy, and `FORMAT` in `VocalMask.kt`, because every device keeps masks.

ONNX Runtime stays on 1.22.0. The Android build of 1.32.0 is twice as large and adds a provider that sends telemetry to Microsoft. Check both before moving to a newer version.
