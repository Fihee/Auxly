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
from onnx import TensorProto, helper, numpy_helper
from onnxruntime.quantization.shape_inference import quant_pre_process

SHA256 = "9d78f8566fa8198065214ab628be1de966a500c57786695aa4b13e2b27a7727d"
FRAMES = 128
TRAINED_BINS = 2048
BINS = 896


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


def set_input(model, bins):
    for value in (model.graph.input[0], model.graph.output[0]):
        for dim, size in zip(value.type.tensor_type.shape.dim, (1, 4, bins, FRAMES)):
            dim.Clear()
            dim.dim_value = size


def average_frequencies(model, songs):
    """What the layers that mix all frequencies get on average, by layer."""
    set_input(model, TRAINED_BINS)
    mixing = [node for node in model.graph.node if node.op_type == "MatMul"]
    probe = onnx.ModelProto.FromString(model.SerializeToString())
    probe.graph.output.extend(helper.make_empty_tensor_value_info(node.input[0]) for node in mixing)
    session = ort.InferenceSession(probe.SerializeToString())
    average = [0] * len(mixing)
    for song in songs:
        for i, value in enumerate(session.run([node.input[0] for node in mixing], {"input": song})):
            average[i] += value.mean((0, 2)) / len(songs)
    return {node.name: value for node, value in zip(mixing, average)}


def crop(model, averages):
    """Keeps the lowest BINS of the frequencies, which halves the work.

    The layers that mix all frequencies lose their upper inputs. The average of what those held takes their place.
    """
    graph = model.graph
    weights = {i.name: numpy_helper.to_array(i) for i in graph.initializer}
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
        weights[offset] = (averages[node.name][:, kept:] @ weight[kept:])[None, :, None].astype(np.float32)
        node.output[0] = output + "_heard"
        nodes.append(helper.make_node("Add", [output + "_heard", offset], [output], name=node.name + "_offset"))
    del graph.initializer[:], graph.node[:], graph.value_info[:]
    graph.node.extend(nodes)
    graph.initializer.extend(numpy_helper.from_array(np.ascontiguousarray(w), name) for name, w in weights.items())
    set_input(model, BINS)
    onnx.checker.check_model(model)
    return model


def merge_normalization(model):
    """Merges the normalization layers into the convolutions before them."""
    with tempfile.TemporaryDirectory() as folder:
        source, merged = str(pathlib.Path(folder) / "source.onnx"), str(pathlib.Path(folder) / "merged.onnx")
        onnx.save(model, source)
        quant_pre_process(source, merged, skip_symbolic_shape=True)
        return onnx.load(merged)


