package com.jebi.glasses

import android.app.Application
import com.google.firebase.FirebaseApp
import com.jebi.glasses.data.MemberRepository
import com.jebi.glasses.data.local.AppDatabase
import com.jebi.glasses.data.remote.MemberFirestoreSource
import com.jebi.glasses.recognition.FaceEmbeddingModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual DI root (no Hilt — unnecessary boilerplate at this scope). Owns the app-wide
 * singletons: the member repository (Firestore-backed, Room-cached) and the shared TFLite
 * embedding model, both reused by the recognition and registration screens.
 */
class MainApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var memberRepository: MemberRepository
        private set

    lateinit var faceEmbeddingModel: FaceEmbeddingModel
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)

        val dao = AppDatabase.getInstance(this).memberDao()
        memberRepository = MemberRepository(dao, MemberFirestoreSource(), applicationScope)
        faceEmbeddingModel = FaceEmbeddingModel(this)
    }
}
