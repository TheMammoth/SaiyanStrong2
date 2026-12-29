package com.zudon.app.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.MuscleGroup
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.util.artFor
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.LiftPicture
import com.zudon.app.presentation.components.MovingPanel
import com.zudon.app.presentation.components.panelsMove
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.SegmentedChoice
import com.zudon.app.presentation.components.StyleFilterRow
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.lastUsedLabel
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter

internal enum class ExerciseTab(val label: String) { ABOUT("About"), CHARTS("Charts"), RECORDS("Records"), HISTORY("History") }

/** The whole page scrolls, so with big text there is room for what's in the tabs. */
@Composable
fun ExerciseDetailScreen(
    onBack: () -> Unit,
    onFilmSet: (exerciseId: Int, styleId: Long) -> Unit,
    onOpenBodyMeasurements: () -> Unit,
    onOpenCoachUpgrade: () -> Unit,
    onOpenExercise: (Int) -> Unit,
    viewModel: ExerciseDetailViewModel = hiltViewModel(),
    motionViewModel: ExerciseMotionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val media by viewModel.media.collectAsStateWithLifecycle()
    val muscles by viewModel.muscles.collectAsStateWithLifecycle()
    val speedE1rm by viewModel.speedE1rm.collectAsStateWithLifecycle()
    val weakPoint by viewModel.weakPoint.collectAsStateWithLifecycle()
    val max by viewModel.max.collectAsStateWithLifecycle()
    val rom by viewModel.rom.collectAsStateWithLifecycle()
    val barPathQuota by viewModel.barPathQuota.collectAsStateWithLifecycle()
    val styles by viewModel.styles.collectAsStateWithLifecycle()
    val styleFilter by viewModel.styleFilter.collectAsStateWithLifecycle()
    // Nothing moves: the big picture isn't even read.
    val motionScene = if (panelsMove()) motionViewModel.scene.collectAsStateWithLifecycle().value else null
    val motionSeconds = rememberSaveable { mutableFloatStateOf(0f) }
    var romSheet by rememberSaveable { mutableStateOf<RomSheet?>(null) }
    var tab by rememberSaveable { mutableStateOf(ExerciseTab.ABOUT) }
    var range by rememberSaveable { mutableStateOf(ChartRange.ALL) }
    val nowMs = remember { System.currentTimeMillis() }
    val styleName = styles.firstOrNull { it.id == styleFilter }?.name

    Scaffold(containerColor = LocalManga.current.paper) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = ZudonSpacing.Screen, end = ZudonSpacing.Screen, bottom = ZudonSpacing.Section),
            verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)
        ) {
            item(key = "top") { PageTop(uiState, nowMs, onBack) }
            item(key = "tabs") { TabBoxes(tab, onSelect = { tab = it }) }
            if (styles.isNotEmpty()) item(key = "style filter") {
                StyleFilterRow(styles.filter { !it.archived || it.id == styleFilter }, styleFilter, viewModel::onStyleFilter)
            }
            if (uiState.sessionHistory.isNotEmpty()) item(key = "best 1RM") { BestOneRmPanel(uiState) }
            if (rom?.result?.source == RomSource.DEFAULT) item(key = "rom hint") { RomHint(onClick = { romSheet = RomSheet.MEASURE }) }

            when (tab) {
                ExerciseTab.ABOUT -> aboutItems(
                    uiState, media, muscles,
                    movingPicture = { MovingPanel(it, motionScene, motionSeconds) },
                    maxCard = { max?.let { ExerciseMaxCard(it, viewModel::onSetFixedMax) } },
                    romCard = {
                        rom?.let {
                            ExerciseRomCard(
                                rom = it, onOpenSheet = { sheet -> romSheet = sheet },
                                onOpenBodyMeasurements = onOpenBodyMeasurements,
                                hasStyles = styles.isNotEmpty() && LiftStyle.withoutStyle(styles) == null, styleName = styleName
                            )
                        }
                    },
                    styleCard = StyledLift.of(uiState.exercise?.id ?: 0)?.let { lift ->
                        { LiftStyleCard(lift, styles, viewModel::onSaveStyle, viewModel::onRemoveStyle, viewModel::onRestoreStyles) }
                    }
                )
                ExerciseTab.CHARTS -> chartItems(uiState, speedE1rm, weakPoint, range, { range = it }, nowMs, onOpenExercise)
                ExerciseTab.RECORDS -> recordItems(uiState)
                ExerciseTab.HISTORY -> historyItems(uiState, styles.associate { it.id to it.name })
            }
        }
    }

    val exercise = uiState.exercise
    val currentRom = rom
    if (exercise != null && currentRom != null) {
        ExerciseRomSheets(
            sheet = romSheet, onSheetChange = { romSheet = it },
            exercise = exercise, rom = currentRom, quota = barPathQuota, styleName = styleName,
            onFilmSet = { onFilmSet(exercise.id, styleFilter ?: LiftStyle.NONE_ID) },
            onSaveTape = viewModel::onSaveTapeRom, onRemoveTape = viewModel::onRemoveTapeRom,
            onOpenCoachUpgrade = onOpenCoachUpgrade
        )
    }
}