def add_light_size(model, averages):
    """Lets the model also take fewer than BINS frequencies, which devices that are too slow use.

    The layers that mix all frequencies then get the averages in place of the missing ones, as in [crop].
    """
    graph = model.graph
    weights = {i.name: numpy_helper.to_array(i) for i in graph.initializer}
    extra = {"first": np.array([0]), "last": np.array([3]), "end": np.array([4])}
    nodes = []
    for node in graph.node:
        if node.op_type != "MatMul":
            nodes.append(node)
            continue
        name, (inputs, outputs) = node.name, weights[node.input[1]].shape
        if inputs > outputs:
            size = name + "_size"
            extra[name + "_average"] = averages[name][None, :, None, :inputs]
            extra[name + "_full"] = np.array([inputs])
            extra[name + "_times"] = np.array([1, 1, FRAMES * inputs // BINS, 1])
            nodes += [
                helper.make_node("Shape", [node.input[0]], [name + "_shape"], name=name + "_shape"),
                helper.make_node("Slice", [name + "_shape", "last", "end"], [size], name=size),
                helper.make_node("Slice", [name + "_average", size, name + "_full", "last"], [name + "_missing"], name=name + "_missing"),
                helper.make_node("Expand", [name + "_missing", name + "_times"], [name + "_rest"], name=name + "_rest"),
                helper.make_node("Concat", [node.input[0], name + "_rest"], [name + "_all"], name=name + "_all", axis=3),
                node,
            ]
            node.input[0] = name + "_all"
        else:
            output, node.output[0] = node.output[0], name + "_all"
            nodes += [node, helper.make_node("Slice", [name + "_all", "first", size, "last"], [output], name=name + "_part")]
    nodes = [onnx.NodeProto.FromString(node.SerializeToString()) for node in nodes]
    del graph.node[:], graph.value_info[:]
    graph.node.extend(nodes)
    graph.initializer.extend(numpy_helper.from_array(w, name) for name, w in extra.items())
    for value in (graph.input[0], graph.output[0]):
        value.type.tensor_type.shape.dim[2].dim_param = "bins"
    onnx.checker.check_model(model)
    return model


def split(model, target):
    """Saves the weights, and the layers once for 32-bit and once for 16-bit convolutions.

    Joining the bytes of the weights and of one kind of layers gives a complete model, as Protocol Buffers merge that way.
    All weights are in 16 bits. ONNX Runtime 1.22 turns them into 32 bits when it loads the model, but only where the
    layers say so. Left to itself it would do that again in every run, and run most layers slower.
    """
    graph = model.graph
    convolutions = [node for node in graph.node if node.op_type == "Conv"]
    halves = {name for node in convolutions for name in node.input[1:]}
    weights, casts = [], {}
    for weight in graph.initializer:
        array = numpy_helper.to_array(weight)
        if array.dtype != np.float32 or (array.size <= 64 and weight.name not in halves):
            weights.append(weight)
            continue
        half = weight.name + "_half"
        weights.append(numpy_helper.from_array(array.astype(np.float16), half))
        casts[weight.name] = helper.make_node("Cast", [half], [weight.name], name=weight.name, to=TensorProto.FLOAT)

    nodes, in_half, in_full = [], set(), {value.name for value in graph.input}

    def convert(name, half):
        """Returns the name of a layer's result in the wanted precision."""
        ready, other = (in_half, in_full) if half else (in_full, in_half)
        converted = name + "_half" if half else name
        if name not in ready and name in other:
            source, kind = (name, TensorProto.FLOAT16) if half else (name + "_half", TensorProto.FLOAT)
            nodes.append(helper.make_node("Cast", [source], [converted], name=converted + "_cast", to=kind))
            ready.add(name)
        return converted if name in ready else name

    for node in graph.node:
        node = onnx.NodeProto.FromString(node.SerializeToString())
        # The Relu after a convolution becomes a part of it.
        half = node.op_type == "Conv" or (node.op_type == "Relu" and node.input[0] in in_half)
        inputs = [name + "_half" if half and name in casts else convert(name, half) for name in node.input]
        del node.input[:]
        node.input.extend(inputs)
        for i, name in enumerate(node.output):
            (in_half if half else in_full).add(name)
            if half:
                node.output[i] = name + "_half"
        nodes.append(node)
    convert(graph.output[0].name, half=False)
    used = {name for node in nodes for name in node.input}

    for file, layers in (
        ("layers32", [*casts.values(), *graph.node]),
        ("layers16", [cast for name, cast in casts.items() if name in used] + nodes),
    ):
        part = onnx.ModelProto.FromString(model.SerializeToString())
        del part.graph.initializer[:], part.graph.node[:], part.graph.value_info[:]
        part.graph.node.extend(layers)
        (target / f"{file}.onnx").write_bytes(part.SerializeToString())
    shared = onnx.ModelProto()
    shared.graph.initializer.extend(weights)
    (target / "vocals.onnx").write_bytes(shared.SerializeToString())
    for file in ("layers32", "layers16"):
        joined = (target / "vocals.onnx").read_bytes() + (target / f"{file}.onnx").read_bytes()
        onnx.checker.check_model(onnx.ModelProto.FromString(joined))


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
    averages = average_frequencies(onnx.load(source), songs)
    model = crop(onnx.load(source), averages)
    with tempfile.TemporaryDirectory() as folder:
        package = pathlib.Path(folder) / "vocals.mlpackage"
        core_ml(model).save(str(package))
        # The app puts the files back in their folders. See CoreMlVocalModel.kt.
        for file in ("Manifest.json", "Data/com.apple.CoreML/model.mlmodel", "Data/com.apple.CoreML/weights/weight.bin"):
            shutil.copy(package / file, resources)
    split(add_light_size(merge_normalization(model), averages), root / "jvmSharedMain/resources/karaoke")


if __name__ == "__main__":
    main()
