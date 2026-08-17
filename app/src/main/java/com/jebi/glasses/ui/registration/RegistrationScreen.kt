package com.jebi.glasses.ui.registration

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import coil.compose.AsyncImage
import com.jebi.glasses.R
import com.jebi.glasses.data.MemberRepository
import com.jebi.glasses.recognition.FaceEmbeddingModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationScreen(
    memberRepository: MemberRepository,
    embeddingModel: FaceEmbeddingModel,
    memberId: String? = null,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: RegistrationViewModel = viewModel(
        factory = viewModelFactory {
            initializer { RegistrationViewModel(context.applicationContext, memberRepository, embeddingModel) }
        }
    )

    LaunchedEffect(memberId) {
        if (memberId != null) viewModel.loadMember(memberId)
    }

    val uiState = viewModel.uiState
    val snackbarHostState = remember { SnackbarHostState() }
    val successMessage = stringResource(R.string.save_success)

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onPhotoPicked)
    }

    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            snackbarHostState.showSnackbar(successMessage)
            onBack()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.memberId == null) stringResource(R.string.nav_registration) else stringResource(R.string.edit_member_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.photoUri != null || uiState.photoUrl != null) {
                    AsyncImage(
                        model = uiState.photoUri ?: uiState.photoUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    )
                } else {
                    Text(stringResource(R.string.pick_photo), color = Color.Gray)
                }
            }
            OutlinedButton(
                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (uiState.photoUri != null || uiState.photoUrl != null) "사진 변경" else stringResource(R.string.pick_photo))
            }

            OutlinedTextField(
                value = uiState.name,
                onValueChange = viewModel::onNameChange,
                label = { Text(stringResource(R.string.name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.info,
                onValueChange = viewModel::onInfoChange,
                label = { Text(stringResource(R.string.info_label)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            uiState.errorMessageRes?.let { errorRes ->
                Text(stringResource(errorRes), color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = viewModel::save,
                enabled = !uiState.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(if (uiState.memberId == null) stringResource(R.string.save_member) else stringResource(R.string.update_member))
                }
            }
        }
    }
}
