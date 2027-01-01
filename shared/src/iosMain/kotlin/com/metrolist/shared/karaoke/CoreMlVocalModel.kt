@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.karaoke

import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.utils.Logger
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.cValue
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.plus
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreML.MLComputeUnitsCPUAndNeuralEngine
import platform.CoreML.MLComputeUnitsCPUOnly
import platform.CoreML.MLDictionaryFeatureProvider
import platform.CoreML.MLFeatureValue
import platform.CoreML.MLModel
import platform.CoreML.MLModelConfiguration
import platform.CoreML.MLMultiArray
import platform.CoreML.MLMultiArrayDataTypeFloat32
import platform.CoreML.compileModelAtURL
import platform.CoreML.create
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.posix.memcpy

private const val MODEL_RESOURCE = "files/karaoke/vocals.mlpackage"

// Change it with the model, so a phone does not keep the old one.
private const val COMPILED_MODEL = "karaoke-vocals-1.mlmodelc"

/** Null when Core ML refuses the model. Karaoke then keeps its simpler filter. */
internal fun openVocalModel(): VocalModel? =
    try {
        CoreMlVocalModel(loadModel())
    } catch (error: Exception) {
        Logger.w("Karaoke", "The vocal model did not load", error)
        null
    }

private fun loadModel(): MLModel {
    val configuration = MLModelConfiguration()
    // iOS gives an app in the background no GPU, and music mostly plays there.
    configuration.computeUnits =
        if (hasNeuralEngineOption()) MLComputeUnitsCPUAndNeuralEngine else MLComputeUnitsCPUOnly
    val files = NSFileManager.defaultManager
    val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
    val compiled = NSURL.fileURLWithPath("$caches/$COMPILED_MODEL")
    if (files.fileExistsAtPath(checkNotNull(compiled.path))) {
        MLModel.modelWithContentsOfURL(compiled, configuration, null)?.let { return it }
        files.removeItemAtURL(compiled, error = null)
    }
    val manifest = checkNotNull(NSURL.URLWithString(Res.getUri("$MODEL_RESOURCE/Manifest.json")))
    val source = checkNotNull(manifest.URLByDeletingLastPathComponent)
    val temporary = checked("compile") { MLModel.compileModelAtURL(source, it) }
    val target = if (files.moveItemAtURL(temporary, compiled, error = null)) compiled else temporary
    return checked("load") { MLModel.modelWithContentsOfURL(target, configuration, it) }
}

/** Core ML can leave out the GPU alone since iOS 16. */
private fun hasNeuralEngineOption(): Boolean =
    NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(cValue<NSOperatingSystemVersion> { majorVersion = 16 })

private fun <T : Any> checked(
    step: String,
    block: (CPointer<ObjCObjectVar<NSError?>>) -> T?,
): T =
    memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        block(error.ptr) ?: error("Core ML could not $step: ${error.value?.localizedDescription}")
    }

private class CoreMlVocalModel(
    private val model: MLModel,
) : VocalModel {
    private val input =
        checked("allocate") {
            MLMultiArray.create(
                shape = listOf(1, 4, VocalSeparator.MODEL_BINS, VocalSeparator.COLUMNS).map { size -> NSNumber(int = size) },
                dataType = MLMultiArrayDataTypeFloat32,
                error = it,
            )
        }
    private val features =
        checked("prepare") {
            MLDictionaryFeatureProvider(mapOf<Any?, Any?>("input" to MLFeatureValue.featureValueWithMultiArray(input)), it)
        }

    override fun run(
        input: FloatArray,
        output: FloatArray,
    ) = autoreleasepool {
        input.usePinned { memcpy(this.input.dataPointer, it.addressOf(0), (input.size * Float.SIZE_BYTES).convert()) }
        val result =
            checkNotNull(
                checked("run") { model.predictionFromFeatures(features, it) }.featureValueForName("output")?.multiArrayValue,
            )
        check(result.dataType == MLMultiArrayDataTypeFloat32)
        val data = checkNotNull(result.dataPointer).reinterpret<FloatVar>()
        // The Neural Engine can pad its rows.
        val strides = result.strides.map { (it as NSNumber).intValue }
        check(strides[3] == 1)
        output.usePinned { target ->
            for (part in 0 until 4) {
                for (bin in 0 until VocalSeparator.MODEL_BINS) {
                    memcpy(
                        target.addressOf((part * VocalSeparator.MODEL_BINS + bin) * VocalSeparator.COLUMNS),
                        data + (part * strides[1] + bin * strides[2]),
                        (VocalSeparator.COLUMNS * Float.SIZE_BYTES).convert(),
                    )
                }
            }
        }
    }

    // Core ML frees the model with this object.
    override fun close() = Unit
}
