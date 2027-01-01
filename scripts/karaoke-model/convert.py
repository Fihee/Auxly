"""Converts UVR_MDXNET_9482.onnx into the files the app ships. Usage: convert.py <model.onnx> <shared/src> <songs>

<songs> is a folder of *.raw song excerpts of 4 seconds or more, 16-bit stereo at 44.1 kHz. Different ones change the
result a little. Needs onnx, onnxruntime, numpy and coremltools. See docs/karaoke-model.md.
"""

import hashlib
import pathlib
import shutil
import sys
import tempfile

import coremltools as ct
import numpy as np
import onnx
import onnxruntime as ort
from coremltools.converters.mil import Builder as mb
from onnx import helper, numpy_helper
from onnxruntime.quantization import CalibrationDataReader, QuantFormat, QuantType, quantize_static
from onnxruntime.quantization.shape_inference import quant_pre_process

SHA256 = "9d78f8566fa8198065214ab628be1de966a500c57786695aa4b13e2b27a7727d"
FRAMES = 128
TRAINED_BINS = 2048
BINS = 896
EIGHT_BIT_TYPES = ["Conv", "ConvTranspose", "MatMul"]

# The first and last layers, which hold the full detail of the song.
FLOAT_LAYERS = ["0", "3", "5", "7", "163", "165", "167", "177"]


