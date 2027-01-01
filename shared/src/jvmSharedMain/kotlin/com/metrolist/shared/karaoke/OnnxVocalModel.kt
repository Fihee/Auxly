package com.metrolist.shared.karaoke

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.metrolist.shared.utils.Logger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

private const val MODEL_RESOURCE = "/karaoke/vocals.onnx"
private const val MAX_THREADS = 4

// The system cuts longer names off.
private const val THREAD_NAME = "karaoke-model"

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

/** Moves the model's threads to the low-power cores and back. Set where the system can do that. */
object VocalModelThreads {
    @Volatile var relax: ((threadName: String, relaxed: Boolean) -> Unit)? = null
}

private class OnnxVocalModel(
    model: ByteArray,
) : VocalModel {
    // ONNX Runtime's own threads take the name of the one that opens the session.
    private val thread = Executors.newSingleThreadExecutor { Thread(it, THREAD_NAME).apply { isDaemon = true } }
    private var relaxed = false
    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession =
        OrtSession.SessionOptions().use { options ->
            val cores = Runtime.getRuntime().availableProcessors()
            options.setIntraOpNumThreads(if (cores <= MAX_THREADS) cores else (cores / 2).coerceAtMost(MAX_THREADS))
            // Idle threads would otherwise keep a core busy between pieces.
            options.addConfigEntry("session.intra_op.allow_spinning", "0")
            // Return the working memory after every piece.
            options.setCPUArenaAllocator(false)
            onThread { environment.createSession(model, options) }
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
    ) = onThread {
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
        Unit
    }

    override fun relax(relaxed: Boolean) {
        if (this.relaxed == relaxed) return
        this.relaxed = relaxed
        VocalModelThreads.relax?.invoke(THREAD_NAME, relaxed)
    }

    override fun close() {
        session.close()
        thread.shutdown()
    }

    private fun <T> onThread(block: () -> T): T =
        try {
            thread.submit(Callable(block)).get()
        } catch (error: ExecutionException) {
            throw error.cause ?: error
        }
}
