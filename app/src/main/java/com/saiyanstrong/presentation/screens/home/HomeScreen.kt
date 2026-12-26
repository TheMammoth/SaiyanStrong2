package com.saiyanstrong.presentation.screens.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.model.AppUpdate
import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.usecase.BarPathQuota
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.PowerPanel
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SectionGap
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.components.StageLine
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.screens.workout.ExercisePickerSheet
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter

@Composable
fun HomeScreen(
    onStartWorkout: () -> Unit,
    onViewHistory: () -> Unit,
    onSettings: () -> Unit = {},
    onStartBarPathAnalysis: (exerciseId: Int) -> Unit = {},
    onOpenCoachUpgrade: () -> Unit = {},
    onOpenRecaps: () -> Unit = {},
    onOpenWeek: () -> Unit = {},
    onOpenBuiltIn: (key: String) -> Unit = {},
    onOpenPrograms: () -> Unit = {},
    programCard: @Composable () -> Unit = {},
    /** The unfinished workout with the red Continue; null = none. */
    runningCard: (@Composable () -> Unit)? = null,
    /** The videos that aren't analysed yet. */
    clipsLine: @Composable () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val start by viewModel.start.collectAsStateWithLifecycle()
    val starterPrograms by viewModel.starterPrograms.collectAsStateWithLifecycle()
    val powerLevel by viewModel.powerLevel.collectAsStateWithLifecycle()
    val dashboardStats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val thisWeekStats by viewModel.thisWeekStats.collectAsStateWithLifecycle()
    val bodyWeightLogs by viewModel.bodyWeightLogs.collectAsStateWithLifecycle()
    val dots by viewModel.dots.collectAsStateWithLifecycle()
    val updateAvailable by viewModel.updateAvailable.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val exerciseUsage by viewModel.exerciseUsage.collectAsStateWithLifecycle()
    val barPathQuota by viewModel.barPathQuota.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(downloadState) {
        if (downloadState is UpdateDownloadState.Ready) {
            val uri = (downloadState as UpdateDownloadState.Ready).uri
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(intent)
            viewModel.onInstallConsumed()
        }
    }

    HomeContent(
        start = start,
        powerLevel = powerLevel,
        dashboardStats = dashboardStats,
        thisWeekStats = thisWeekStats,
        bodyWeightLogs = bodyWeightLogs,
        dots = dots,
        updateAvailable = updateAvailable,
        downloadState = downloadState,
        onStartWorkout = onStartWorkout,
        onViewHistory = onViewHistory,
        onDownloadUpdate = {
            if (!viewModel.canInstallPackages()) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } else {
                viewModel.onDownloadUpdate()
            }
        },
        onDismissUpdate = viewModel::onDismissUpdate,
        updateStatus = updateStatus,
        onRetryUpdateCheck = viewModel::retryUpdateCheck,
        onLogBodyWeight = viewModel::onLogBodyWeight,
        exercises = exercises,
        exerciseUsage = exerciseUsage,
        barPathQuota = barPathQuota,
        onStartBarPathAnalysis = onStartBarPathAnalysis,
        onOpenCoachUpgrade = onOpenCoachUpgrade,
        onOpenRecaps = onOpenRecaps,
        onOpenWeek = onOpenWeek,
        starterPrograms = starterPrograms,
        onOpenBuiltIn = onOpenBuiltIn,
        onOpenPrograms = onOpenPrograms,
        programCard = programCard,
        runningCard = runningCard,
        clipsLine = clipsLine
    )
}

