package com.jebi.glasses.recognition

import android.graphics.RectF
import com.jebi.glasses.data.Member

/**
 * A single tracked face for the current frame. [member] is null for unrecognized faces —
 * the overlay renders nothing for those, satisfying the "silent for strangers" requirement.
 */
data class RecognizedFace(
    val trackingId: Int,
    val boundingBox: RectF,
    val member: Member?
)
