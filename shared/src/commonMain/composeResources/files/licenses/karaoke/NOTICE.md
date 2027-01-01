# Karaoke notices and provenance

The vocal model is `UVR_MDXNET_9482` from [Ultimate Vocal Remover](https://github.com/Anjok07/ultimatevocalremovergui) by Anjok07 and aufr33. Version 5.6 of its README asks other apps that use the models to honor the MIT license by crediting UVR and its developers. That license is in `LICENSE`. The app uses the lower part of its frequency range, in 8 bits on Android and desktop and in 16 bits for Core ML on iOS. Nothing was retrained.

[ONNX Runtime 1.22.0](https://github.com/microsoft/onnxruntime/tree/v1.22.0) runs the model on Android and desktop, under the MIT license in `licenses/onnxruntime-MIT.txt`.

The simpler filter that plays where the model has no result follows [OpenMusix](https://github.com/sam73368/OpenMusix), under GPL-3.0.
