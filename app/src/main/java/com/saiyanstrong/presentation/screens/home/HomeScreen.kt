package com.saiyanstrong.presentation.screens.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.model.AppUpdate
import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.usecase.BarPathQuota
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScouterGauge
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SectionGap
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.components.StatRow
import com.saiyanstrong.presentation.components.StatTile
import com.saiyanstrong.presentation.screens.workout.ExercisePickerSheet
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.WorkFormatter
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    onStartWorkout: () -> Unit,
    onViewHistory: () -> Unit,
    onSettings: () -> Unit = {},
    onStartBarPathAnalysis: (exerciseId: Int) -> Unit = {},
    onOpenCoachUpgrade: () -> Unit = {},
    onOpenRecaps: () -> Unit = {},
    onOpenWeek: () -> Unit = {},
    programCard: @Composable () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val powerLevel by viewModel.powerLevel.collectAsStateWithLifecycle()
    val dashboardStats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val thisWeekStats by viewModel.thisWeekStats.collectAsStateWithLifecycle()
    val bodyWeightLogs by viewModel.bodyWeightLogs.collectAsStateWithLifecycle()
    val dotsScore by viewModel.dotsScore.collectAsStateWithLifecycle()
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
        powerLevel = powerLevel,
        dashboardStats = dashboardStats,
        thisWeekStats = thisWeekStats,
        bodyWeightLogs = bodyWeightLogs,
        dotsScore = dotsScore,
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
        programCard = programCard
    )
}

