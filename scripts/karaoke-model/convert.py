"""Converts UVR_MDXNET_9482.onnx into the files the app ships. Usage: convert.py <model.onnx> <shared/src>

Needs onnx, numpy and coremltools. See docs/karaoke-model.md.
"""

import hashlib
import pathlib
import shutil
import sys

import coremltools as ct
import numpy as np
import onnx
from coremltools.converters.mil import Builder as mb
from onnx import TensorProto, helper, numpy_helper

SHA256 = "9d78f8566fa8198065214ab628be1de966a500c57786695aa4b13e2b27a7727d"
FRAMES = 128


def half_precision(model):
    """Stores the weights in 16 bits. ONNX Runtime turns them back into 32 bits when it loads the model."""
    graph = model.graph
    for value in (graph.input[0], graph.output[0]):
        dims = value.type.tensor_type.shape.dim
        dims[0].Clear()
        dims[0].dim_value = 1
        dims[3].Clear()
        dims[3].dim_param = "frames"
    weights, casts = [], []
    for weight in graph.initializer:
        array = numpy_helper.to_array(weight)
        if array.dtype == np.float32 and array.size > 64:
            weights.append(numpy_helper.from_array(array.astype(np.float16), weight.name + "_half"))
            casts.append(helper.make_node("Cast", [weight.name + "_half"], [weight.name], to=TensorProto.FLOAT))
        else:
            weights.append(weight)
    nodes = casts + list(graph.node)
    del graph.initializer[:], graph.node[:], graph.value_info[:]
    graph.initializer.extend(weights)
    graph.node.extend(nodes)
    onnx.checker.check_model(model)
    return model


def core_ml(model):
    weights = {i.name: numpy_helper.to_array(i).astype(np.float32) for i in model.graph.initializer}

    @mb.program(input_specs=[mb.TensorSpec(shape=(1, 4, 2048, FRAMES))], opset_version=ct.target.iOS15)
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
                y = mb.add(x=x, y=values[node.input[1]])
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
    if hashlib.sha256(source.read_bytes()).hexdigest() != SHA256:
        raise SystemExit(f"{source} is not the expected model")
    package = root / "iosMain/composeResources/files/karaoke/vocals.mlpackage"
    shutil.rmtree(package, ignore_errors=True)
    core_ml(onnx.load(source)).save(str(package))
    onnx.save(half_precision(onnx.load(source)), root / "jvmSharedMain/resources/karaoke/vocals.onnx")


if __name__ == "__main__":
    main()
