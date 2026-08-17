package com.jebi.glasses.ui.registration

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.annotation.StringRes
import androidx.exifinterface.media.ExifInterface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.jebi.glasses.R
import com.jebi.glasses.data.MemberRepository
import com.jebi.glasses.recognition.FaceAligner
import com.jebi.glasses.recognition.FaceDetectorProvider
import com.jebi.glasses.recognition.FaceEmbeddingModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class RegistrationUiState(
    val memberId: String? = null,
    val name: String = "",
    val info: String = "",
    val photoUri: Uri? = null,
    val photoUrl: String? = null,
    val isSaving: Boolean = false,
    @StringRes val errorMessageRes: Int? = null,
    val saved: Boolean = false
)

class RegistrationViewModel(
    private val appContext: Context,
    private val memberRepository: MemberRepository,
    private val embeddingModel: FaceEmbeddingModel
) : ViewModel() {

    private val faceDetector = FaceDetectorProvider.create(enableTracking = false, accurate = true)

    var uiState by mutableStateOf(RegistrationUiState())
        private set

    fun loadMember(memberId: String) {
        val member = memberRepository.members.value.find { it.id == memberId }
        if (member != null) {
            uiState = uiState.copy(
                memberId = member.id,
                name = member.name,
                info = member.info,
                photoUrl = member.photoUrl
            )
        }
    }

    fun onNameChange(value: String) {
        uiState = uiState.copy(name = value, errorMessageRes = null)
    }

    fun onInfoChange(value: String) {
        uiState = uiState.copy(info = value)
    }

    fun onPhotoPicked(uri: Uri) {
        uiState = uiState.copy(photoUri = uri, errorMessageRes = null, saved = false)
    }

    fun save() {
        val name = uiState.name.trim()
        val photoUri = uiState.photoUri
        if (name.isEmpty()) {
            uiState = uiState.copy(errorMessageRes = R.string.error_name_required)
            return
        }
        if (uiState.memberId == null && photoUri == null) {
            uiState = uiState.copy(errorMessageRes = R.string.error_photo_required)
            return
        }

        uiState = uiState.copy(isSaving = true, errorMessageRes = null)
        viewModelScope.launch {
            try {
                val bitmap = photoUri?.let { withContext(Dispatchers.IO) { decodeBitmap(it) } }
                val faces = bitmap?.let { faceDetector.process(InputImage.fromBitmap(it, 0)).await() }
                
                if (bitmap != null && faces.orEmpty().isEmpty()) {
                    uiState = uiState.copy(isSaving = false, errorMessageRes = R.string.error_no_face)
                    return@launch
                }
                
                if (faces != null && faces.size > 1) {
                    uiState = uiState.copy(isSaving = false, errorMessageRes = R.string.error_multiple_faces)
                    return@launch
                }

                val face = faces?.firstOrNull()
                val prepared = if (bitmap != null && face != null) {
                    withContext(Dispatchers.Default) {
                        FaceAligner.prepareForEmbedding(bitmap, face, FaceEmbeddingModel.INPUT_SIZE)
                    }
                } else null

                if (bitmap != null && prepared == null) {
                    uiState = uiState.copy(isSaving = false, errorMessageRes = R.string.error_face_quality_low)
                    return@launch
                }

                val embedding = prepared?.let { withContext(Dispatchers.Default) { embeddingModel.embed(it) } }
                val photoBytes = bitmap?.let { bmp ->
                    withContext(Dispatchers.Default) {
                        ByteArrayOutputStream().apply { bmp.compress(Bitmap.CompressFormat.JPEG, 90, this) }.toByteArray()
                    }
                }

                if (uiState.memberId == null) {
                    // New registration: must have bitmap/embedding
                    if (embedding == null || photoBytes == null) {
                         // Should not happen due to checks above, but safety first
                        uiState = uiState.copy(isSaving = false, errorMessageRes = R.string.error_save_failed)
                        return@launch
                    }
                    memberRepository.registerMember(name, uiState.info.trim(), embedding, FaceEmbeddingModel.MODEL_TAG, photoBytes)
                } else {
                    // Update existing
                    memberRepository.updateMember(
                        id = uiState.memberId!!,
                        name = name,
                        info = uiState.info.trim(),
                        embedding = embedding,
                        embeddingModel = if (embedding != null) FaceEmbeddingModel.MODEL_TAG else null,
                        photoBytes = photoBytes
                    )
                }
                uiState = RegistrationUiState(saved = true)
            } catch (t: Throwable) {
                uiState = uiState.copy(isSaving = false, errorMessageRes = R.string.error_save_failed)
            }
        }
    }

    private fun decodeBitmap(uri: Uri): Bitmap {
        val bitmap = appContext.contentResolver.openInputStream(uri)?.use { 
            BitmapFactory.decodeStream(it) 
        } ?: throw IllegalStateException("Failed to decode bitmap")

        val orientation = appContext.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

        if (degrees == 0) return bitmap

        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) bitmap.recycle()
        return rotated
    }

    override fun onCleared() {
        super.onCleared()
        faceDetector.close()
    }
}
