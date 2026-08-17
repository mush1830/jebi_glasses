package com.jebi.glasses.recognition

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetector
import com.jebi.glasses.data.Member
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Orchestrates the per-frame recognition pipeline: ML Kit runs on every frame (cheap, keeps
 * bounding boxes smooth), but the expensive embedding+match step only runs when a tracked
 * face is new or its last match is stale ([reVerifyIntervalMs]) — never on every frame.
 *
 * Takes a plain [Bitmap] rather than CameraX's ImageProxy so this class has no CameraX
 * dependency: porting to a smart-glasses vendor SDK later only requires a new adapter that
 * produces a Bitmap, not a rewrite of this pipeline.
 */
class FaceRecognitionAnalyzer(
    private val faceDetector: FaceDetector,
    private val embeddingModel: FaceEmbeddingModel,
    private val memberProvider: () -> List<Member>,
    private val reVerifyIntervalMs: Long = 1500L
) {
    private val _recognitionState = MutableStateFlow(RecognitionState(0, 0, emptyList()))
    /** Bundles frame dimensions with the faces detected in that same frame so the overlay's coordinate mapping never tears. */
    val recognitionState: StateFlow<RecognitionState> = _recognitionState.asStateFlow()

    private data class TrackState(var member: Member?, var lastVerifiedAt: Long)
    private val trackStates = mutableMapOf<Int, TrackState>()

    /**
     * [sourceBitmap] must be upright (rotation already applied) and match [inputImage]'s pixels.
     * Blocks the calling thread until detection (and, when triggered, embedding) finish — the
     * caller must invoke this from the camera's dedicated background executor, never the main
     * thread. Blocking there is intentional: paired with STRATEGY_KEEP_ONLY_LATEST it naturally
     * throttles to "process one frame at a time, drop the rest" instead of queuing up work.
     */
    fun analyze(inputImage: InputImage, sourceBitmap: Bitmap) {
        val faces = try {
            Tasks.await(faceDetector.process(inputImage))
        } catch (t: Throwable) {
            emptyList()
        }
        handleFaces(faces, sourceBitmap)
    }

    private fun handleFaces(faces: List<Face>, sourceBitmap: Bitmap) {
        val now = System.currentTimeMillis()
        val members = memberProvider()
        val activeIds = faces.mapNotNull { it.trackingId }.toSet()
        trackStates.keys.retainAll(activeIds)

        val results = faces.map { face ->
            val trackingId = face.trackingId
            val state = if (trackingId != null) {
                trackStates.getOrPut(trackingId) { TrackState(null, 0L) }
            } else {
                // No stable id (tracking disabled/lost) — always re-verify this frame.
                TrackState(null, 0L)
            }

            val needsVerification = members.isNotEmpty() && now - state.lastVerifiedAt > reVerifyIntervalMs
            if (needsVerification) {
                val prepared = FaceAligner.prepareForEmbedding(sourceBitmap, face, FaceEmbeddingModel.INPUT_SIZE)
                state.member = prepared?.let { EmbeddingMatcher.findBestMatch(embeddingModel.embed(it), members) }
                state.lastVerifiedAt = now
            } else if (members.isEmpty()) {
                state.member = null
            }

            RecognizedFace(trackingId ?: -1, RectF(face.boundingBox), state.member)
        }
        _recognitionState.value = RecognitionState(sourceBitmap.width, sourceBitmap.height, results)
    }
}

data class RecognitionState(
    val frameWidth: Int,
    val frameHeight: Int,
    val faces: List<RecognizedFace>
)
