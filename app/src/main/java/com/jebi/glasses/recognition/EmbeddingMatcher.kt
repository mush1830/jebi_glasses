package com.jebi.glasses.recognition

import com.jebi.glasses.data.Member
import kotlin.math.sqrt

object EmbeddingMatcher {

    /**
     * RESET, not carried over — the embedding model changed (buffalo_sc -> the Apache-2.0
     * MobileFaceNet_TF model), so similarity scores live in a different space and every
     * prior tuning session (0.7 -> 0.45 -> 0.35) no longer applies. This is a fresh, untested
     * starting guess. It's a seesaw between false accepts (stranger matched as a member) and
     * false rejects (member not recognized) — moving it only trades one for the other, so
     * re-tune empirically against real test photos rather than assuming either direction is
     * strictly "better".
     */
    const val DEFAULT_THRESHOLD = 0.5f

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        if (normA == 0f || normB == 0f) return 0f
        return dot / (sqrt(normA) * sqrt(normB))
    }

    fun findBestMatch(embedding: FloatArray, candidates: List<Member>, threshold: Float = DEFAULT_THRESHOLD): Member? {
        var best: Member? = null
        var bestScore = -1f
        for (candidate in candidates) {
            val score = cosineSimilarity(embedding, candidate.embedding)
            if (score > bestScore) {
                bestScore = score
                best = candidate
            }
        }
        return best?.takeIf { bestScore >= threshold }
    }
}
