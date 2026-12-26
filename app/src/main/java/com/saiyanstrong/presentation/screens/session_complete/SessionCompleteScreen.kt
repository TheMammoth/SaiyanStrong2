package com.saiyanstrong.presentation.screens.session_complete

import android.app.Activity
import androidx.activity.compose.BackHandler
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaTextField
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.material.icons.filled.Delete
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SectionGap
import com.saiyanstrong.presentation.components.StatRow
import com.saiyanstrong.presentation.components.StatTile
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.saiyanstrong.presentation.components.SHARE_CARD_HEIGHT_PX
import com.saiyanstrong.presentation.components.SHARE_CARD_WIDTH_PX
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.PendingClip
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.WorkFormatter
import com.saiyanstrong.domain.util.StageStep
import com.saiyanstrong.domain.util.automaticName
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.toAnalyseText
import com.saiyanstrong.domain.util.videosText
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.presentation.components.HiddenShareCard
import com.saiyanstrong.presentation.components.ShareCardCapture
import com.saiyanstrong.presentation.components.WhyKjSheet
import com.saiyanstrong.presentation.components.missingSetsNote
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.saiyanstrong.domain.util.PrKind
import com.saiyanstrong.presentation.components.DeleteButton
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.NumberPadLayout
import com.saiyanstrong.presentation.components.PadState
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.StageLine
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.components.splitUnit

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
    /** A video that isn't analysed yet. */
    onOpenClip: (PendingClip) -> Unit = {},
    viewModel: SessionCompleteViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exerciseRows by viewModel.exerciseRows.collectAsStateWithLifecycle()
    val barPathBySetId by viewModel.barPathBySetId.collectAsStateWithLifecycle()
    val liftStyles by viewModel.liftStyles.collectAsStateWithLifecycle()
    val showMeasureBodyCard by viewModel.showMeasureBodyCard.collectAsStateWithLifecycle()
    val workContext by viewModel.workContext.collectAsStateWithLifecycle()
    val analysesBySetId by viewModel.analysesBySetId.collectAsStateWithLifecycle()
    val clipsBySetId by viewModel.clipsBySetId.collectAsStateWithLifecycle()
    val chapter by viewModel.chapter.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val shareCard = remember { ShareCardCapture() }

    val hasOwnPad by viewModel.hasOwnPad.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    // Another app, the phone locked, or another screen on top.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.afterSaving()
        if (activity?.isChangingConfigurations != true) viewModel.onLeave()
    }
    BackHandler { if (uiState.prStep is PrStep.Page) viewModel.onPrPageDone() else viewModel.onBack() }
    LaunchedEffect(uiState.isClosed) { if (uiState.isClosed) onBack() }
    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onDone(uiState.newStage) }
    LaunchedEffect(uiState.isDeleted) { if (uiState.isDeleted) onDeleted() }

    when (val step = uiState.prStep) {
        PrStep.Looking -> return Box(Modifier.fillMaxSize().background(LocalManga.current.paper))
        is PrStep.Page -> return PrPage(step.prs, onShare = viewModel::onSharePr, onContinue = viewModel::onPrPageDone)
        PrStep.Done -> Unit
    }

    uiState.session?.let { session ->
        HiddenShareCard(shareCard, SHARE_CARD_WIDTH_PX, SHARE_CARD_HEIGHT_PX) {
            ShareCardContent(session = session, powerLevel = uiState.powerLevel, prs = chapter?.prs.orEmpty(), analysesBySetId = analysesBySetId)
        }
    }

    SessionCompleteContent(
        hasOwnPad = hasOwnPad,
        session = uiState.session,
        powerLevel = uiState.powerLevel,
        exerciseRows = exerciseRows,
        chapter = chapter,
        barPathBySetId = barPathBySetId,
        analysesBySetId = analysesBySetId,
        clipsBySetId = clipsBySetId, onOpenClip = { clip -> viewModel.afterSaving { onOpenClip(clip) } },
        workContext = workContext,
        showMeasureBodyCard = showMeasureBodyCard,
        onMeasureBody = { viewModel.afterSaving { viewModel.onMeasureBodyCardDone(); onOpenBodyMeasurements() } },
        onDismissMeasureBody = viewModel::onMeasureBodyCardDone,
        liftStyles = liftStyles, onSetStyle = viewModel::onSetStyle,
        onOpenAnalysis = { id -> viewModel.afterSaving { onOpenAnalysis(id) } },
        onCompareAnalysis = { id -> viewModel.afterSaving { onCompareAnalysis(id) } },
        titleInput = uiState.titleInput, noteInput = uiState.noteInput, onNoteChange = viewModel::onNoteChange, onChangeTimes = viewModel::onChangeTimes,
        isTemplateSaved = uiState.isTemplateSaved,
        onTitleChange = viewModel::onTitleChange,
        onDone = viewModel::onDone,
        onRepeat = uiState.session?.takeIf { !viewModel.isJustFinished && it.exerciseLogs.isNotEmpty() }?.let { { viewModel.afterSaving { onRepeat(it.id) } } },
        onDeleteSession = viewModel::onDeleteSession,
        onSaveAsTemplate = viewModel::onSaveAsTemplate,
        onEditSet = viewModel::onEditSet, onTypeSet = viewModel::onTypeSet,
        onDeleteSet = viewModel::onDeleteSet,
        onShare = {
            viewModel.afterSaving {
                scope.launch {
                    // The hidden card is drawn again with the numbers just saved.
                    repeat(2) { withFrameNanos { } }
                    shareCard.capture()?.let(viewModel::onShare)
                }
            }
        }
    )
}

