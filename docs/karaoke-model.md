# Karaoke model

Karaoke needs to know which part of a song is the singer. A neural network, `UVR_MDXNET_9482` from Ultimate Vocal Remover, finds the voice on the device. Android and desktop run `shared/src/jvmSharedMain/resources/karaoke/vocals.onnx` with ONNX Runtime. iOS builds a Core ML package from the files in `shared/src/iosMain/composeResources/files/karaoke/` and runs it on the Neural Engine where iOS allows it. The ONNX file is 6 MB and the Core ML one 12 MB. The [notices](../shared/src/commonMain/composeResources/files/licenses/karaoke/NOTICE.md) list the sources and licenses.

`KaraokeSeparation` works through the playing song in pieces of 2.6 to 2.8 seconds, up to 45 seconds ahead of the player, then prepares the first 15 seconds of the next song. The first 10 seconds ahead and the first 5 of the next song come first, so an early skip is ready too. Only those 10 seconds are urgent. On Android the rest runs as background work, which the system keeps on the low-power cores, unless a piece then takes more than 70% of its playing time. It uses the same complete local copy of a song as Mix, with the same mobile data setting. All of it runs on the device, so a downloaded song needs no connection. Nothing runs while karaoke is off. The model and masks stay in memory for a minute after that, so turning it on again continues at once.

`VocalSeparator` feeds the model a stereo spectrum of 6,144 samples per window and 128 windows. It compares the returned voice with the song and keeps only a `VocalMask`: for every 1,024 samples and each note, the share that is voice. `VocalReducer` applies the mask while playing, so the slider acts at once. A mask takes about 1.4 MB per minute in memory. `SavedVocalMasks` keeps the masks in the cache folder, at about 0.5 MB per minute on Android and desktop, up to 150 MB. A song that plays again needs neither the model nor its decoder. Subtracting the separated voice itself would be slightly cleaner, but it needs the player and the separation to agree to the sample. A mask still works when two decoders differ by several milliseconds.

The model expects 44.1 kHz. Songs at 48 kHz go in unchanged, which sounds 9% slower to the model, and the result stays within 0.5 dB.

## Cost

Nearly all the work is the model; the live filter takes under 1% of a core. The original model needs 56 billion multiplications per piece. Two changes lower that, and `convert.py` makes both:

- It keeps the lowest 896 of 2,048 frequencies, up to 6.4 kHz. The layers that mix all frequencies get the average of what they lost instead. Above that range the voice's share follows the highest notes that the model hears.
- On Android and desktop, all but the first and last layers run in 8 bits. Those hold the full detail of the song and lose too much otherwise.

With ONNX Runtime 1.22.0 on one Arm Neoverse N2 core, a piece of 2.8 seconds took 2.71 seconds of processor time with the original model and 1.13 with the lower frequencies alone. With 8 bits it took 0.40 when all but two layers use them and 0.74 when all but fourteen do. The app's model keeps eight layers in float and lies between those two; it was not timed itself. Phones have not been measured.

## Results

On excerpts of [MUSDB18-7](https://zenodo.org/records/3270814), the app's own code lowered the voice by 18.0 dB and the music by 0.4 dB (median of 24 songs), against 18.1 and 0.4 with the original model. The signal-to-distortion ratio of the music fell from 13.0 to 12.3 dB. The filter used without a mask managed 11 dB and 2.2 dB. Some songs keep more of the voice.

## Converting the model

Download `UVR_MDXNET_9482.onnx` from Ultimate Vocal Remover's model repository, then run:

```sh
python scripts/karaoke-model/convert.py UVR_MDXNET_9482.onnx shared/src songs
```

`songs` holds short excerpts that set the averages and the 8-bit ranges. The app's files used 20 from MUSDB18-7 that are not among the 24 above.

Change `COMPILED_MODEL` in `CoreMlVocalModel.kt` with the model, because iPhones keep the compiled copy, and `FORMAT` in `VocalMask.kt`, because every device keeps masks.

ONNX Runtime stays on 1.22.0. The Android build of 1.32.0 is twice as large and adds a provider that sends telemetry to Microsoft. Check both before moving to a newer version.