@Composable
internal fun HomeContent(
    powerLevel: PowerLevel?,
    dashboardStats: DashboardStats,
    thisWeekStats: WeekStats,
    updateAvailable: AppUpdate?,
    downloadState: UpdateDownloadState,
    onStartWorkout: () -> Unit,
    onViewHistory: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    updateStatus: String = "",
    onRetryUpdateCheck: () -> Unit = {},
    bodyWeightLogs: List<BodyWeightLog> = emptyList(),
    dotsScore: Double? = null,
    onLogBodyWeight: (Double) -> Unit = {},
    exercises: List<Exercise> = emptyList(),
    exerciseUsage: Map<Int, ExerciseUsage> = emptyMap(),
    barPathQuota: BarPathQuota = BarPathQuota(0, isUnlimited = false),
    onStartBarPathAnalysis: (exerciseId: Int) -> Unit = {},
    onOpenCoachUpgrade: () -> Unit = {},
    onOpenRecaps: () -> Unit = {},
    onOpenWeek: () -> Unit = {},
    programCard: @Composable () -> Unit = {}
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

    Scaffold(containerColor = Void) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            ScreenHeader(title = "Saiyan Strong", actions = {
                IconButton(onClick = { showPowerInfoSheet = true }) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = "What is Power Level?", tint = TextMuted)
                }
            })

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

            // ── Hero: Power Level in its ki aura ───────────────────────────
            Box(
                Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        showPowerInfoSheet = true
                    },
                contentAlignment = Alignment.Center
            ) {
                ScouterGauge(
                    powerCurrent = powerLevel?.current ?: 0,
                    stageLabel = powerLevel?.stage?.label ?: "Scanning",
                    progressToNext = powerLevel?.progressToNext ?: 0f
                )
            }
            Text(
                nextStageLine(powerLevel),
                style = SaiyanType.Small,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = SaiyanSpacing.Screen).padding(bottom = 16.dp)
            )

            Column(Modifier.padding(horizontal = SaiyanSpacing.Screen)) {
                StatRow {
                    StatTile("Streak", "${dashboardStats.streakWeeks} wk", Modifier.weight(1f))
                    StatTile(
                        "This week",
                        thisWeekStats.workKj?.let { WorkFormatter.format(it, thisWeekStats.workEstimated) } ?: "—",
                        Modifier.weight(1f),
                        caption = listOfNotNull(
                            thisWeekStats.workKj?.let { WorkFormatter.formatKwh(it) },
                            if (thisWeekStats.sessions > 0) WeightFormatter.formatVolume(thisWeekStats.volumeKg) else null
                        ).joinToString("\n").ifEmpty { null },
                        onClick = onOpenWeek
                    )
                    StatTile("DOTS", dotsScore?.let { "%.1f".format(it) } ?: "—", Modifier.weight(1f))
                }
                Spacer(Modifier.height(SaiyanSpacing.Gap))
                programCard()
                SaiyanButton(onClick = onStartWorkout, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start workout", style = SaiyanType.Heading)
                }

                Spacer(Modifier.height(SaiyanSpacing.Gap))
                // Video analysis is the signature feature: its own card, not hidden in a tile.
                ArmorCard(
                    highlight = LocalSaiyanAccent.current,
                    onClick = { if (barPathQuota.isExhausted) showQuotaUpsell = true else showExercisePicker = true }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = LocalSaiyanAccent.current, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Analyse a lift video", style = SaiyanType.Heading, color = TextHigh)
                            Text(
                                "Record or upload a set to see bar speed, path and sticking point. " + when {
                                    barPathQuota.isUnlimited -> "Unlimited with Coach."
                                    barPathQuota.isExhausted -> "Monthly free limit reached."
                                    else -> "${barPathQuota.usedThisMonth} of ${barPathQuota.limit} free this month."
                                },
                                style = SaiyanType.Small, color = TextMuted
                            )
                        }
                    }
                }

                SectionGap()
                SectionTitle("Tools")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolTile(
                        icon = Icons.Filled.MonitorWeight,
                        title = "Bodyweight",
                        caption = bodyWeightLogs.firstOrNull()?.let { WeightFormatter.format(it.weightKg) } ?: "Log it",
                        onClick = { showBodyWeight = true },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        icon = Icons.Filled.EmojiEvents,
                        title = "Recaps",
                        caption = "Weeks and months",
                        onClick = onOpenRecaps,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (dashboardStats.bigThree.any { it.bestE1RmKg > 0.0 }) {
                    SectionGap()
                    SectionTitle("Best estimated 1RM")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dashboardStats.bigThree.forEach { lift -> LiftTile(lift, Modifier.weight(1f)) }
                    }
                }

                SectionGap()
                SectionTitle("Last 12 weeks", action = "History", onAction = onViewHistory)
                HeatStrip(dashboardStats.heat, Modifier.fillMaxWidth().clickable(onClick = onViewHistory))

                Spacer(Modifier.height(SaiyanSpacing.Section))
                val isGithubDistribution = BuildConfig.DISTRIBUTION == "github"
                Text(
                    if (isGithubDistribution && updateStatus.isNotBlank())
                        "Version ${BuildConfig.VERSION_NAME}: $updateStatus. Tap to check again."
                    else "Version ${BuildConfig.VERSION_NAME}",
                    style = SaiyanType.Small,
                    color = TextMuted.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isGithubDistribution) Modifier.clickable(onClick = onRetryUpdateCheck) else Modifier)
                        .padding(vertical = 8.dp)
                )
                Spacer(Modifier.height(SaiyanSpacing.Screen))
            }
        }
    }
}

/** "64% of the way to Super Saiyan 2 (50,000)", or the top-stage line. */
private fun nextStageLine(powerLevel: PowerLevel?): String {
    powerLevel ?: return ""
    val next = SaiyanStage.entries.firstOrNull { it.threshold > powerLevel.current }
        ?: return "Highest stage reached"
    val pct = (powerLevel.progressToNext * 100).roundToInt()
    return "$pct% of the way to ${next.label} (${"%,d".format(next.threshold)})"
}

// ── Dashboard pieces ─────────────────────────────────────────────────────────