@Composable
private fun PageTop(uiState: ExerciseDetailUiState, nowMs: Long, onBack: () -> Unit) {
    Column {
        ScreenHeader(title = uiState.exercise?.name ?: "…", onBack = onBack, horizontalPadding = 0.dp)
        if (uiState.sessionHistory.isEmpty()) return@Column
        val times = uiState.sessionHistory.size
        Text(
            "Last done ${lastUsedLabel(uiState.sessionHistory.maxOf { it.dateMs }, nowMs)}, ${if (times == 1) "once" else "$times times"}",
            style = ZudonType.Small, color = LocalManga.current.muted
        )
    }
}

/** Four boxes, the open one is black; two rows of two with big text. */
@Composable
private fun TabBoxes(selected: ExerciseTab, onSelect: (ExerciseTab) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExerciseTab.entries.chunked(if (isBigText()) 2 else 4).forEach { row ->
            SegmentedChoice(row.map { it to it.label }, selected, onSelect)
        }
    }
}

@Composable
private fun BestOneRmPanel(uiState: ExerciseDetailUiState) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxWidth().cutBox("best 1RM", colors.panel, colors.ink, clip = true)) {
        LiftPicture(uiState.exercise?.let(::artFor), "best 1RM words") {
            Text("Best estimated 1RM", style = ZudonType.Small, color = colors.ink)
            FitText(WeightFormatter.formatOneRm(uiState.bestE1RmKg), ZudonType.Display, colors.ink)
            uiState.bestSingle?.let { Text("Best single: ${WeightFormatter.format(it.weightKg)}", style = ZudonType.Small, color = colors.ink) }
        }
    }
}

@Composable
private fun RomHint(onClick: () -> Unit) {
    val colors = LocalManga.current
    val hint = buildAnnotatedString {
        append("Range of motion is a rough guess. ")
        withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.Bold)) { append("Measure it") }
    }
    Box(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Text(hint, style = ZudonType.Small, color = colors.muted)
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun ExerciseRecordsPreview() = ZudonTheme {
    val sets = listOf(ExerciseSetHistory(1, 0, 1, 250.0, 1, isFailure = false), ExerciseSetHistory(2, 0, 1, 220.0, 5, isFailure = false))
    val uiState = ExerciseDetailUiState(
        exercise = Exercise(1, "Deadlift (Barbell)", ExerciseCategory.HINGE, listOf(MuscleGroup.GLUTEUS_MAXIMUS), emptyList(), "", ""),
        bestWeightKg = 250.0, bestE1RmKg = 256.7, totalSets = 2, totalVolumeKg = 1350.0, maxSessionVolumeKg = 1350.0,
        repMaxRecords = listOf(RepMaxRecord(1, 250.0, 0, 250.0), RepMaxRecord(5, 220.0, 0, 256.7)),
        sessionHistory = listOf(SessionHistoryGroup(0, sets))
    )
    LazyColumn(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTop(uiState, 0, onBack = {}) }
        item { TabBoxes(ExerciseTab.RECORDS, onSelect = {}) }
        item { BestOneRmPanel(uiState) }
        recordItems(uiState)
        historyItems(uiState, emptyMap())
    }
}
