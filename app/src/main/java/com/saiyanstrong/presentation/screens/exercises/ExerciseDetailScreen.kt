package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.components.StartAndFinish
import com.saiyanstrong.presentation.components.cutBox
import androidx.compose.foundation.layout.width
import com.saiyanstrong.presentation.components.lastUsedLabel
import com.saiyanstrong.presentation.theme.ScouterGreen
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.StyleFilterRow
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.StyledLift
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.saiyanstrong.domain.model.RomSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.ExerciseMedia
import com.saiyanstrong.domain.model.ExerciseSetHistory
import com.saiyanstrong.domain.util.SetPower
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.PowerFormatter
import com.saiyanstrong.util.WeightFormatter
import java.text.DateFormat
import java.util.Date

private val TAB_TITLES = listOf("ABOUT", "CHARTS", "RECORDS", "HISTORY")

@Composable
fun ExerciseDetailScreen(
    onBack: () -> Unit,
    onFilmSet: (exerciseId: Int, styleId: Long) -> Unit,
    onOpenBodyMeasurements: () -> Unit,
    onOpenCoachUpgrade: () -> Unit,
    onOpenExercise: (Int) -> Unit,
    viewModel: ExerciseDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val media by viewModel.media.collectAsStateWithLifecycle()
    val speedE1rm by viewModel.speedE1rm.collectAsStateWithLifecycle()
    val weakPoint by viewModel.weakPoint.collectAsStateWithLifecycle()
    val max by viewModel.max.collectAsStateWithLifecycle()
    val rom by viewModel.rom.collectAsStateWithLifecycle()
    val barPathQuota by viewModel.barPathQuota.collectAsStateWithLifecycle()
    val styles by viewModel.styles.collectAsStateWithLifecycle()
    val styleFilter by viewModel.styleFilter.collectAsStateWithLifecycle()
    var romSheet by rememberSaveable { mutableStateOf<RomSheet?>(null) }
    val styleName = styles.firstOrNull { it.id == styleFilter }?.name
    var selectedTab by remember { mutableIntStateOf(0) }  // default ABOUT

    val accent = LocalSaiyanAccent.current
    Scaffold(containerColor = Void) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScreenHeader(title = uiState.exercise?.name ?: "…", onBack = onBack)
            if (styles.isNotEmpty()) {
                StyleFilterRow(
                    styles.filter { !it.archived || it.id == styleFilter }, styleFilter, viewModel::onStyleFilter,
                    Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)
                )
            }
            if (uiState.sessionHistory.isNotEmpty()) ExerciseSummaryHeader(uiState)

            if (rom?.result?.source == RomSource.DEFAULT) {
                val hint = buildAnnotatedString {
                    append("Range of motion is a rough guess. ")
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append("Measure it") }
                }
                Text(
                    hint, style = SaiyanType.Small, color = TextMuted,
                    modifier = Modifier.fillMaxWidth().clickable { romSheet = RomSheet.MEASURE }.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            // ── Tabs ──────────────────────────────────────────────────
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Void,
                contentColor = TextHigh,
                divider = { HorizontalDivider(color = Hairline) },
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = accent
                    )
                }
            ) {
                TAB_TITLES.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                title.lowercase().replaceFirstChar { it.uppercase() },
                                style = SaiyanType.Body.copy(fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal),
                                color = if (selectedTab == index) accent else TextMuted
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> AboutTab(uiState, media, maxCard = { max?.let { ExerciseMaxCard(it, viewModel::onSetFixedMax) } }, styleCard = {
                    StyledLift.of(uiState.exercise?.id ?: 0)?.let { lift ->
                        LiftStyleCard(lift, styles, viewModel::onSaveStyle, viewModel::onRemoveStyle, viewModel::onRestoreStyles)
                    }
                }) {
                    rom?.let {
                        ExerciseRomCard(
                            rom = it, onOpenSheet = { sheet -> romSheet = sheet },
                            onOpenBodyMeasurements = onOpenBodyMeasurements,
                            hasStyles = styles.isNotEmpty(), styleName = styleName
                        )
                    }
                }
                1 -> ChartsTab(uiState, speedE1rm, weakPoint, onOpenExercise)
                2 -> RecordsTab(uiState)
                else -> HistoryTab(uiState, styles.associate { it.id to it.name })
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

// ── ABOUT ─────────────────────────────────────────────────────────────────────

@Composable
private fun AboutTab(uiState: ExerciseDetailUiState, media: ExerciseMedia?, maxCard: @Composable () -> Unit, styleCard: @Composable () -> Unit, romCard: @Composable () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        uiState.exercise?.let { item { StartAndFinish(artFor(it)) } }
        item { maxCard() }
        item { romCard() }
        if (StyledLift.of(uiState.exercise?.id ?: 0) != null) item { styleCard() }
        uiState.exercise?.let { exercise ->
            item {
                DetailSection("CATEGORY") {
                    Text(exercise.category.name, color = TextHigh, fontSize = 14.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
            item {
                DetailSection("PRIMARY MUSCLES") {
                    Text(
                        exercise.primaryMuscles.joinToString(", ") { it.name.pretty() },
                        color = NeonGreen, fontSize = 13.sp
                    )
                }
            }
            if (exercise.secondaryMuscles.isNotEmpty()) {
                item {
                    DetailSection("SECONDARY MUSCLES") {
                        Text(
                            exercise.secondaryMuscles.joinToString(", ") { it.name.pretty() },
                            color = TextMuted, fontSize = 13.sp
                        )
                    }
                }
            }
            if (!media?.instructions.isNullOrEmpty()) {
                item {
                    DetailSection("INSTRUCTIONS") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            media?.instructions?.forEachIndexed { index, step ->
                                Row {
                                    Text(
                                        "${index + 1}.",
                                        style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = LocalManga.current.ink,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Text(step, style = SaiyanType.Body, color = LocalManga.current.ink)
                                }
                            }
                        }
                    }
                }
            }
            item {
                DetailSection("LIFETIME") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailStatChip("TOTAL SETS", "${uiState.totalSets}", Modifier.weight(1f))
                        DetailStatChip("TOTAL VOLUME", WeightFormatter.formatVolume(uiState.totalVolumeKg), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// ── CHARTS ────────────────────────────────────────────────────────────────────

// ── RECORDS ───────────────────────────────────────────────────────────────────

@Composable
private fun RecordsTab(uiState: ExerciseDetailUiState) {
    if (uiState.repMaxRecords.isEmpty() && uiState.bestPower == null) {
        EmptyTabMessage("No records yet. Log a set to set your first PR.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Personal records", color = TextMuted, fontSize = 13.sp)
        }
        item { RecordRow("Estimated 1RM", WeightFormatter.formatOneRm(uiState.bestE1RmKg)) }
        item { RecordRow("Max weight", WeightFormatter.format(uiState.bestWeightKg)) }
        item { RecordRow("Max session volume", WeightFormatter.formatVolume(uiState.maxSessionVolumeKg)) }
        uiState.bestPower?.let { (set, power) -> item { BestPowerRow(set, power) } }

        item {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) {
                Text("Reps", color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(0.2f))
                Text("Best performance", color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(0.5f),
                    textAlign = TextAlign.Center)
                Text("Est. 1RM", color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(0.3f),
                    textAlign = TextAlign.End)
            }
        }
        items(uiState.repMaxRecords, key = { it.reps }) { record ->
            Row(
                Modifier.fillMaxWidth()
                    .cutBox("max ${record.reps}", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${record.reps}", color = PowerAmber, fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(0.2f))
                Column(Modifier.weight(0.5f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${WeightFormatter.format(record.weightKg)} (×${record.reps})",
                        color = TextHigh, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(formatShortDate(record.dateMs), color = TextMuted,
                        fontSize = 13.sp)
                }
                Text(WeightFormatter.formatOneRm(record.estimatedOneRmKg),
                    color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.3f))
            }
        }
    }
}

/** The most average power in one set, from its video. */
@Composable
private fun BestPowerRow(set: ExerciseSetHistory, power: SetPower) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().cutBox("Best horsepower", colors.panel, colors.ink, 2.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Best horsepower", style = SaiyanType.Small, color = colors.muted)
            Text("${WeightFormatter.format(set.weightKg)} × ${set.reps}, ${formatShortDate(set.dateMs)}", style = SaiyanType.Small, color = colors.ink)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(PowerFormatter.format(power.watts, power.estimated), style = SaiyanType.Body, color = colors.ink)
            Text(PowerFormatter.formatWatts(power.watts), style = SaiyanType.Small, color = colors.muted)
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth()
            .cutBox(label, LocalManga.current.panel, LocalManga.current.ink, 2.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMuted, fontSize = 13.sp)
        Text(value, color = NeonGreen, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

// ── HISTORY ───────────────────────────────────────────────────────────────────

@Composable
private fun HistoryTab(uiState: ExerciseDetailUiState, styleNames: Map<Long, String>) {
    if (uiState.sessionHistory.isEmpty()) {
        EmptyTabMessage("Not performed yet. Previous performances of this lift will show here.")
        return
    }
    val accent = LocalSaiyanAccent.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(uiState.sessionHistory, key = { it.dateMs }) { group ->
            val best = group.sets.maxByOrNull { epley(it.weightKg, it.reps) }
            Column(
                Modifier.fillMaxWidth()
                    .cutBox("history ${group.dateMs}", LocalManga.current.panel, LocalManga.current.ink)
                    .padding(14.dp)
            ) {
                Text(formatFullDate(group.dateMs), style = SaiyanType.Heading, color = TextHigh)
                Text(
                    "${group.sets.size} sets · ${WeightFormatter.formatVolume(group.sets.sumOf { it.weightKg * it.reps })}",
                    style = SaiyanType.Small, color = TextMuted
                )
                group.sets.forEachIndexed { index, set ->
                    val isBest = set === best
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", style = SaiyanType.Body, color = TextMuted, modifier = Modifier.width(28.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${WeightFormatter.format(set.weightKg)} × ${set.reps}" + if (set.isFailure) "  F" else "",
                                style = SaiyanType.Body.copy(fontWeight = if (isBest) FontWeight.Bold else FontWeight.Normal),
                                color = when { set.isFailure -> Danger; isBest -> TextHigh; else -> TextMuted }
                            )
                            uiState.powerBySetId[set.setLogId]?.let {
                                Text(PowerFormatter.format(it.watts, it.estimated), style = SaiyanType.Small, color = LocalManga.current.ink)
                            }
                        }
                        styleNames[set.styleId]?.let {
                            Text(it, style = SaiyanType.Small, color = TextMuted, maxLines = 1, modifier = Modifier.padding(end = 8.dp))
                        }
                        if (isBest) Text("Best", style = SaiyanType.Small.copy(fontWeight = FontWeight.Bold), color = accent)
                    }
                }
            }
        }
    }
}

/** Best estimated 1RM, when the lift was last done and how often — above the tabs. */
@Composable
private fun ExerciseSummaryHeader(uiState: ExerciseDetailUiState) {
    val nowMs = remember { System.currentTimeMillis() }
    val last = uiState.sessionHistory.maxOf { it.dateMs }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Text("Best est. 1RM", style = SaiyanType.Small, color = TextMuted)
            Text(WeightFormatter.formatOneRm(uiState.bestE1RmKg), style = SaiyanType.Number.copy(fontSize = 30.sp), color = ScouterGreen)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("Last done ${lastUsedLabel(last, nowMs)}", style = SaiyanType.Body, color = TextHigh)
            val n = uiState.sessionHistory.size
            Text(if (n == 1) "1 session" else "$n sessions", style = SaiyanType.Small, color = TextMuted)
        }
    }
}

private fun epley(weightKg: Double, reps: Int): Double = if (reps <= 1) weightKg else weightKg * (1.0 + reps / 30.0)

// ── Shared pieces ─────────────────────────────────────────────────────────────

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun DetailStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .cutBox(label, LocalManga.current.panel, LocalManga.current.ink, 2.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = TextMuted, fontSize = 13.sp)
        Text(value, color = NeonGreen, fontSize = 17.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
internal fun EmptyTabMessage(message: String) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            message,
            color = TextMuted, fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun String.pretty(): String =
    replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }

private fun formatShortDate(dateMs: Long): String =
    DateFormat.getDateInstance(DateFormat.SHORT).format(Date(dateMs))

private fun formatFullDate(dateMs: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(dateMs))