/** One tool on Home: icon, name, a one-line status. */
@Composable
private fun ToolTile(icon: ImageVector, title: String, caption: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .heightIn(min = 108.dp)
            .clip(ArmorShapeSmall)
            .background(Armor)
            .border(1.dp, Hairline, ArmorShapeSmall)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = LocalSaiyanAccent.current, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = TextHigh, maxLines = 1)
        Text(caption, style = SaiyanType.Small, color = TextMuted, maxLines = 2)
    }
}

@Composable
private fun LiftTile(lift: LiftStat, modifier: Modifier = Modifier) {
    val accent = LocalSaiyanAccent.current
    Column(
        modifier
            .clip(ArmorShapeSmall)
            .background(ArmorRaised)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(liftName(lift.label), style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f), maxLines = 1)
            SparkLine(lift.spark, accent, Modifier.width(32.dp).height(14.dp))
        }
        Text(
            if (lift.bestE1RmKg > 0.0) WeightFormatter.formatOneRm(lift.bestE1RmKg) else "—",
            style = SaiyanType.Number.copy(fontSize = 18.sp), color = TextHigh, maxLines = 1
        )
    }
}

private fun liftName(label: String) = when (label) {
    "SQ" -> "Squat"
    "BP" -> "Bench"
    "DL" -> "Deadlift"
    else -> label
}

@Composable
internal fun SparkLine(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.min()
        val maxVal = values.max()
        val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        val stepX = size.width / (values.size - 1).toFloat()
        val pts = values.mapIndexed { i, v ->
            Offset(i * stepX, size.height * (1f - ((v - minVal) / range).toFloat() * 0.8f - 0.1f))
        }
        for (i in 0 until pts.size - 1) {
            drawLine(color.copy(alpha = 0.85f), pts[i], pts[i + 1], strokeWidth = 1.5.dp.toPx())
        }
    }
}

/** One cell per week, brighter = more sessions; the current week is outlined. */
@Composable
private fun HeatStrip(heat: List<Int>, modifier: Modifier = Modifier) {
    val accent = LocalSaiyanAccent.current
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        heat.forEachIndexed { index, count ->
            val alpha = when {
                count <= 0 -> 0.08f
                count == 1 -> 0.35f
                count == 2 -> 0.6f
                else -> 0.95f
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(ChipShape)
                    .background(accent.copy(alpha = alpha))
                    .then(if (index == heat.lastIndex) Modifier.border(1.dp, TextHigh.copy(alpha = 0.8f), ChipShape) else Modifier)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF14080B)
@Composable
internal fun HomeContentPreview() {
    SaiyanTheme(stage = SaiyanStage.SSJ1) {
        HomeContent(
            powerLevel = PowerLevel(current = 32_450, stage = SaiyanStage.SSJ1, nextStageThreshold = 50_000, progressToNext = 0.62f),
            dashboardStats = DashboardStats(
                streakWeeks = 4,
                bigThree = listOf(
                    LiftStat("SQ", 172.5, listOf(150.0, 155.0, 160.0, 158.0, 165.0, 172.5)),
                    LiftStat("BP", 117.5, listOf(105.0, 110.0, 108.0, 112.5, 117.5)),
                    LiftStat("DL", 210.0, listOf(180.0, 190.0, 195.0, 205.0, 210.0))
                ),
                heat = listOf(1, 2, 0, 3, 2, 2, 1, 3, 2, 4, 3, 2)
            ),
            thisWeekStats = WeekStats(sessions = 3, volumeKg = 12_400.0, workKj = 86.4, topLiftKg = 210.0, topLiftName = "Deadlift"),
            bodyWeightLogs = listOf(BodyWeightLog(2, 1_700_100_000_000, 84.2), BodyWeightLog(1, 1_700_000_000_000, 84.8)),
            dotsScore = 312.4,
            updateAvailable = null,
            downloadState = UpdateDownloadState.Idle,
            onStartWorkout = {},
            onViewHistory = {},
            onDownloadUpdate = {},
            onDismissUpdate = {}
        )
    }
}
