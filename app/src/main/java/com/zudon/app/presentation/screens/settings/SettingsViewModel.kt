package com.zudon.app.presentation.screens.settings

import com.zudon.app.domain.model.Appearance
import com.zudon.app.domain.model.MvtSetting
import com.zudon.app.domain.util.MvtLift
import com.zudon.app.domain.util.userText
import com.zudon.app.util.SIGN_IN_FAILED_TEXT
import kotlin.math.roundToInt

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.BuildConfig
import com.zudon.app.domain.model.AppUpdate
import com.zudon.app.domain.model.AuthUser
import com.zudon.app.domain.model.BackupOutcome
import com.zudon.app.domain.model.CloudBackup
import com.zudon.app.domain.repository.AuthRepository
import com.zudon.app.domain.repository.BackupRepository
import com.zudon.app.domain.repository.CoachRepository
import com.zudon.app.domain.repository.PendingClipRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.BackupNowUseCase
import com.zudon.app.domain.usecase.CheckForUpdateUseCase
import com.zudon.app.domain.usecase.DeleteAccountUseCase
import com.zudon.app.domain.usecase.IsCoachUseCase
import com.zudon.app.domain.usecase.RestoreBackupUseCase
import com.zudon.app.domain.usecase.SignInWithGoogleUseCase
import com.zudon.app.domain.usecase.SignOutUseCase
import com.zudon.app.util.GoogleSignInHelper
import com.zudon.app.util.UpdateInstaller
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CoachStatusUiState(
    val isLoading: Boolean = false,
    val isCoach: Boolean = false,
    val entitlementExpiresAtMs: Long? = null
)

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class UpToDate(val version: String) : UpdateCheckState()
    data class UpdateAvailable(val update: AppUpdate) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

