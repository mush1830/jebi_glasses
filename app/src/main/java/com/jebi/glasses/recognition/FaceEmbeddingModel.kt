package com.jebi.glasses.recognition

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Wraps the on-device face embedding TFLite model — InsightFace's buffalo_sc recognition
 * model (w600k_mbf, MobileFaceNet architecture trained with ArcFace loss), converted from
 * ONNX to TFLite (float16) and verified to match the original ONNX output (cosine similarity
 * 1.0 / ~0.99999 for float32 / float16 respectively on a random-input sanity check).
 * All model-specific constants (input size, embedding size, preprocessing, asset filename)
 * live here so swapping the .tflite file later is a one-file change.
 *
 * Preprocessing matches InsightFace's official ArcFaceONNX pipeline exactly: RGB channel
 * order, (pixel - 127.5) / 127.5 normalization, 112x112 input — see
 * deepinsight/insightface python-package/insightface/model_zoo/arcface_onnx.py.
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
            buffer.putFloat((((pixel shr 16) and 0xFF) - 127.5f) / 127.5f)
            buffer.putFloat((((pixel shr 8) and 0xFF) - 127.5f) / 127.5f)
            buffer.putFloat(((pixel and 0xFF) - 127.5f) / 127.5f)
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
         * embeddings apart. Existing members registered under the old 192-d model are now
         * INCOMPATIBLE (different embedding space/size) — they must be re-registered.
         */
        const val MODEL_TAG = "insightface_buffalo_sc_w600k_mbf_fp16"
        private const val MODEL_FILE = "mobilefacenet.tflite"
        const val INPUT_SIZE = 112
        const val EMBEDDING_SIZE = 512
    }
}
