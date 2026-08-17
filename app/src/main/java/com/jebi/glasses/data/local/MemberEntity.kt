package com.jebi.glasses.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jebi.glasses.data.Member

/** Local (Room) cache of the Firestore `members` collection, used for fast in-memory matching. */
@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey val id: String,
    val name: String,
    val info: String,
    val embedding: FloatArray,
    val embeddingModel: String,
    val photoUrl: String,
    val updatedAtMillis: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemberEntity) return false
        return id == other.id &&
            name == other.name &&
            info == other.info &&
            embedding.contentEquals(other.embedding) &&
            embeddingModel == other.embeddingModel &&
            photoUrl == other.photoUrl &&
            updatedAtMillis == other.updatedAtMillis
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + info.hashCode()
        result = 31 * result + embedding.contentHashCode()
        result = 31 * result + embeddingModel.hashCode()
        result = 31 * result + photoUrl.hashCode()
        result = 31 * result + updatedAtMillis.hashCode()
        return result
    }
}

fun MemberEntity.toDomain(): Member = Member(
    id = id,
    name = name,
    info = info,
    embedding = embedding,
    embeddingModel = embeddingModel,
    photoUrl = photoUrl
)
