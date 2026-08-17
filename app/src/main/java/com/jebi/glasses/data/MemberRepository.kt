package com.jebi.glasses.data

import com.jebi.glasses.data.local.MemberDao
import com.jebi.glasses.data.local.toDomain
import com.jebi.glasses.data.remote.MemberFirestoreSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Single write path for member data: Firestore is the source of truth, Room is a local
 * cache kept in sync via a live listener, and [members] is an in-memory snapshot the
 * recognition analyzer reads per-frame without touching disk or network.
 */
class MemberRepository(
    private val dao: MemberDao,
    private val remote: MemberFirestoreSource,
    applicationScope: CoroutineScope
) {
    val members: StateFlow<List<Member>> = dao.observeAll()
        .map { entities -> entities.map { it.toDomain() } }
        .stateIn(applicationScope, SharingStarted.Eagerly, emptyList())

    init {
        applicationScope.launch {
            remote.observeMembers().collect { entities ->
                dao.upsertAll(entities)
                dao.deleteMissing(entities.map { it.id })
            }
        }
    }

    suspend fun registerMember(name: String, info: String, embedding: FloatArray, embeddingModel: String, photoBytes: ByteArray) {
        remote.registerMember(name, info, embedding, embeddingModel, photoBytes)
    }

    suspend fun updateMember(id: String, name: String, info: String, embedding: FloatArray?, embeddingModel: String?, photoBytes: ByteArray?) {
        remote.updateMember(id, name, info, embedding, embeddingModel, photoBytes)
    }

    suspend fun deleteMember(id: String) {
        remote.deleteMember(id)
    }
}
