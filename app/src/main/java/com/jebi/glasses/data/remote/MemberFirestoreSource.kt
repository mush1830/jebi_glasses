package com.jebi.glasses.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import com.jebi.glasses.data.local.MemberEntity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore is the source of truth for registered members; Storage holds their photos.
 * [observeMembers] mirrors the `members` collection in real time — [MemberRepository]
 * upserts each emission into the local Room cache used for on-device matching.
 */
class MemberFirestoreSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    private val membersCollection = firestore.collection(COLLECTION_MEMBERS)

    fun observeMembers(): Flow<List<MemberEntity>> = callbackFlow {
        val registration: ListenerRegistration = membersCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                // Non-fatal: keep the last known local cache and Firestore's own offline
                // persistence will retry the listener automatically once connectivity returns.
                return@addSnapshotListener
            }
            val entities = snapshot?.documents.orEmpty().mapNotNull { it.toMemberEntity() }
            trySend(entities)
        }
        awaitClose { registration.remove() }
    }

    suspend fun registerMember(
        name: String,
        info: String,
        embedding: FloatArray,
        embeddingModel: String,
        photoBytes: ByteArray
    ) {
        val docRef = membersCollection.document()
        val photoRef = storage.reference.child("members/${docRef.id}/photo.jpg")
        photoRef.putBytes(photoBytes).await()
        val photoUrl = photoRef.downloadUrl.await().toString()

        val data = mapOf(
            "name" to name,
            "info" to info,
            "embedding" to embedding.map { it.toDouble() },
            "embeddingModel" to embeddingModel,
            "photoUrl" to photoUrl,
            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        docRef.set(data).await()
    }

    suspend fun updateMember(
        id: String,
        name: String,
        info: String,
        embedding: FloatArray?,
        embeddingModel: String?,
        photoBytes: ByteArray?
    ) {
        val docRef = membersCollection.document(id)
        val updates = mutableMapOf<String, Any>(
            "name" to name,
            "info" to info,
            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        if (photoBytes != null) {
            val photoRef = storage.reference.child("members/$id/photo.jpg")
            photoRef.putBytes(photoBytes).await()
            val photoUrl = photoRef.downloadUrl.await().toString()
            updates["photoUrl"] = photoUrl
        }

        if (embedding != null && embeddingModel != null) {
            updates["embedding"] = embedding.map { it.toDouble() }
            updates["embeddingModel"] = embeddingModel
        }

        docRef.update(updates).await()
    }

    suspend fun deleteMember(id: String) {
        membersCollection.document(id).delete().await()
        storage.reference.child("members/$id/photo.jpg").delete().await()
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toMemberEntity(): MemberEntity? {
        val name = getString("name") ?: return null
        val info = getString("info") ?: ""
        @Suppress("UNCHECKED_CAST")
        val embeddingList = get("embedding") as? List<Number> ?: return null
        val embeddingModel = getString("embeddingModel") ?: ""
        val photoUrl = getString("photoUrl") ?: ""
        val updatedAt = getTimestamp("updatedAt")?.toDate()?.time ?: 0L
        return MemberEntity(
            id = id,
            name = name,
            info = info,
            embedding = FloatArray(embeddingList.size) { i -> embeddingList[i].toFloat() },
            embeddingModel = embeddingModel,
            photoUrl = photoUrl,
            updatedAtMillis = updatedAt
        )
    }

    private companion object {
        const val COLLECTION_MEMBERS = "members"
    }
}