def spectrum(path):
    """The model's input for 2.9 seconds of a 16-bit stereo 44.1 kHz file without a header, from its second second."""
    hop, transform = 1024, 6144
    samples = np.fromfile(path, "<i2", 2 * (44100 + 127 * hop)).reshape(-1, 2)[44100:].astype(np.float32) / 32768
    samples = np.pad(samples, ((transform // 2, transform // 2), (0, 0)), "reflect")
    window = np.hanning(transform + 1)[:-1]
    frames = np.stack([samples[i * hop : i * hop + transform] * window[:, None] for i in range(FRAMES)])
    bins = np.fft.rfft(frames, axis=1)[:, : TRAINED_BINS]
    bins[:, :3] = 0
    parts = [bins[..., 0].real, bins[..., 0].imag, bins[..., 1].real, bins[..., 1].imag]
    return np.stack(parts).transpose(0, 2, 1)[None].astype(np.float32)


def crop(model, songs):
    """Keeps the lowest BINS of the frequencies, which halves the work.

    The layers that mix all frequencies lose their upper inputs. The average of what those held takes their place.
    """
    graph = model.graph
    weights = {i.name: numpy_helper.to_array(i) for i in graph.initializer}
    for value in (graph.input[0], graph.output[0]):
        for dim, size in zip(value.type.tensor_type.shape.dim, (1, 4, TRAINED_BINS, FRAMES)):
            dim.Clear()
            dim.dim_value = size
    mixing = [node for node in graph.node if node.op_type == "MatMul"]
    probe = onnx.ModelProto.FromString(model.SerializeToString())
    probe.graph.output.extend(helper.make_empty_tensor_value_info(node.input[0]) for node in mixing)
    session = ort.InferenceSession(probe.SerializeToString())
    average = [0] * len(mixing)
    for song in songs:
        for i, value in enumerate(session.run([node.input[0] for node in mixing], {"input": song})):
            average[i] += value.mean((0, 2)) / len(songs)
    nodes = []
    for node in graph.node:
        nodes.append(node)
        if node.op_type != "MatMul":
            continue
        weight = weights[node.input[1]]
        inputs, outputs = weight.shape
        if inputs < outputs:
            weights[node.input[1]] = weight[:, : outputs * BINS // TRAINED_BINS]
            continue
        kept = inputs * BINS // TRAINED_BINS
        weights[node.input[1]] = weight[:kept]
        offset, output = node.input[1] + "_offset", node.output[0]
        weights[offset] = (average[mixing.index(node)][:, kept:] @ weight[kept:])[None, :, None].astype(np.float32)
        node.output[0] = output + "_heard"
        nodes.append(helper.make_node("Add", [output + "_heard", offset], [output], name=node.name + "_offset"))
    del graph.initializer[:], graph.node[:], graph.value_info[:]
    graph.node.extend(nodes)
    graph.initializer.extend(numpy_helper.from_array(np.ascontiguousarray(w), name) for name, w in weights.items())
    for value in (graph.input[0], graph.output[0]):
        value.type.tensor_type.shape.dim[2].dim_value = BINS
    onnx.checker.check_model(model)
    return model


def eight_bit(model, songs, target):
    """Stores the weights and runs most layers in 8 bits. The layers in FLOAT_LAYERS would lose too much."""
    prepared = str(target) + ".tmp"
    onnx.save(model, prepared)
    quant_pre_process(prepared, prepared, skip_symbolic_shape=True)
    graph = onnx.load(prepared).graph
    layers = {node.name.split("_")[-1]: node.name for node in graph.node if node.op_type in EIGHT_BIT_TYPES}

    class Songs(CalibrationDataReader):
        remaining = iter(songs)

        def get_next(self):
            song = next(self.remaining, None)
            return None if song is None else {"input": song[:, :, :BINS]}

    quantize_static(
        prepared,
        str(target),
        Songs(),
        quant_format=QuantFormat.QDQ,
        per_channel=True,
        activation_type=QuantType.QUInt8,
        weight_type=QuantType.QInt8,
        nodes_to_exclude=[layers[number] for number in FLOAT_LAYERS],
        op_types_to_quantize=EIGHT_BIT_TYPES,
    )
    pathlib.Path(prepared).unlink()


def core_ml(model):
    weights = {i.name: numpy_helper.to_array(i).astype(np.float32) for i in model.graph.initializer}

    @mb.program(input_specs=[mb.TensorSpec(shape=(1, 4, BINS, FRAMES))], opset_version=ct.target.iOS15)
    def program(input):
        values = {"input": input}
        for node in model.graph.node:
            x = values[node.input[0]]
            attributes = {a.name: helper.get_attribute_value(a) for a in node.attribute}
            named = {"name": "output"} if node.output[0] == "output" else {}
            if node.op_type == "Conv":
                top, left, bottom, right = attributes["pads"]
                y = mb.conv(
                    x=x,
                    weight=weights[node.input[1]],
                    bias=weights[node.input[2]],
                    strides=attributes["strides"],
                    pad_type="custom",
                    pad=[top, bottom, left, right],
                    **named,
                )
            elif node.op_type == "ConvTranspose":
                assert not any(attributes["pads"])
                y = mb.conv_transpose(
                    x=x,
                    weight=weights[node.input[1]],
                    bias=weights[node.input[2]],
                    strides=attributes["strides"],
                    pad_type="valid",
                )
            elif node.op_type == "MatMul":
                y = mb.linear(x=x, weight=weights[node.input[1]].T)
            elif node.op_type == "BatchNormalization":
                scale, bias, mean, variance = (weights[name] for name in node.input[1:])
                gain = scale / np.sqrt(variance + attributes["epsilon"])
                y = mb.add(x=mb.mul(x=x, y=gain.reshape(1, -1, 1, 1)), y=(bias - mean * gain).reshape(1, -1, 1, 1))
            elif node.op_type == "Relu":
                y = mb.relu(x=x)
            elif node.op_type == "Transpose":
                y = mb.transpose(x=x, perm=attributes["perm"])
            elif node.op_type == "Add":
                other = node.input[1]
                y = mb.add(x=x, y=weights[other] if other in weights else values[other])
            elif node.op_type == "Mul":
                y = mb.mul(x=x, y=values[node.input[1]])
            else:
                raise ValueError(f"Unexpected layer {node.op_type}")
            values[node.output[0]] = y
        return values["output"]

    converted = ct.convert(
        program,
        convert_to="mlprogram",
        compute_precision=ct.precision.FLOAT16,
        minimum_deployment_target=ct.target.iOS15,
        skip_model_load=True,
    )
    converted.author = "Anjok07 and aufr33 (Ultimate Vocal Remover)"
    converted.license = "MIT"
    converted.short_description = "Converted from UVR_MDXNET_9482.onnx"
    return converted


def main():
    source, root = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    songs = [spectrum(path) for path in sorted(pathlib.Path(sys.argv[3]).glob("*.raw"))]
    if hashlib.sha256(source.read_bytes()).hexdigest() != SHA256:
        raise SystemExit(f"{source} is not the expected model")
    resources = root / "iosMain/composeResources/files/karaoke"
    model = crop(onnx.load(source), songs)
    with tempfile.TemporaryDirectory() as folder:
        package = pathlib.Path(folder) / "vocals.mlpackage"
        core_ml(model).save(str(package))
        # The app puts the files back in their folders. See CoreMlVocalModel.kt.
        for file in ("Manifest.json", "Data/com.apple.CoreML/model.mlmodel", "Data/com.apple.CoreML/weights/weight.bin"):
            shutil.copy(package / file, resources)
    eight_bit(model, songs, root / "jvmSharedMain/resources/karaoke/vocals.onnx")


if __name__ == "__main__":
    main()
