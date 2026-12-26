package com.saiyanstrong.presentation.screens.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.CloudBackup
import com.saiyanstrong.domain.repository.BackupRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.usecase.RestoreBackupUseCase
import com.saiyanstrong.domain.usecase.SignInWithGoogleUseCase
import com.saiyanstrong.domain.util.userText
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RestoreOfferUiState(
    /** Null = no question. */
    val found: CloudBackup.Found? = null,
    val isRestoring: Boolean = false,
    val error: String? = null,
)

/** After signing in on a phone without a finished workout: is there a backup? Asks once per sign-in. */
@HiltViewModel
class RestoreOfferViewModel @Inject constructor(
    signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val backupRepository: BackupRepository,
    private val sessionRepository: SessionRepository,
    private val restoreBackupUseCase: RestoreBackupUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(RestoreOfferUiState())
    val uiState: StateFlow<RestoreOfferUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { signInWithGoogleUseCase.signedIn.collect { look() } }
    }

    private suspend fun look() {
        if (sessionRepository.getPhoneContent().first().workouts > 0) return
        val found = backupRepository.lookInCloud() as? CloudBackup.Found ?: return
        if (!_uiState.value.isRestoring) _uiState.value = RestoreOfferUiState(found)
    }

    fun onRestore() {
        val found = _uiState.value.found ?: return
        if (_uiState.value.isRestoring) return
        _uiState.value = RestoreOfferUiState(found, isRestoring = true)
        viewModelScope.launch {
            _uiState.value = restoreBackupUseCase.execute().fold(
                onSuccess = { RestoreOfferUiState() },
                onFailure = { RestoreOfferUiState(found, error = it.userText(RESTORE_FAILED_TEXT)) }
            )
        }
    }

    fun onNotNow() {
        if (!_uiState.value.isRestoring) _uiState.value = RestoreOfferUiState()
    }
}

/** Over every page, the intro too. */
@Composable
fun RestoreOffer(viewModel: RestoreOfferViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RestoreOfferDialog(uiState, viewModel::onRestore, viewModel::onNotNow)
}

@Composable
private fun RestoreOfferDialog(uiState: RestoreOfferUiState, onRestore: () -> Unit, onNotNow: () -> Unit) {
    val found = uiState.found ?: return
    // Nothing is on this phone yet, so "Restore" is the main button here and not a dangerous one.
    MangaDialog(
        "We found your backup", onNotNow,
        buttons = {
            SmallButton("Not now", onNotNow, Modifier.weight(1f), enabled = !uiState.isRestoring)
            SaiyanButton(onRestore, Modifier.weight(1f), enabled = !uiState.isRestoring) {
                Text(if (uiState.isRestoring) "Restoring…" else "Restore", textAlign = TextAlign.Center)
            }
        }
    ) {
        val colors = LocalManga.current
        Text("From ${found.dateText()}. Do you want it on this phone?", style = SaiyanType.Body, color = colors.ink)
        uiState.error?.let { Text("! $it", style = SaiyanType.Body, color = colors.redText) }
    }
}

@ScreenPreviews
@Composable
private fun RestoreOfferPreview() = SaiyanTheme {
    RestoreOfferDialog(RestoreOfferUiState(CloudBackup.Found(1_766_700_000_000L, 198, isOurs = false), error = RESTORE_FAILED_TEXT), {}, {})
}