@Composable
internal fun SessionCompleteContent(
    /** false = the phone's keyboard types the numbers. */
    hasOwnPad: Boolean = false,
    session: WorkoutSession?,
    powerLevel: PowerLevel?,
    exerciseRows: List<ExerciseRow>,
    chapter: Chapter? = null,
    barPathBySetId: Map<Long, BarPathAnalysis> = emptyMap(),
    analysesBySetId: Map<Long, VideoAnalysisSummary> = emptyMap(),
    clipsBySetId: Map<Long, PendingClip> = emptyMap(),
    onOpenClip: (PendingClip) -> Unit = {},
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
    onTypeSet: (setLogId: Long, typed: TypedSet?) -> Unit = { _, _ -> },
    onDeleteSet: (Long) -> Unit = {},
    onShare: () -> Unit = {}
) {
    val colors = LocalManga.current
    val work = remember(session, workContext) {
        if (session != null && workContext != null) WorkSummary.of(session.exerciseLogs, workContext) else null
    }
    var showWhyKj by remember { mutableStateOf(false) }
    var openLogIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    if (showWhyKj) WhyKjSheet(onDismiss = { showWhyKj = false })
    val pad = if (hasOwnPad) remember { PadState() } else null
    NumberPadLayout(pad, Modifier.background(colors.paper)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SaiyanSpacing.Screen)
        ) {
            Spacer(Modifier.height(16.dp))
            FitText("Chapter ${chapter?.number ?: "…"}", SaiyanType.Display, colors.ink)
            session?.let {
                Text(
                    "${DateFormat.getDateInstance(DateFormat.FULL).format(Date(it.dateMs))}, ${formatDuration(it.durationMs)}",
                    style = SaiyanType.Small, color = colors.muted
                )
                if (clipsBySetId.isNotEmpty()) Text(
                    "${toAnalyseText(clipsBySetId.size)}. Open the lift and tap ▶ Analyse.", style = SaiyanType.Body, color = colors.ink,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                ChapterPanels(titleInput.ifBlank { automaticName(it.dateMs) }, exerciseRows, chapter?.prs.orEmpty().groupBy { it.exercise.id }, chapter?.nextDay)
            }

            if (onRepeat != null) {
                Spacer(Modifier.height(SaiyanSpacing.Gap))
                MangaButton("Do it again", onRepeat, Modifier.fillMaxWidth())
                Text(
                    "Opens a new workout with the same exercises and all sets filled in.",
                    style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(SaiyanSpacing.Gap))
            ResultNumbers(session, powerLevel, work, onWhyKj = { showWhyKj = true })

            if (showMeasureBodyCard) {
                Spacer(Modifier.height(SaiyanSpacing.Gap))
                MangaPanel("measure body") {
                    Text("Measure your body once to see real work instead of tonnage.", style = SaiyanType.Body, color = colors.ink)
                    Spacer(Modifier.height(10.dp))
                    TwoButtons(
                        { SecondaryButton("Not now", onDismissMeasureBody, it) },
                        { SecondaryButton("Measure now", onMeasureBody, it) }
                    )
                }
            }

            if (exerciseRows.isNotEmpty()) {
                SectionGap()
                Text(
                    "Your sets, ${exerciseRows.size} ${if (exerciseRows.size == 1) "exercise" else "exercises"}",
                    style = SaiyanType.Title, color = colors.ink
                )
                Text(
                    "Tap a lift to see its sets. Tap a number to change it, hold a set to delete it.",
                    style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(bottom = 8.dp)
                )
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exerciseRows.forEach { row ->
                        key(row.logId) {
                            ExerciseResultCard(
                                row = row, isOpen = row.logId in openLogIds,
                                onToggle = { openLogIds = if (row.logId in openLogIds) openLogIds - row.logId else openLogIds + row.logId },
                                barPathBySetId = barPathBySetId,
                                clipsBySetId = clipsBySetId, onOpenClip = onOpenClip,
                                analysesBySetId = analysesBySetId, onOpenAnalysis = onOpenAnalysis, onCompareAnalysis = onCompareAnalysis,
                                onEditSet = onEditSet, onTypeSet = onTypeSet, onDeleteSet = onDeleteSet,
                                workFor = { set -> workContext?.workFor(row.exerciseId, set) },
                                styles = liftStyles[row.exerciseId].orEmpty(), onSetStyle = onSetStyle
                            )
                        }
                    }
                }
            }

            SectionGap()
            MangaTextField(
                titleInput, onTitleChange, Modifier.fillMaxWidth(), label = "Name",
                placeholder = session?.let { automaticName(it.dateMs) }
            )
            Spacer(Modifier.height(8.dp))
            MangaTextField(noteInput, onNoteChange, Modifier.fillMaxWidth(), label = "Note", singleLine = false)
            Spacer(Modifier.height(8.dp))
            session?.let { StartAndEnd(it, onChangeTimes) }

            Spacer(Modifier.height(SaiyanSpacing.Gap))
            TwoButtons(
                {
                    SecondaryButton(
                        if (isTemplateSaved) "Template saved" else "Save as template", onSaveAsTemplate, it, enabled = !isTemplateSaved, seed = "template"
                    )
                },
                { SecondaryButton("Share card", onShare, it) }
            )
            Spacer(Modifier.height(SaiyanSpacing.Section))
        }

        // ── Pinned actions ──────────────────────────────────────────
        var showDeleteConfirm by remember { mutableStateOf(false) }
        if (showDeleteConfirm) {
            ConfirmDialog(
                title = "Delete session?",
                message = "This workout and all its sets will be permanently deleted." +
                    videosText((analysesBySetId.keys + clipsBySetId.keys).size, clipsBySetId.size)?.let { " Also $it." }.orEmpty(),
                onConfirm = onDeleteSession,
                onDismiss = { showDeleteConfirm = false }
            )
        }
        // The number pad takes their place.
        if (pad?.isOpen != true) HorizontalDivider(thickness = 3.dp, color = colors.ink)
        if (pad?.isOpen != true) Row(
            Modifier.fillMaxWidth().background(colors.paper).padding(horizontal = SaiyanSpacing.Screen, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeleteButton("Delete", { showDeleteConfirm = true })
            if (onRepeat != null) SecondaryButton("Done", onDone, Modifier.weight(1f)) else MangaButton("Done", onDone, Modifier.weight(1f))
        }
    }
}

