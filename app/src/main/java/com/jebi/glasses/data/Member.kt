package com.jebi.glasses.data

/** Domain model for a registered member, used by the recognition pipeline and UI. */
data class Member(
    val id: String,
    val name: String,
    val info: String,
    val embedding: FloatArray,
    val embeddingModel: String,
    val photoUrl: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Member) return false
        return id == other.id &&
            name == other.name &&
            info == other.info &&
            embedding.contentEquals(other.embedding) &&
            embeddingModel == other.embeddingModel &&
            photoUrl == other.photoUrl
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + info.hashCode()
        result = 31 * result + embedding.contentHashCode()
        result = 31 * result + embeddingModel.hashCode()
        result = 31 * result + photoUrl.hashCode()
        return result
    }
}
