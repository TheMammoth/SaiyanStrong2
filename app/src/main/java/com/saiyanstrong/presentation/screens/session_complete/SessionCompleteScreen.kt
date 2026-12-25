package com.saiyanstrong.presentation.screens.session_complete

import androidx.activity.compose.BackHandler
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaTextField
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SectionGap
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.components.StatRow
import com.saiyanstrong.presentation.components.StatTile
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.WorkFormatter
import com.saiyanstrong.domain.util.StageStep
import com.saiyanstrong.domain.util.automaticName
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.presentation.components.HiddenShareCard
import com.saiyanstrong.presentation.components.ShareCardCapture
import com.saiyanstrong.presentation.components.WhyKjSheet
import com.saiyanstrong.presentation.components.missingSetsNote
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun SessionCompleteScreen(
    /** With the stage this workout reached, if its page has to be shown. */
    onDone: (newStage: StageStep?) -> Unit,
    /** Back to where it was opened from. */
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    /** Starts a new workout with all sets of this one. */
    onRepeat: (sessionId: Long) -> Unit = {},
    onOpenAnalysis: (analysisId: Long) -> Unit = {},
    onCompareAnalysis: (analysisId: Long) -> Unit = {},
    onOpenBodyMeasurements: () -> Unit = {},
    viewModel: SessionCompleteViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exerciseRows by viewModel.exerciseRows.collectAsStateWithLifecycle()
    val barPathBySetId by viewModel.barPathBySetId.collectAsStateWithLifecycle()
    val liftStyles by viewModel.liftStyles.collectAsStateWithLifecycle()
    val showMeasureBodyCard by viewModel.showMeasureBodyCard.collectAsStateWithLifecycle()
    val workContext by viewModel.workContext.collectAsStateWithLifecycle()
    val analysesBySetId by viewModel.analysesBySetId.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val shareCard = remember { ShareCardCapture() }

    BackHandler(onBack = viewModel::onBack)
    LaunchedEffect(uiState.isClosed) { if (uiState.isClosed) onBack() }
    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onDone(uiState.newStage) }
    LaunchedEffect(uiState.isDeleted) { if (uiState.isDeleted) onDeleted() }

    uiState.session?.let { session ->
        HiddenShareCard(shareCard, SHARE_CARD_WIDTH_PX, SHARE_CARD_HEIGHT_PX) {
            ShareCardContent(session = session, powerLevel = uiState.powerLevel, analysesBySetId = analysesBySetId)
        }
    }

    SessionCompleteContent(
        session = uiState.session,
        powerLevel = uiState.powerLevel,
        exerciseRows = exerciseRows,
        barPathBySetId = barPathBySetId,
        analysesBySetId = analysesBySetId,
        workContext = workContext,
        showMeasureBodyCard = showMeasureBodyCard,
        onMeasureBody = { viewModel.onMeasureBodyCardDone(); onOpenBodyMeasurements() },
        onDismissMeasureBody = viewModel::onMeasureBodyCardDone,
        liftStyles = liftStyles, onSetStyle = viewModel::onSetStyle,
        onOpenAnalysis = onOpenAnalysis, onCompareAnalysis = onCompareAnalysis,
        titleInput = uiState.titleInput, noteInput = uiState.noteInput, onNoteChange = viewModel::onNoteChange, onChangeTimes = viewModel::onChangeTimes,
        isTemplateSaved = uiState.isTemplateSaved,
        onTitleChange = viewModel::onTitleChange,
        onDone = viewModel::onDone,
        onRepeat = uiState.session?.takeIf { !viewModel.isJustFinished && it.exerciseLogs.isNotEmpty() }?.let { { onRepeat(it.id) } },
        onDeleteSession = viewModel::onDeleteSession,
        onSaveAsTemplate = viewModel::onSaveAsTemplate,
        onEditSet = viewModel::onEditSet,
        onDeleteSet = viewModel::onDeleteSet,
        onShare = {
            scope.launch { shareCard.capture()?.let(viewModel::onShare) }
        }
    )
}

