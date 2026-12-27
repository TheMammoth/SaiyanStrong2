package com.zudon.app.presentation.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.AppUpdate
import com.zudon.app.domain.model.AuthUser
import com.zudon.app.domain.model.CloudBackup
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.util.toAnalyseText
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.RowLine
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme

@Composable
fun SettingsScreen(
    onReplayIntro: () -> Unit = {},
    onShowOpening: (RecapKind) -> Unit = {},
    onManageCoachMode: () -> Unit = {},
    onOpenBodyMeasurements: () -> Unit = {},
    onOpenRomList: () -> Unit = {},
    onOpenLicences: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val checkState by viewModel.checkState.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val useFemaleDots by viewModel.useFemaleDotsFormula.collectAsStateWithLifecycle()
    val defaultRestSeconds by viewModel.defaultRestSeconds.collectAsStateWithLifecycle()
    val mvtSettings by viewModel.mvtSettings.collectAsStateWithLifecycle()
    val recapNotifications by viewModel.recapNotifications.collectAsStateWithLifecycle()
    val restTimerSoundsEnabled by viewModel.restTimerSoundsEnabled.collectAsStateWithLifecycle()
    val hasOwnNumberPad by viewModel.hasOwnNumberPad.collectAsStateWithLifecycle()
    val restVibrationEnabled by viewModel.restVibrationEnabled.collectAsStateWithLifecycle()
    val dropSoundEnabled by viewModel.dropSoundEnabled.collectAsStateWithLifecycle()
    val openingSoundEnabled by viewModel.openingSoundEnabled.collectAsStateWithLifecycle()
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val cloudBackup by viewModel.cloudBackup.collectAsStateWithLifecycle()
    val replaceQuestion by viewModel.replaceQuestion.collectAsStateWithLifecycle()
    val isSigningIn by viewModel.isSigningIn.collectAsStateWithLifecycle()
    val isBackingUp by viewModel.isBackingUp.collectAsStateWithLifecycle()
    val clipCount by viewModel.clipCount.collectAsStateWithLifecycle()
    val isRestoring by viewModel.isRestoring.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val coachStatus by viewModel.coachStatus.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val bodyProfileLabel by viewModel.bodyProfileLabel.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(downloadState) {
        if (downloadState is DownloadState.Ready) {
            val uri = (downloadState as DownloadState.Ready).uri
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(intent)
            viewModel.consumeInstall()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Every time Settings opens with somebody signed in, and after signing in here.
    LaunchedEffect(authUser?.id) { if (authUser != null) viewModel.onLookInCloud() }

    replaceQuestion?.let { ReplaceBackupDialog(it, onReplace = viewModel::onReplaceBackup, onDismiss = viewModel::onKeepBackup) }

    if (showRestoreConfirm) {
        val lastBackupLabel = (cloudBackup as? CloudBackup.Found)?.dateText() ?: "an earlier backup"
        ConfirmDialog(
            title = "RESTORE FROM BACKUP?",
            message = "Local data will be replaced with your backup from $lastBackupLabel. This cannot be undone." +
                if (clipCount > 0) " Not replaced: ${toAnalyseText(clipCount)}." else "",
            confirmLabel = "Restore",
            onConfirm = { viewModel.onRestoreBackup() },
            onDismiss = { showRestoreConfirm = false }
        )
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = LocalManga.current.ink,
                    contentColor = LocalManga.current.onInk,
                    actionColor = LocalManga.current.onInk
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Settings is a tab: no back arrow.
            ScreenHeader(title = "Settings")
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Section)
            ) {
                SettingsGroup(0) { LookSection(appearance, viewModel::onChangeAppearance) }
                SettingsGroup(1) {
                    TrainingSection(
                        defaultRestSeconds, viewModel::onAdjustDefaultRest,
                        restTimerSoundsEnabled, viewModel::onToggleRestTimerSounds,
                        restVibrationEnabled, viewModel::onToggleRestVibration,
                        dropSoundEnabled, viewModel::onToggleDropSound,
                        openingSoundEnabled, viewModel::onToggleOpeningSound,
                        hasOwnNumberPad, viewModel::onPickNumberPad,
                        recapNotifications, viewModel::onToggleRecapNotifications,
                        useFemaleDots, viewModel::onToggleDotsFormula
                    )
                }
                SettingsGroup(2) { SlowestSpeedSection(mvtSettings, viewModel::onChangeMvt, viewModel::onToggleLearnMvt) }
                SettingsGroup(3) { BodySection(bodyProfileLabel, onOpenBodyMeasurements, onOpenRomList) }
                SettingsGroup(4) {
                    AccountSection(
                        user = authUser, isSigningIn = isSigningIn, onSignIn = { viewModel.onSignInClick(context) }, onSignOut = viewModel::onSignOut,
                        cloudBackup = cloudBackup, onLookAgain = viewModel::onLookInCloud, isBackingUp = isBackingUp, onBackUp = viewModel::onBackupNow,
                        isRestoring = isRestoring, onRestore = { showRestoreConfirm = true },
                        coachStatus = coachStatus, onManageCoachMode = onManageCoachMode,
                        isDeleting = isDeletingAccount, onDeleteAccount = viewModel::onDeleteAccount
                    )
                }
                SettingsGroup(5) {
                    AppSection(
                        onReplayIntro, onShowOpening,
                        // A phone without a browser: nothing happens instead of a crash.
                        { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) } },
                        onOpenLicences,
                        checkState, downloadState, viewModel::checkForUpdate,
                        onDownload = { update ->
                            if (!viewModel.canInstallPackages()) {
                                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                            } else {
                                viewModel.downloadUpdate(update)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BodySection(bodyProfileLabel: String, onOpenBodyMeasurements: () -> Unit, onOpenRomList: () -> Unit) {
    SectionHeader("Body")
    SettingsPanel("body") {
        ActionRow("Body measurements", onOpenBodyMeasurements, value = bodyProfileLabel)
        RowLine()
        ActionRow("Range of motion", onOpenRomList, value = "All exercises", hint = "How far the bar travels in each lift")
    }
}

@Composable
private fun SettingsPreviewPage(isSignedIn: Boolean) = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        TrainingPreviewSection()
        SettingsGroup(2) { SlowestSpeedSection(emptyMap(), { _, _ -> }, {}) }
        SettingsGroup(3) { BodySection("180 cm", {}, {}) }
        SettingsGroup(4) {
            AccountSection(
                user = AuthUser("1", "a.very.long.address@example.com", null, null).takeIf { isSignedIn }, isSigningIn = false, onSignIn = {}, onSignOut = {},
                cloudBackup = CloudBackup.Unknown, onLookAgain = {}, isBackingUp = false, onBackUp = {}, isRestoring = false, onRestore = {},
                coachStatus = CoachStatusUiState(), onManageCoachMode = {},
                isDeleting = false, onDeleteAccount = {}, showsDelete = true
            )
        }
        SettingsGroup(5) {
            AppSection(
                {}, {}, {}, {}, UpdateCheckState.UpdateAvailable(AppUpdate("v0.145.0", "")), DownloadState.InProgress(40), {}, {},
                export = { DataExportContent(DataExportState.FAILED) {} }
            )
        }
    }
}

@Composable
private fun TrainingPreviewSection() = SettingsGroup(1) { TrainingSection(90, {}, true, {}, false, {}, true, {}, true, {}, true, {}, true, {}, false, {}) }

@ScreenPreviews
@Composable
private fun SettingsPreview() = SettingsPreviewPage(isSignedIn = true)

@ScreenPreviews
@Composable
private fun SettingsSignedOutPreview() = SettingsPreviewPage(isSignedIn = false)