@Composable
internal fun HomeContent(
    /** Null = still loading, like the numbers below. */
    start: HomeStart?,
    powerLevel: PowerLevel?,
    dashboardStats: DashboardStats?,
    thisWeekStats: WeekStats?,
    updateAvailable: AppUpdate?,
    downloadState: UpdateDownloadState,
    onStartWorkout: () -> Unit,
    onViewHistory: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    updateStatus: String = "",
    onRetryUpdateCheck: () -> Unit = {},
    bodyWeightLogs: List<BodyWeightLog> = emptyList(),
    dots: Dots? = null,
    onLogBodyWeight: (Double) -> Unit = {},
    exercises: List<Exercise> = emptyList(),
    exerciseUsage: Map<Int, ExerciseUsage> = emptyMap(),
    barPathQuota: BarPathQuota = BarPathQuota(0, isUnlimited = false),
    onStartBarPathAnalysis: (exerciseId: Int) -> Unit = {},
    onOpenCoachUpgrade: () -> Unit = {},
    onOpenRecaps: () -> Unit = {},
    onOpenWeek: () -> Unit = {},
    starterPrograms: List<BuiltInProgram> = emptyList(),
    onOpenBuiltIn: (key: String) -> Unit = {},
    onOpenPrograms: () -> Unit = {},
    programCard: @Composable () -> Unit = {},
    runningCard: (@Composable () -> Unit)? = null,
    clipsLine: @Composable () -> Unit = {}
) {
    var showPowerInfoSheet by remember { mutableStateOf(false) }
    var showExercisePicker by remember { mutableStateOf(false) }
    var showQuotaUpsell by remember { mutableStateOf(false) }
    var showBodyWeight by remember { mutableStateOf(false) }

    if (showExercisePicker) {
        ExercisePickerSheet(
            exercises = exercises,
            usage = exerciseUsage,
            onExerciseSelected = { exercise ->
                showExercisePicker = false
                onStartBarPathAnalysis(exercise.id)
            },
            onDismiss = { showExercisePicker = false }
        )
    }
    if (showQuotaUpsell) {
        ConfirmDialog(
            title = "Free limit reached",
            message = "You've used all ${barPathQuota.limit} free bar speed analyses this month. " +
                "Coach unlocks unlimited analyses.",
            confirmLabel = "UPGRADE",
            onConfirm = onOpenCoachUpgrade,
            onDismiss = { showQuotaUpsell = false }
        )
    }
    if (showPowerInfoSheet) {
        PowerLevelInfoSheet(
            currentPower = powerLevel?.current ?: 0,
            currentStage = powerLevel?.stage,
            onDismiss = { showPowerInfoSheet = false }
        )
    }
    if (showBodyWeight) {
        BodyWeightSheet(logs = bodyWeightLogs, onLog = onLogBodyWeight, onDismiss = { showBodyWeight = false })
    }

    val isFirstDay = start?.hasWorkouts == false
    // The panel waits for both, or the first day would start with a number in a burst.
    val shownPower = powerLevel.takeIf { start != null }

    Scaffold(containerColor = LocalManga.current.paper) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(SaiyanSpacing.Screen)
        ) {
            AnimatedVisibility(
                visible = updateAvailable != null,
                enter = slideInVertically { -it },
                exit = slideOutVertically { -it }
            ) {
                UpdateBanner(
                    tagName = updateAvailable?.tagName ?: "",
                    downloadState = downloadState,
                    onDownload = onDownloadUpdate,
                    onDismiss = onDismissUpdate
                )
            }

            runningCard?.invoke()
            PowerPanel(shownPower, Modifier.panelEnter(0), isFirstDay = isFirstDay, onInfo = { showPowerInfoSheet = true })
            Spacer(Modifier.height(SaiyanSpacing.Gap))
            StageLine(shownPower)
            Spacer(Modifier.height(SaiyanSpacing.Gap))
            Box(Modifier.panelEnter(1)) { StatTiles(dashboardStats, thisWeekStats, dots, onOpenWeek) }
            Spacer(Modifier.height(SaiyanSpacing.Gap))

            // One red button: the running workout, else the program's day (both on their cards), else a free workout.
            programCard()
            if (start?.hasProgram == true || start != null && runningCard != null) {
                SecondaryButton("Start another workout", onStartWorkout, Modifier.fillMaxWidth())
            } else if (start != null) MangaButton("Start workout", onStartWorkout, Modifier.fillMaxWidth())
            if (isFirstDay && start?.hasProgram == false) {
                SectionGap()
                StarterPrograms(starterPrograms, onOpenBuiltIn, onOpenPrograms)
            }

            clipsLine()
            Spacer(Modifier.height(SaiyanSpacing.Gap))
            ScanCard(
                barPathQuota, onClick = { if (barPathQuota.isExhausted) showQuotaUpsell = true else showExercisePicker = true },
                modifier = Modifier.panelEnter(3)
            )

            SectionGap()
            SectionTitle("Tools")
            ToolTiles(
                bodyWeight = bodyWeightLogs.firstOrNull()?.let { WeightFormatter.format(it.weightKg) } ?: "Log it",
                recaps = if (isFirstDay) "After week 1" else "Weeks and months",
                onBodyWeight = { showBodyWeight = true }, onRecaps = onOpenRecaps
            )

            SectionGap()
            SectionTitle("Best estimated 1RM")
            BestLifts(dashboardStats?.bigThree)

            SectionGap()
            SectionTitle("Last 12 weeks", action = "History", onAction = onViewHistory)
            WeekBoxes(dashboardStats?.heat.orEmpty(), Modifier.fillMaxWidth().clickable(onClickLabel = "History", onClick = onViewHistory))
            Text(
                "Workouts per week. The last box is this week.", style = SaiyanType.Small, color = LocalManga.current.muted,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(Modifier.height(SaiyanSpacing.Section))
            VersionLine(updateStatus, onRetryUpdateCheck)
        }
    }
}