@Composable
internal fun SessionCompleteContent(
    session: WorkoutSession?,
    powerLevel: PowerLevel?,
    exerciseRows: List<ExerciseRow>,
    barPathBySetId: Map<Long, BarPathAnalysis> = emptyMap(),
    analysesBySetId: Map<Long, VideoAnalysisSummary> = emptyMap(),
    workContext: WorkContext? = null,
    showMeasureBodyCard: Boolean = false,
    onMeasureBody: () -> Unit = {},
    onDismissMeasureBody: () -> Unit = {},
    liftStyles: Map<Int, List<LiftStyle>> = emptyMap(),
    onSetStyle: (setLogId: Long, styleId: Long?) -> Unit = { _, _ -> },
    onOpenAnalysis: (Long) -> Unit = {},
    onCompareAnalysis: (Long) -> Unit = {},
    titleInput: String,
    noteInput: String = "",
    onNoteChange: (String) -> Unit = {},
    onChangeTimes: (startMs: Long, endMs: Long) -> Unit = { _, _ -> },
    isTemplateSaved: Boolean = false,
    onTitleChange: (String) -> Unit,
    onDone: () -> Unit,
    /** The red button of a workout opened from the history; null = it was just finished, and Done is the red one. */
    onRepeat: (() -> Unit)? = null,
    onDeleteSession: () -> Unit,
    onSaveAsTemplate: () -> Unit = {},
    onEditSet: (Long, Double, Int, Boolean) -> Unit = { _, _, _, _ -> },
    onDeleteSet: (Long) -> Unit = {},
    onShare: () -> Unit = {}
) {
    val accent = LocalSaiyanAccent.current
    val work = remember(session, workContext) {
        if (session != null && workContext != null) WorkSummary.of(session.exerciseLogs, workContext) else null
    }
    var showWhyKj by remember { mutableStateOf(false) }
    if (showWhyKj) WhyKjSheet(onDismiss = { showWhyKj = false })
    Column(Modifier.fillMaxSize().background(Void)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SaiyanSpacing.Screen)
        ) {
            Spacer(Modifier.height(20.dp))

            // ── Header: the big moment ──────────────────────────────
            Text(
                "SESSION COMPLETE!",
                style = SaiyanType.Display,
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                session?.let { DateFormat.getDateInstance(DateFormat.FULL).format(Date(it.dateMs)) } ?: "",
                style = SaiyanType.Small,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(SaiyanSpacing.Gap))
            MangaTextField(
                titleInput, onTitleChange, Modifier.fillMaxWidth(), label = "Name",
                placeholder = session?.let { automaticName(it.dateMs) }
            )
            Spacer(Modifier.height(8.dp))
            MangaTextField(noteInput, onNoteChange, Modifier.fillMaxWidth(), label = "Note", singleLine = false)
            Spacer(Modifier.height(8.dp))
            session?.let { StartAndEnd(it, onChangeTimes) }

            if (onRepeat != null) {
                Spacer(Modifier.height(SaiyanSpacing.Gap))
                MangaButton("Do it again", onRepeat, Modifier.fillMaxWidth())
                Text(
                    "Opens a new workout with the same exercises and all sets filled in.",
                    style = SaiyanType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(SaiyanSpacing.Section))

            // ── Work + power ──────────────────────────────────────
            ArmorCard("result", highlight = accent) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("Work", style = SaiyanType.Small, color = TextMuted)
                        Text(
                            work?.kilojoules?.let { WorkFormatter.format(it, work.estimated) } ?: "—",
                            style = SaiyanType.Number.copy(fontSize = 34.sp, lineHeight = 38.sp), color = TextHigh
                        )
                        work?.kilojoules?.let {
                            Text(WorkFormatter.formatKwh(it, work.estimated), style = SaiyanType.Body, color = TextHigh)
                        }
                        work?.let {
                            Text("${it.hardSets} hard ${if (it.hardSets == 1) "set" else "sets"}", style = SaiyanType.Body, color = TextHigh)
                        }
                        Text(
                            session?.let { "${WeightFormatter.formatVolume(it.totalVolumeKg)} tonnage" } ?: "",
                            style = SaiyanType.Small, color = TextMuted
                        )
                        work?.let { missingSetsNote(it.missingSets) }?.let {
                            Text(it, style = SaiyanType.Small, color = TextMuted)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Power earned", style = SaiyanType.Small, color = TextMuted)
                        Text("+%,d".format(session?.powerEarned ?: 0), style = SaiyanType.Number, color = accent)
                    }
                }
                Text(
                    "Why kJ?", style = SaiyanType.Small, color = accent,
                    modifier = Modifier.clip(ChipShape).clickable { showWhyKj = true }.padding(vertical = 8.dp)
                )
                powerLevel?.let { level ->
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(level.stage.label, style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = accent, modifier = Modifier.weight(1f))
                        Text("%,d".format(level.current), style = SaiyanType.Small, color = TextMuted)
                    }
                    Spacer(Modifier.height(6.dp))
                    StageProgressBar(progress = level.progressToNext, color = accent, modifier = Modifier.fillMaxWidth().height(6.dp))
                }
            }

            if (showMeasureBodyCard) {
                Spacer(Modifier.height(SaiyanSpacing.Gap))
                ArmorCard("measure body") {
                    Text("Measure your body once to see real work instead of tonnage.", style = SaiyanType.Body, color = TextHigh)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Not now", onClick = onDismissMeasureBody, modifier = Modifier.weight(1f))
                        SecondaryButton("Measure now", onClick = onMeasureBody, modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(Modifier.height(SaiyanSpacing.Gap))
            StatRow {
                StatTile("Duration", session?.let { formatDuration(it.durationMs) } ?: "—", Modifier.weight(1f), valueColor = TextHigh)
                StatTile("Sets", "${session?.exerciseLogs?.sumOf { it.sets.size } ?: 0}", Modifier.weight(1f), valueColor = TextHigh)
                StatTile("Exercises", "${session?.exerciseLogs?.size ?: 0}", Modifier.weight(1f), valueColor = TextHigh)
            }

            // ── Results ─────────────────────────────────────────────
            if (exerciseRows.isNotEmpty()) {
                SectionGap()
                SectionTitle("Results")
                Text(
                    "Tap a number to change it. Hold a set to delete it.",
                    style = SaiyanType.Small, color = TextMuted,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exerciseRows.forEach { row ->
                        ExerciseResultCard(
                            row = row, barPathBySetId = barPathBySetId,
                            analysesBySetId = analysesBySetId, onOpenAnalysis = onOpenAnalysis, onCompareAnalysis = onCompareAnalysis,
                            onEditSet = onEditSet, onDeleteSet = onDeleteSet,
                            workFor = { set -> workContext?.workFor(row.exerciseId, set) },
                            styles = liftStyles[row.exerciseId].orEmpty(), onSetStyle = onSetStyle
                        )
                    }
                }
            }

            SectionGap()

            // ── Template + share ────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    if (isTemplateSaved) "Template saved" else "Save as template",
                    onClick = onSaveAsTemplate,
                    enabled = !isTemplateSaved, seed = "template",
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton("Share card", onClick = onShare, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(SaiyanSpacing.Section))
        }

        // ── Pinned actions ──────────────────────────────────────────
        var showDeleteConfirm by remember { mutableStateOf(false) }
        if (showDeleteConfirm) {
            ConfirmDialog(
                title = "Delete session?",
                message = "This workout and all its sets will be permanently deleted.",
                onConfirm = onDeleteSession,
                onDismiss = { showDeleteConfirm = false }
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(Armor)
                .padding(horizontal = SaiyanSpacing.Screen, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = Danger, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete", style = SaiyanType.Body, color = Danger)
            }
            if (onRepeat != null) SecondaryButton("Done", onDone, Modifier.weight(1f))
            else SaiyanButton(onClick = onDone, modifier = Modifier.weight(1f)) {
                Text("Done", style = SaiyanType.Heading)
            }
        }
    }
}

@Composable
private fun StageProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val track = LocalManga.current.muted.copy(alpha = 0.35f)
    Canvas(modifier = modifier) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = track, cornerRadius = radius)
        val width = size.width * progress.coerceIn(0f, 1f)
        if (width > 0f) drawRoundRect(color = color, size = Size(width, size.height), cornerRadius = radius)
    }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%dh %02dm".format(s / 3600, (s % 3600) / 60)
    else "%dm %02ds".format(s / 60, s % 60)
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0A09)
@Composable
internal fun SessionCompletePreview() {
    SaiyanTheme {
        SessionCompleteContent(
            session = WorkoutSession(
                id = 1, dateMs = 1_700_000_000_000, durationMs = 3_720_000,
                exerciseLogs = emptyList(), totalVolumeKg = 4250.0, powerEarned = 612
            ),
            powerLevel = PowerLevel(
                current = 14_500, stage = SaiyanStage.SSJ1,
                nextStageThreshold = 50_000, progressToNext = 0.7f
            ),
            exerciseRows = listOf(
                ExerciseRow("Bench Press (Barbell)", 100.0, 112.5, 45, 4),
                ExerciseRow("Squat (Barbell)", 140.0, 155.0, 36, 3),
                ExerciseRow("Deadlift", 160.0, 176.0, 20, 2)
            ),
            titleInput = "",
            onTitleChange = {},
            onDone = {},
            onDeleteSession = {}
        )
    }
}