sealed class DownloadState {
    data object Idle : DownloadState()
    data class InProgress(val percent: Int) : DownloadState()
    data class Ready(val uri: Uri) : DownloadState()
    data class Failed(val reason: String) : DownloadState()
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val checkForUpdateUseCase: CheckForUpdateUseCase,
    private val updateInstaller: UpdateInstaller,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val backupRepository: BackupRepository,
    private val googleSignInHelper: GoogleSignInHelper,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val backupNowUseCase: BackupNowUseCase,
    private val restoreBackupUseCase: RestoreBackupUseCase,
    private val coachRepository: CoachRepository,
    pendingClipRepository: PendingClipRepository,
    private val isCoachUseCase: IsCoachUseCase,
    bodyProfileRepository: com.zudon.app.domain.repository.BodyProfileRepository
) : ViewModel() {

    /** "Not set", or "180 cm · 12 Dec" for the newest body measurements. */
    val bodyProfileLabel: StateFlow<String> = bodyProfileRepository.getLatest()
        .map { profile ->
            profile?.let {
                val height = if (it.heightCm % 1.0 == 0.0) it.heightCm.toLong().toString() else "%.1f".format(java.util.Locale.US, it.heightCm)
                "$height cm · " + java.text.SimpleDateFormat("d MMM", java.util.Locale.US).format(java.util.Date(it.measuredAtMs))
            } ?: "Not set"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "Not set")


    val authUser: StateFlow<AuthUser?> = authRepository.authState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _coachStatus = MutableStateFlow(CoachStatusUiState())
    val coachStatus: StateFlow<CoachStatusUiState> = _coachStatus.asStateFlow()

    init {
        // Re-check coach status whenever sign-in state changes (including sign-out, which
        // resets to "not a coach" since there's no signed-in user to check anymore).
        authUser
            .map { it?.id }
            .distinctUntilChanged()
            .onEach { userId -> if (userId != null) refreshCoachStatus() else _coachStatus.value = CoachStatusUiState() }
            .launchIn(viewModelScope)
    }

    fun refreshCoachStatus() {
        viewModelScope.launch {
            _coachStatus.update { it.copy(isLoading = true) }
            val isCoach = isCoachUseCase.execute()
            val expiresAt = if (isCoach) coachRepository.getProfile().getOrNull()?.coachEntitlementExpiresAtMs else null
            _coachStatus.value = CoachStatusUiState(isLoading = false, isCoach = isCoach, entitlementExpiresAtMs = expiresAt)
        }
    }

    /** The videos that aren't analysed yet: a restore keeps them. */
    val clipCount: StateFlow<Int> = pendingClipRepository.clips.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val cloudBackup: StateFlow<CloudBackup> = backupRepository.cloudBackup
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudBackup.Looking)

    fun onLookInCloud() {
        viewModelScope.launch { backupRepository.lookInCloud() }
    }

    /** "Back up now" would replace this backup of another install; null = no question. */
    private val _replaceQuestion = MutableStateFlow<CloudBackup.Found?>(null)
    val replaceQuestion: StateFlow<CloudBackup.Found?> = _replaceQuestion.asStateFlow()

    fun onKeepBackup() { _replaceQuestion.value = null }

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

    private val _isBackingUp = MutableStateFlow(false)
    val isBackingUp: StateFlow<Boolean> = _isBackingUp.asStateFlow()

    private val _isRestoring = MutableStateFlow(false)
    val isRestoring: StateFlow<Boolean> = _isRestoring.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    fun onSignInClick(activityContext: Context) {
        if (_isSigningIn.value) return
        viewModelScope.launch {
            _isSigningIn.value = true
            val result = googleSignInHelper.signIn(activityContext)
                .mapCatching { tokens -> signInWithGoogleUseCase.execute(tokens.idToken, tokens.rawNonce).getOrThrow() }
            result.onFailure { e -> _snackbarEvents.emit(e.userText(SIGN_IN_FAILED_TEXT)) }
            _isSigningIn.value = false
        }
    }

    fun onSignOut() {
        viewModelScope.launch { signOutUseCase.execute() }
    }

    val isDeletingAccount: StateFlow<Boolean> = deleteAccountUseCase.isRunning

    fun onDeleteAccount() {
        if (_isBackingUp.value || _isRestoring.value) return
        viewModelScope.launch {
            deleteAccountUseCase.execute()?.let { _snackbarEvents.emit(it.message()) }
        }
    }

    fun onBackupNow() = backUp(replaceMadeAtMs = null)

    /** Only the backup the user saw the date of. */
    fun onReplaceBackup() = backUp(replaceMadeAtMs = _replaceQuestion.value?.madeAtMs)

    private fun backUp(replaceMadeAtMs: Long?) {
        if (_isBackingUp.value || _isRestoring.value || isDeletingAccount.value) return
        _isBackingUp.value = true
        viewModelScope.launch {
            val result = backupNowUseCase.execute(replaceMadeAtMs)
            _isBackingUp.value = false
            result
                .onFailure { e -> _snackbarEvents.emit(e.userText("Backup failed. Try again.")) }
                .onSuccess { outcome ->
                    when (outcome) {
                        BackupOutcome.Done -> _snackbarEvents.emit("Backup complete")
                        is BackupOutcome.NotOurs -> _replaceQuestion.value = outcome.found
                    }
                }
        }
    }

    fun onRestoreBackup() {
        if (_isRestoring.value || _isBackingUp.value) return
        viewModelScope.launch {
            _isRestoring.value = true
            restoreBackupUseCase.execute()
                .onFailure { e -> _snackbarEvents.emit(e.userText(RESTORE_FAILED_TEXT)) }
                .onSuccess { _snackbarEvents.emit("Restore complete") }
            _isRestoring.value = false
        }
    }

    val currentVersion: String = BuildConfig.VERSION_NAME

    val useFemaleDotsFormula: StateFlow<Boolean> = userRepository.getUseFemaleDotsFormula()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onToggleDotsFormula(useFemale: Boolean) {
        viewModelScope.launch { userRepository.setUseFemaleDotsFormula(useFemale) }
    }

    val defaultRestSeconds: StateFlow<Int> = userRepository.getDefaultRestSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 90)

    fun onAdjustDefaultRest(deltaSeconds: Int) {
        viewModelScope.launch {
            userRepository.setDefaultRestSeconds(defaultRestSeconds.value + deltaSeconds)
        }
    }

    val restTimerSoundsEnabled: StateFlow<Boolean> = userRepository.getRestTimerSoundsEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val hasOwnNumberPad: StateFlow<Boolean> = userRepository.getHasOwnNumberPad()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onPickNumberPad(isOwn: Boolean) {
        viewModelScope.launch { userRepository.setOwnNumberPad(isOwn) }
    }

    val restVibrationEnabled: StateFlow<Boolean> = userRepository.getRestVibrationEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onToggleRestVibration(enabled: Boolean) {
        viewModelScope.launch { userRepository.setRestVibrationEnabled(enabled) }
    }

    val dropSoundEnabled: StateFlow<Boolean> = userRepository.getDropSoundEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onToggleDropSound(enabled: Boolean) {
        viewModelScope.launch { userRepository.setDropSoundEnabled(enabled) }
    }

    val openingSoundEnabled: StateFlow<Boolean> = userRepository.getOpeningSoundEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onToggleOpeningSound(enabled: Boolean) {
        viewModelScope.launch { userRepository.setOpeningSoundEnabled(enabled) }
    }

    /** Minimum velocity thresholds per lift (speed-based e1RM). */
    val mvtSettings: StateFlow<Map<MvtLift, MvtSetting>> = userRepository.getMvtSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** −/+ 0.01 m/s, kept within 0.05–0.60. */
    fun onChangeMvt(lift: MvtLift, deltaMs: Double) {
        val current = mvtSettings.value[lift]?.mvtMs ?: lift.defaultMvtMs
        val next = ((current + deltaMs) * 100).roundToInt() / 100.0
        viewModelScope.launch { userRepository.setMvt(lift, next.coerceIn(0.05, 0.60)) }
    }

    fun onToggleLearnMvt(lift: MvtLift) {
        val learn = mvtSettings.value[lift]?.learn ?: false
        viewModelScope.launch { userRepository.setLearnMvt(lift, !learn) }
    }

    val recapNotifications: StateFlow<Boolean> = userRepository.getRecapNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onToggleRecapNotifications(on: Boolean) {
        viewModelScope.launch { userRepository.setRecapNotifications(on) }
    }

    val appearance: StateFlow<Appearance> = userRepository.getAppearance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Appearance())

    fun onChangeAppearance(appearance: Appearance) {
        viewModelScope.launch { userRepository.setAppearance(appearance) }
    }

    fun onToggleRestTimerSounds(enabled: Boolean) {
        viewModelScope.launch { userRepository.setRestTimerSoundsEnabled(enabled) }
    }

    private val _checkState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val checkState: StateFlow<UpdateCheckState> = _checkState.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    fun checkForUpdate() {
        if (_checkState.value is UpdateCheckState.Checking) return
        viewModelScope.launch {
            _checkState.value = UpdateCheckState.Checking
            try {
                val result = checkForUpdateUseCase.execute(currentVersion)
                _checkState.value = if (result != null)
                    UpdateCheckState.UpdateAvailable(result)
                else
                    UpdateCheckState.UpToDate(currentVersion)
            } catch (e: Exception) {
                _checkState.value = UpdateCheckState.Error(e.userText("Couldn't check for updates. Try again later."))
            }
        }
    }

    fun downloadUpdate(update: AppUpdate) {
        if (_downloadState.value is DownloadState.InProgress) return
        _downloadState.value = DownloadState.InProgress(0)
        viewModelScope.launch {
            val download = updateInstaller.downloadToCache(update) { percent ->
                _downloadState.value = DownloadState.InProgress(percent)
            }
            _downloadState.value = download.fold(
                onSuccess = { DownloadState.Ready(it) },
                onFailure = { DownloadState.Failed(it.userText("Download failed. Try again.")) }
            )
        }
    }

    fun canInstallPackages(): Boolean = updateInstaller.canInstallPackages()

    fun consumeInstall() { _downloadState.value = DownloadState.Idle }
}
