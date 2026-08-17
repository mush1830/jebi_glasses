package com.jebi.glasses.recognition

import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.abs
import kotlin.math.atan2

/** Crops a detected face out of the source frame, levels it using eye landmarks, and resizes it for the embedding model. */
object FaceAligner {

    fun prepareForEmbedding(source: Bitmap, face: Face, outputSize: Int): Bitmap? {
        val cropped = cropWithPadding(source, face) ?: return null
        val leveled = levelEyes(cropped, face)
        return Bitmap.createScaledBitmap(leveled, outputSize, outputSize, true)
    }

    private fun cropWithPadding(source: Bitmap, face: Face, paddingRatio: Float = 0.25f): Bitmap? {
        val box = face.boundingBox
        val padX = (box.width() * paddingRatio).toInt()
        val padY = (box.height() * paddingRatio).toInt()
        val left = (box.left - padX).coerceIn(0, source.width - 1)
        val top = (box.top - padY).coerceIn(0, source.height - 1)
        val right = (box.right + padX).coerceIn(left + 1, source.width)
        val bottom = (box.bottom + padY).coerceIn(top + 1, source.height)
        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) return null
        return Bitmap.createBitmap(source, left, top, width, height)
    }

    /** Rotates the crop so the eyes are level. A per-crop approximation (not full affine warp) — good enough for MVP matching accuracy. */
    private fun levelEyes(bitmap: Bitmap, face: Face): Bitmap {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        if (leftEye == null || rightEye == null) return bitmap
        val angleDeg = Math.toDegrees(
            atan2((rightEye.y - leftEye.y).toDouble(), (rightEye.x - leftEye.x).toDouble())
        ).toFloat()
        if (abs(angleDeg) < 1f) return bitmap
        val matrix = Matrix().apply { postRotate(-angleDeg) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
