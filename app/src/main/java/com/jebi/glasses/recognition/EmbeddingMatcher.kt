package com.jebi.glasses.recognition

import com.jebi.glasses.data.Member
import kotlin.math.sqrt

object EmbeddingMatcher {

    /**
     * Still not tuned against a real labeled test set — this is a seesaw between false
     * accepts (stranger matched as a member) and false rejects (member not recognized), and
     * moving it only trades one for the other. Lowered from 0.45 to address reported false
     * rejects; if false accepts reappear, that's expected — move it back up rather than
     * treating either direction as strictly "better".
     */
    const val DEFAULT_THRESHOLD = 0.35f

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
