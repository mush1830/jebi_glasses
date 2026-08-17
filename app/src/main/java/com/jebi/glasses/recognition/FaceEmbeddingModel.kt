package com.jebi.glasses.recognition

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Wraps the on-device face embedding TFLite model — sirius-ai/MobileFaceNet_TF's pretrained
 * checkpoint (Apache-2.0 licensed, repo-wide, no separate restriction on the model weights —
 * unlike InsightFace's buffalo models, which are non-commercial-only and were swapped out for
 * this reason). Converted from the repo's frozen graph (arch/pretrained_model/
 * MobileFaceNet_9925_9680.pb) to TFLite (float16) via `tf.compat.v1.lite.TFLiteConverter
 * .from_frozen_graph`, and verified to match the original frozen graph's output (cosine
 * similarity ~1.0 / ~0.9999965 for float32 / float16 respectively on a random-input check).
 * Reported accuracy: 99.4%+ on LFW (per the source repo's README).
 * All model-specific constants (input size, embedding size, preprocessing, asset filename)
 * live here so swapping the .tflite file later is a one-file change.
 *
 * Preprocessing matches the source repo's verification.py/data_process.py exactly: RGB
 * channel order, (pixel - 127.5) * 0.0078125 normalization, 112x112 input. The frozen graph's
 * output op is already L2-normalized (its final ops are literally an L2-normalize), so no
 * extra normalization is needed on the Kotlin side.
 */
class FaceEmbeddingModel(context: Context) {

    private val interpreter: Interpreter = Interpreter(
        loadModelFile(context, MODEL_FILE),
        Interpreter.Options().apply { setNumThreads(4) }
    )

    /**
     * [faceBitmap] must already be [INPUT_SIZE] x [INPUT_SIZE] (see [FaceAligner]).
     * Synchronized because this instance is shared between the camera analysis thread and
     * the registration flow — the TFLite [Interpreter] is not safe for concurrent invocations.
     */
    @Synchronized
    fun embed(faceBitmap: Bitmap): FloatArray {
        val input = preprocess(faceBitmap)
        val output = Array(1) { FloatArray(EMBEDDING_SIZE) }
        interpreter.run(input, output)
        return output[0]
    }

    fun close() = interpreter.close()

    private fun preprocess(bitmap: Bitmap): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3).order(ByteOrder.nativeOrder())
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        for (pixel in pixels) {
            buffer.putFloat((((pixel shr 16) and 0xFF) - 127.5f) * 0.0078125f)
            buffer.putFloat((((pixel shr 8) and 0xFF) - 127.5f) * 0.0078125f)
            buffer.putFloat(((pixel and 0xFF) - 127.5f) * 0.0078125f)
        }
        buffer.rewind()
        return buffer
    }

    private fun loadModelFile(context: Context, fileName: String): ByteBuffer {
        context.assets.openFd(fileName).use { afd ->
            FileInputStream(afd.fileDescriptor).use { input ->
                return input.channel.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength)
            }
        }
    }

    companion object {
        /**
         * Recorded on every registered member so future model swaps can tell old vs. new
         * embeddings apart. Existing members registered under the previous buffalo_sc model
         * (512-d) are now INCOMPATIBLE (different embedding space/size) — they must be
         * re-registered.
         */
        const val MODEL_TAG = "mobilefacenet_tf_sirius_ai_apache2_fp16"
        private const val MODEL_FILE = "mobilefacenet.tflite"
        const val INPUT_SIZE = 112
        const val EMBEDDING_SIZE = 128
    }
}