/** A tap checks for an update again, except in the Play Store version. */
@Composable
private fun VersionLine(updateStatus: String, onRetryUpdateCheck: () -> Unit) {
    val isGithubDistribution = BuildConfig.DISTRIBUTION == "github"
    val version = "Saiyan Strong ${BuildConfig.VERSION_NAME}"
    Text(
        if (isGithubDistribution && updateStatus.isNotBlank()) "$version: $updateStatus. Tap to check again." else version,
        style = SaiyanType.Small, color = LocalManga.current.muted, textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isGithubDistribution) Modifier.clickable(onClick = onRetryUpdateCheck) else Modifier)
            .padding(vertical = 8.dp)
    )
}

@Composable
private fun HomePreviewOf(start: HomeStart?, power: PowerLevel?, dashboard: DashboardStats?, programCard: @Composable () -> Unit = {}) = SaiyanTheme {
    val hasWorkouts = start?.hasWorkouts == true
    HomeContent(
        start = start,
        powerLevel = power,
        dashboardStats = dashboard,
        thisWeekStats = when {
            start == null -> null
            hasWorkouts -> WeekStats(sessions = 3, volumeKg = 12_400.0, workKj = 86.4, topLiftKg = 210.0, topLiftName = "Deadlift")
            else -> WeekStats()
        },
        bodyWeightLogs = if (hasWorkouts) listOf(BodyWeightLog(2, 1_700_100_000_000, 84.2)) else emptyList(),
        dots = start?.let { Dots(312.4.takeIf { hasWorkouts }) },
        updateAvailable = null,
        downloadState = UpdateDownloadState.Idle,
        onStartWorkout = {},
        onViewHistory = {},
        onDownloadUpdate = {},
        onDismissUpdate = {},
        programCard = programCard
    )
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun HomePreview() = HomePreviewOf(
    HomeStart(hasWorkouts = true, hasProgram = false),
    PowerLevel(current = 32_450, stage = SaiyanStage.SSJ1, nextStageThreshold = 50_000, progressToNext = 0.41f),
    DashboardStats(
        streakWeeks = 4,
        bigThree = listOf(
            LiftStat("SQ", 172.5, listOf(150.0, 155.0, 160.0, 158.0, 165.0, 172.5)),
            LiftStat("BP", 117.5, listOf(105.0, 110.0, 108.0, 112.5, 117.5)),
            LiftStat("DL", 210.0, listOf(180.0, 190.0, 195.0, 205.0, 210.0))
        ),
        heat = listOf(1, 2, 0, 3, 2, 2, 1, 3, 2, 4, 3, 2)
    )
)

@PreviewLightDark
@Composable
private fun HomeFirstDayPreview() = HomePreviewOf(
    HomeStart(hasWorkouts = false, hasProgram = false),
    PowerLevel(current = 0, stage = SaiyanStage.BASE, nextStageThreshold = 20_000, progressToNext = 0f),
    DashboardStats(bigThree = listOf("SQ", "BP", "DL").map { LiftStat(it, 0.0, emptyList()) }, heat = List(12) { 0 })
)

@Preview(name = "Loading")
@Composable
private fun HomeLoadingPreview() = HomePreviewOf(null, null, null)
