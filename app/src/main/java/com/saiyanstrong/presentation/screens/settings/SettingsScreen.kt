package com.saiyanstrong.presentation.screens.settings

import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.MangaNight
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.TextHigh
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.TextMuted
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onReplayIntro: () -> Unit = {},
    onManageCoachMode: () -> Unit = {},
    onOpenBodyMeasurements: () -> Unit = {},
    onOpenRomList: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val checkState by viewModel.checkState.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val useFemaleDots by viewModel.useFemaleDotsFormula.collectAsStateWithLifecycle()
    val defaultRestSeconds by viewModel.defaultRestSeconds.collectAsStateWithLifecycle()
    val mvtSettings by viewModel.mvtSettings.collectAsStateWithLifecycle()
    val recapNotifications by viewModel.recapNotifications.collectAsStateWithLifecycle()
    val restTimerSoundsEnabled by viewModel.restTimerSoundsEnabled.collectAsStateWithLifecycle()
    val restVibrationEnabled by viewModel.restVibrationEnabled.collectAsStateWithLifecycle()
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val backupInfo by viewModel.backupInfo.collectAsStateWithLifecycle()
    val isSigningIn by viewModel.isSigningIn.collectAsStateWithLifecycle()
    val isBackingUp by viewModel.isBackingUp.collectAsStateWithLifecycle()
    val isRestoring by viewModel.isRestoring.collectAsStateWithLifecycle()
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

    if (showRestoreConfirm) {
        val lastBackupLabel = backupInfo?.let {
            DateFormat.getDateTimeInstance().format(Date(it.lastBackupAtMs))
        } ?: "an earlier backup"
        ConfirmDialog(
            title = "RESTORE FROM BACKUP?",
            message = "Local data will be replaced with your backup from $lastBackupLabel. This cannot be undone.",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                
                .padding(padding)
        ) {
            // Settings is a tab: no back arrow ([onBack] kept for callers).
            ScreenHeader(title = "Settings")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsGroup(0) { LookSection(appearance, viewModel::onChangeAppearance) }
                HorizontalDivider(color = TextHigh)
                SettingsGroup(1) {
                    // ── Account section ────────────────────────────────────
                    SectionHeader("Account")
                    val user = authUser
                    if (user == null) {
                        Text(
                            "Sign in to back up your training history to the cloud. The app works fully offline either way.",
                            color = TextMuted, fontSize = 13.sp
                        )
                        ActionButton(
                            seed = "sign in", text = if (isSigningIn) "Signing in…" else "Sign in with Google",
                            color = NeonGreen,
                            enabled = !isSigningIn
                        ) {
                            viewModel.onSignInClick(context)
                        }
                    } else {
                        SettingsRow("Signed in as", user.email ?: user.displayName ?: "Google account")
                        val lastBackupText = backupInfo?.let {
                            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.lastBackupAtMs))
                        } ?: "Never"
                        SettingsRow("Last backup", lastBackupText)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                ActionButton(
                                    seed = "back up", text = if (isBackingUp) "Backing up…" else "Back up now",
                                    color = NeonGreen,
                                    enabled = !isBackingUp
                                ) { viewModel.onBackupNow() }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                ActionButton(
                                    seed = "restore", text = if (isRestoring) "Restoring…" else "Restore from backup",
                                    color = PowerAmber,
                                    enabled = !isRestoring && backupInfo != null
                                ) { showRestoreConfirm = true }
                            }
                        }
                        ActionButton(text = "Sign out", color = DangerRed) { viewModel.onSignOut() }
                    }

                    // ── Coach Mode section — only meaningful once signed in ─
                    if (user != null) {
                        HorizontalDivider(color = TextHigh)
                        SectionHeader("Coach mode")
                        when {
                            coachStatus.isLoading -> {
                                Text("Checking…", color = TextMuted, fontSize = 13.sp)
                            }
                            coachStatus.isCoach -> {
                                val expiryText = coachStatus.entitlementExpiresAtMs?.let {
                                    "Active until ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))}"
                                } ?: "Active"
                                SettingsRow("Status", expiryText, valueColor = NeonGreen)
                            }
                            else -> {
                                Text(
                                    "Not a coach yet. You can still enter an invite code from a coach below.",
                                    color = TextMuted, fontSize = 13.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onManageCoachMode() }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (coachStatus.isCoach) "Manage invites & linked athletes" else "Invite codes & linked coaches",
                                color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold
                            )
                            Text("→", color = NeonGreen, fontSize = 16.sp)
                        }
                    }
                }
                HorizontalDivider(color = TextHigh)
                SettingsGroup(2) {

                    // ── Training section ──────────────────────────────────
                    SectionHeader("Training")
                    Box(Modifier.clickable { onOpenBodyMeasurements() }) {
                        SettingsRow("Body measurements", bodyProfileLabel, valueColor = NeonGreen)
                    }
                    Box(Modifier.clickable { onOpenRomList() }) {
                        SettingsRow("Range of motion", "All exercises", valueColor = NeonGreen)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cutBox("Default rest timer", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Default rest timer", color = TextMuted, fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "−15s",
                                color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black,
                                modifier = Modifier.clickable { viewModel.onAdjustDefaultRest(-15) }.padding(8.dp)
                            )
                            Text(
                                "%d:%02d".format(defaultRestSeconds / 60, defaultRestSeconds % 60),
                                color = NeonGreen, fontSize = 15.sp, fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Text(
                                "+15s",
                                color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black,
                                modifier = Modifier.clickable { viewModel.onAdjustDefaultRest(15) }.padding(8.dp)
                            )
                        }
                    }
                    Text(
                        "Used for every exercise unless you set a per-exercise rest timer from the ⋮ menu in a workout.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cutBox("DOTS formula", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                            .clickable { viewModel.onToggleDotsFormula(!useFemaleDots) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("DOTS formula", color = TextMuted, fontSize = 13.sp)
                        Text(
                            if (useFemaleDots) "Female" else "Male",
                            color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "Tap to switch. DOTS scores your squat + bench + deadlift total relative to bodyweight.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cutBox("Rest timer sounds", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                            .clickable { viewModel.onToggleRestTimerSounds(!restTimerSoundsEnabled) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rest timer sounds", color = TextMuted, fontSize = 13.sp)
                        Text(
                            if (restTimerSoundsEnabled) "On" else "Off",
                            color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "Tap to switch. Plays a tick at 3 s left and a bell when the rest is over. Your music gets quieter while it rings.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cutBox("Rest vibration", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                            .clickable { viewModel.onToggleRestVibration(!restVibrationEnabled) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vibrate when the rest is over", color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            if (restVibrationEnabled) "On" else "Off",
                            color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "Tap to switch. Also with the phone locked or on silent.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    RecapNotificationsRow(
                        on = recapNotifications,
                        onToggle = viewModel::onToggleRecapNotifications
                    )
                    MvtSettingsSection(
                        settings = mvtSettings,
                        onChange = viewModel::onChangeMvt,
                        onToggleLearn = viewModel::onToggleLearnMvt
                    )
                }
                HorizontalDivider(color = TextHigh)
                SettingsGroup(3) {

                    SectionHeader("Your data")
                    DataExportSection()

                    HorizontalDivider(color = TextHigh)

                    // ── About section ─────────────────────────────────────
                    SectionHeader("About")
                    SettingsRow("App", "SaiyanStrong")
                    SettingsRow("Version", "v${BuildConfig.VERSION_NAME}")
                    SettingsRow("Build", "${BuildConfig.VERSION_CODE}")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cutBox("Replay intro", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                            .clickable { onReplayIntro() }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Replay intro", color = TextMuted, fontSize = 13.sp)
                        Text("▶", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    // ── Updates section — sideload channel only; Play Store policy ──────
                    // forbids self-updating apps, so this whole surface is dark on that flavor.
                    if (BuildConfig.DISTRIBUTION == "github") {
                    HorizontalDivider(color = TextHigh)

                    SectionHeader("Updates")

                    when (val state = checkState) {
                        is UpdateCheckState.Idle -> {
                            SettingsRow("Status", "Not checked yet")
                        }
                        is UpdateCheckState.Checking -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonGreen, strokeWidth = 2.dp)
                                Text("Checking GitHub…", color = TextMuted, fontSize = 13.sp)
                            }
                        }
                        is UpdateCheckState.UpToDate -> {
                            SettingsRow("Status", "Up to date  ✓", valueColor = NeonGreen)
                            SettingsRow("Current", "v${state.version}")
                        }
                        is UpdateCheckState.UpdateAvailable -> {
                            SettingsRow("Status", "Update available!", valueColor = PowerAmber)
                            SettingsRow("Current", "v${BuildConfig.VERSION_NAME}")
                            SettingsRow("Latest", state.update.tagName, valueColor = PowerAmber)
                            Spacer(Modifier.height(4.dp))

                            when (val dl = downloadState) {
                                is DownloadState.InProgress -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PowerAmber, strokeWidth = 2.dp)
                                        Text("Downloading… ${dl.percent}%", color = PowerAmber, fontSize = 13.sp)
                                    }
                                }
                                is DownloadState.Failed -> {
                                    Text("Download failed: ${dl.reason}", color = DangerRed, fontSize = 13.sp)
                                    Spacer(Modifier.height(4.dp))
                                    ActionButton("Retry download", PowerAmber) {
                                        viewModel.downloadUpdate(state.update)
                                    }
                                }
                                else -> {
                                    ActionButton("DOWNLOAD ${state.update.tagName}", PowerAmber) {
                                        if (!viewModel.canInstallPackages()) {
                                            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                            }
                                            context.startActivity(intent)
                                        } else {
                                            viewModel.downloadUpdate(state.update)
                                        }
                                    }
                                }
                            }
                        }
                        is UpdateCheckState.Error -> {
                            SettingsRow("Status", "Error", valueColor = DangerRed)
                            Text(
                                state.message,
                                color = DangerRed,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    ActionButton(
                        text = if (checkState is UpdateCheckState.Checking) "Checking…" else "Check for updates",
                        color = NeonGreen,
                        enabled = checkState !is UpdateCheckState.Checking
                    ) {
                        viewModel.checkForUpdate()
                    }
                    } // DISTRIBUTION == "github"

                    HorizontalDivider(color = TextHigh)

                    // ── Debug section ─────────────────────────────────────
                    SectionHeader("Debug info")
                    SettingsRow("Package", "com.saiyanstrong")
                    SettingsRow("Version name used for comparison", "v${BuildConfig.VERSION_NAME}")
                    if (BuildConfig.DISTRIBUTION == "github") {
                        SettingsRow("Update API", "api.github.com/repos/TheMammoth/SaiyanStrong2")
                    }
                }
            }

            // ── Telemetry bar ─────────────────────────────────────────
            Text(
                "// SaiyanStrong v${BuildConfig.VERSION_NAME} build ${BuildConfig.VERSION_CODE} //",
                color = MangaNight.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MangaNight.paper)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}