/** Next to each other, or one under the other with big text. */
@Composable
private fun TwoButtons(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    if (isBigText()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

/** Work, power and hard sets, the small lines about the work, and the stage. */
@Composable
private fun ResultNumbers(session: WorkoutSession?, powerLevel: PowerLevel?, work: WorkSummary?, onWhyKj: () -> Unit) {
    val colors = LocalManga.current
    val (workNumber, workUnit) = splitUnit(work?.kilojoules?.let { WorkFormatter.format(it, work.estimated) } ?: "—")
    val sets = session?.exerciseLogs?.sumOf { it.sets.size } ?: 0
    val tonnage = session?.let { WeightFormatter.formatVolume(it.totalVolumeKg) }
    val tiles = listOf<@Composable (Modifier) -> Unit>(
        { StatTile("Work", workNumber, it, unit = workUnit) },
        { StatTile("Power", "+%,d".format(session?.powerEarned ?: 0), it) },
        { StatTile("Hard sets", work?.let { w -> "${w.hardSets}" } ?: "—", it, caption = "of $sets") },
    )
    if (isBigText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { tile -> Row(Modifier.height(IntrinsicSize.Min)) { tile(Modifier.fillMaxWidth()) } }
    } else StatRow { tiles.forEach { tile -> tile(Modifier.weight(1f)) } }

    val details = listOfNotNull(
        work?.kilojoules?.let { WorkFormatter.formatKwh(it, work.estimated) }, tonnage?.let { "$it tonnage" }, work?.let { missingSetsNote(it.missingSets) }
    )
    if (details.isNotEmpty()) Text(details.joinToString(", "), style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 8.dp))
    SmallButton("Why kJ?", onWhyKj, Modifier.padding(top = 8.dp))

    powerLevel?.let { level ->
        Spacer(Modifier.height(SaiyanSpacing.Gap))
        MangaPanel("stage") {
            Text("Power level", style = SaiyanType.Small, color = colors.muted)
            FitText("%,d".format(level.current), SaiyanType.Display, colors.ink)
            Spacer(Modifier.height(8.dp))
            StageLine(level)
        }
    }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%dh %02dm".format(s / 3600, (s % 3600) / 60)
    else "%dm %02ds".format(s / 60, s % 60)
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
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
            exerciseRows = previewRows,
            chapter = Chapter(47, listOf(previewPr(2, "Squat (Barbell)", 190.0, 2, PrKind.REPS)), nextDay = "Bench day"),
            titleInput = "",
            onTitleChange = {},
            onDone = {},
            onDeleteSession = {}
        )
    }
}
