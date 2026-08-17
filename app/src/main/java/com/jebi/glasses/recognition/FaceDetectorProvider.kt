package com.jebi.glasses.recognition

import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions

/**
 * Bundled ML Kit face detector (not the Play-Services-unbundled variant) so recognition
 * keeps working fully offline on devices without a full Play Services install — relevant
 * for the eventual smart-glasses port, most of which ship AOSP-derived Android.
 */
object FaceDetectorProvider {

    fun create(enableTracking: Boolean = true, accurate: Boolean = false): FaceDetector {
        val builder = FaceDetectorOptions.Builder()
            .setPerformanceMode(
                if (accurate) FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE 
                else FaceDetectorOptions.PERFORMANCE_MODE_FAST
            )
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL) // needed for eye landmarks used in alignment
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
        
        if (enableTracking) {
            builder.enableTracking()
        }
        
        return FaceDetection.getClient(builder.build())
    }
}
