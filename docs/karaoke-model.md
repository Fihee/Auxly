# Karaoke model

Karaoke needs to know which part of a song is the singer. A neural network, `UVR_MDXNET_9482` from Ultimate Vocal Remover, finds the voice on the device. Android and desktop run `shared/src/jvmSharedMain/resources/karaoke/vocals.onnx` with ONNX Runtime. iOS runs `vocals.mlpackage` in `shared/src/iosMain/composeResources/files/karaoke/` with Core ML, on the Neural Engine where iOS allows it. Each file is 15 MB. The [notices](../shared/src/commonMain/composeResources/files/licenses/karaoke/NOTICE.md) list the sources and licenses.

`KaraokeSeparation` works through the playing song in pieces of 2.6 to 2.8 seconds, up to 45 seconds ahead of the player, then prepares the first 15 seconds of the next song. The first 10 seconds ahead and the first 5 of the next song come first, so an early skip is ready too. It uses the same complete local copy of a song as Mix, with the same mobile data setting. All of it runs on the device, so a downloaded song needs no connection. Nothing runs while karaoke is off. The model and masks stay in memory for a minute after that, so turning it on again continues at once.

`VocalSeparator` feeds the model a stereo spectrum of 6,144 samples per window and 128 windows. It compares the returned voice with the song and keeps only a `VocalMask`: for every 1,024 samples and each note, the share that is voice. `VocalReducer` applies the mask while playing, so the slider acts at once. A mask takes about 2 MB per minute. Subtracting the separated voice itself would be slightly cleaner, but it needs the player and the separation to agree to the sample. A mask still works when two decoders differ by several milliseconds.

The model expects 44.1 kHz. Songs at 48 kHz go in unchanged, which sounds 9% slower to the model, and the result stays within 0.5 dB.

## Results

On excerpts of [MUSDB18-7](https://zenodo.org/records/3270814), the app's own code lowered the voice by 18 dB and the music by 0.4 dB (median of 24 songs). The filter used without a mask managed 11 dB and 2.2 dB. Some songs keep more of the voice. A piece took 0.46 seconds on four threads of an x86 server. Phones have not been measured.

## Converting the model

Download `UVR_MDXNET_9482.onnx` from Ultimate Vocal Remover's model repository, then run:

```sh
python scripts/karaoke-model/convert.py UVR_MDXNET_9482.onnx shared/src
```

Change `COMPILED_MODEL` in `CoreMlVocalModel.kt` with the model, because iPhones keep the compiled copy.

ONNX Runtime stays on 1.22.0. The Android build of 1.32.0 is twice as large and adds a provider that sends telemetry to Microsoft. Check both before moving to a newer version.
