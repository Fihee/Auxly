package com.metrolist.shared.karaoke

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.metrolist.shared.utils.Logger
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

private const val MAX_THREADS = 4
private const val PARTS = 4
private const val PART_VALUES = VocalSeparator.MODEL_VALUES / PARTS

// The system cuts longer names off.
private const val THREAD_NAME = "karaoke-model"

/** Null where ONNX Runtime has no build for the CPU. Karaoke then keeps its simpler filter. */
internal fun openVocalModel(): VocalModel? =
    try {
        val layers = if (canCalculateIn16Bits()) "layers16" else "layers32"
        // The weights, then the layers. Protocol Buffers merge the two, see scripts/karaoke-model/convert.py.
        OnnxVocalModel(readModelPart("vocals") + readModelPart(layers))
    } catch (error: LinkageError) {
        Logger.w("Karaoke", "ONNX Runtime is not available", error)
        null
    } catch (error: Exception) {
        Logger.w("Karaoke", "The vocal model did not load", error)
        null
    }

private fun readModelPart(name: String): ByteArray =
    checkNotNull(VocalModel::class.java.getResourceAsStream("/karaoke/$name.onnx")).use { it.readBytes() }

/** Newer 64-bit ARM processors do. ONNX Runtime turns everything back into 32 bits on others, in every run. */
private fun canCalculateIn16Bits(): Boolean =
    System.getProperty("os.arch") == "aarch64" &&
        try {
            File("/proc/cpuinfo").useLines { lines -> lines.any { it.startsWith("Features") && "asimdhp" in it.split(' ') } }
        } catch (_: IOException) {
            false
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
    override val hasLightSize = true
    private val buffer =
        ByteBuffer
            .allocateDirect(VocalSeparator.MODEL_VALUES * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()

    override fun run(
        input: FloatArray,
        output: FloatArray,
        bins: Int,
    ) = onThread {
        val shape = longArrayOf(1L, PARTS.toLong(), bins.toLong(), VocalSeparator.COLUMNS.toLong())
        val size = bins * VocalSeparator.COLUMNS
        buffer.clear()
        for (part in 0 until PARTS) buffer.put(input, part * PART_VALUES, size)
        buffer.flip()
        OnnxTensor.createTensor(environment, buffer, shape).use { tensor ->
            session.run(mapOf("input" to tensor)).use { result ->
                val values = (result[0] as OnnxTensor).byteBuffer.order(ByteOrder.nativeOrder()).asFloatBuffer()
                for (part in 0 until PARTS) values.get(output, part * PART_VALUES, size)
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
