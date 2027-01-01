package com.metrolist.shared.karaoke

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.metrolist.shared.utils.Logger
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val MODEL_RESOURCE = "/karaoke/vocals.onnx"
private const val MAX_THREADS = 4

/** Null where ONNX Runtime has no build for the CPU. Karaoke then keeps its simpler filter. */
internal fun openVocalModel(): VocalModel? =
    try {
        OnnxVocalModel(checkNotNull(VocalModel::class.java.getResourceAsStream(MODEL_RESOURCE)).use { it.readBytes() })
    } catch (error: LinkageError) {
        Logger.w("Karaoke", "ONNX Runtime is not available", error)
        null
    } catch (error: Exception) {
        Logger.w("Karaoke", "The vocal model did not load", error)
        null
    }

private class OnnxVocalModel(
    model: ByteArray,
) : VocalModel {
    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession =
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads((Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, MAX_THREADS))
            // Idle threads would otherwise keep a core busy between pieces.
            options.addConfigEntry("session.intra_op.allow_spinning", "0")
            // Return the working memory after every piece.
            options.setCPUArenaAllocator(false)
            environment.createSession(model, options)
        }
    private val shape = longArrayOf(1L, 4L, VocalSeparator.MODEL_BINS.toLong(), VocalSeparator.COLUMNS.toLong())
    private val buffer =
        ByteBuffer
            .allocateDirect(VocalSeparator.MODEL_VALUES * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()

    override fun run(
        input: FloatArray,
        output: FloatArray,
    ) {
        buffer.clear()
        buffer.put(input)
        buffer.flip()
        OnnxTensor.createTensor(environment, buffer, shape).use { tensor ->
            session.run(mapOf("input" to tensor)).use { result ->
                (result[0] as OnnxTensor)
                    .byteBuffer
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
                    .get(output)
            }
        }
    }

    override fun close() = session.close()
}
