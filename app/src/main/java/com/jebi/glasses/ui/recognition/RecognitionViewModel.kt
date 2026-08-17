package com.jebi.glasses.ui.recognition

import androidx.lifecycle.ViewModel
import com.jebi.glasses.data.MemberRepository
import com.jebi.glasses.recognition.FaceDetectorProvider
import com.jebi.glasses.recognition.FaceEmbeddingModel
import com.jebi.glasses.recognition.FaceRecognitionAnalyzer

class RecognitionViewModel(
    memberRepository: MemberRepository,
    embeddingModel: FaceEmbeddingModel
) : ViewModel() {

    private val faceDetector = FaceDetectorProvider.create()

    val recognitionAnalyzer = FaceRecognitionAnalyzer(
        faceDetector = faceDetector,
        embeddingModel = embeddingModel,
        memberProvider = { memberRepository.members.value }
    )

    override fun onCleared() {
        super.onCleared()
        faceDetector.close()
    }
}
