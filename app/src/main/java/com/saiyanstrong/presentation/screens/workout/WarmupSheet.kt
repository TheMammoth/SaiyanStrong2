package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.WarmupGoal
import com.saiyanstrong.domain.model.WarmupJumps
import com.saiyanstrong.domain.model.WarmupPlan
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupSettings
import com.saiyanstrong.domain.model.WarmupStart
import com.saiyanstrong.domain.util.WarmupPlanner
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaSheet
import com.saiyanstrong.presentation.components.MangaSlider
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.SwitchRow
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter

private val SetCounts = (1..WarmupPlanner.MAX_SETS).toList()
private val StartReps = (1..WarmupPlanner.MAX_START_REPS).toList()
/** Lower than this, the bars and the button would leave no room for the sliders. */
private const val LOW_SCREEN_DP = 640

/** Works out the warm-up sets for [goal] and shows them while the user changes them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WarmupSheet(
    exerciseName: String,
    /** null = the work row has no kg yet. */
    goal: WarmupGoal?,
    saved: WarmupSettings,
    /** The warm-up rows that the new ones replace. */
    openCount: Int,
    /** The settings are null when they shouldn't be saved. */
    onAdd: (sets: List<WarmupSet>, restSec: Int, settings: WarmupSettings?) -> Unit,
    onDismiss: () -> Unit
) = MangaSheet("warm-up sheet", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    if (goal != null) WarmupContent(exerciseName, goal, saved, openCount) { sets, restSec, settings ->
        onAdd(sets, restSec, settings)
        onDismiss()
    } else Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FitText("Warm-up", SaiyanType.Title, LocalManga.current.ink)
        Text("Type the kg of your work set in its row first.", style = SaiyanType.Body, color = LocalManga.current.ink)
        SmallButton("OK", onDismiss, Modifier.fillMaxWidth())
    }
}

@Composable
private fun WarmupContent(
    exerciseName: String, goal: WarmupGoal, saved: WarmupSettings, openCount: Int,
    onAdd: (sets: List<WarmupSet>, restSec: Int, settings: WarmupSettings?) -> Unit
) {
    var settings by remember { mutableStateOf(saved) }
    var isRemembered by remember { mutableStateOf(true) }
    var selectedPlace by remember { mutableStateOf<Int?>(null) }
    val plan = remember(goal, settings) { WarmupPlanner.plan(goal, settings) }
    val selected = plan.sets.firstOrNull { it.place == selectedPlace }

    val bars = @Composable {
        Title(exerciseName, goal, isAutomatic = settings == WarmupSettings()) { settings = WarmupSettings() }
        WarmupBars(
            plan.sets, goal, selected, onTap = { selectedPlace = if (it.place == selectedPlace) null else it.place },
            message = when {
                plan.sets.isNotEmpty() -> null
                goal.doneKg != null && goal.weightKg > plan.startKg -> "No heavier warm-up sets left"
                else -> "Too light for warm-up sets"
            }
        )
        ChangeSet(
            selected, onChange = { set, steps, reps -> settings = WarmupPlanner.change(settings, goal, plan, set, steps, reps) },
            onReset = { settings = settings.copy(changed = settings.changed - it.place) }
        )
    }
    val sliders = @Composable { Sliders(goal, plan, settings) { settings = it } }
    val add = @Composable {
        SwitchRow("Remember for $exerciseName", isRemembered, { isRemembered = it })
        MangaButton(
            addLabel(plan.sets.size, openCount),
            { onAdd(plan.sets, plan.restSec, if (isRemembered) WarmupPlanner.toRemember(settings, plan) else null) },
            Modifier.fillMaxWidth(), enabled = plan.sets.isNotEmpty(), seed = "add warm-ups"
        )
    }
    val padding = Modifier.navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)
    if (isBigText() || LocalConfiguration.current.screenHeightDp < LOW_SCREEN_DP) Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).then(padding), verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        bars()
        sliders()
        add()
    } else Column(Modifier.fillMaxWidth().then(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Only the sliders scroll, so the bars can be seen while one is dragged.
        bars()
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { sliders() }
        add()
    }
}

@Composable
private fun Title(exerciseName: String, goal: WarmupGoal, isAutomatic: Boolean, onAutomatic: () -> Unit) = Column {
    val colors = LocalManga.current
    Row(Modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FitText("Warm-up", SaiyanType.Title, colors.ink, Modifier.weight(1f))
        if (!isAutomatic) SmallButton("Automatic", onAutomatic)
    }
    Text(
        "$exerciseName, work set ${WeightFormatter.format(goal.weightKg)} × ${goal.reps}", style = SaiyanType.Small, color = colors.muted
    )
    goal.doneKg?.let {
        Text("${WeightFormatter.format(it)} is done, so only heavier sets are added.", style = SaiyanType.Small, color = colors.muted)
    }
}

/** − and + for the kg and the reps of the tapped set. The hint that is there before is as high, so a tap on a bar moves nothing. */
@Composable
private fun ChangeSet(set: WarmupSet?, onChange: (set: WarmupSet, steps: Int, reps: Int) -> Unit, onReset: (WarmupSet) -> Unit) {
    if (set == null) return Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Text("Tap a bar to change its kg or reps.", style = SaiyanType.Small, color = LocalManga.current.muted)
    }
    val kg = @Composable { modifier: Modifier ->
        Stepper(WeightFormatter.format(set.weightKg), "Less weight", "More weight", { onChange(set, it, 0) }, modifier)
    }
    val reps = @Composable { modifier: Modifier -> Stepper("×${set.reps}", "Fewer reps", "More reps", { onChange(set, 0, it) }, modifier) }
    if (isBigText()) {
        kg(Modifier.fillMaxWidth())
        reps(Modifier.fillMaxWidth())
    } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        kg(Modifier.weight(1.3f))
        reps(Modifier.weight(1f))
    }
    if (set.isChanged) SmallButton("Reset this set", { onReset(set) }, Modifier.fillMaxWidth())
}

@Composable
private fun Stepper(text: String, less: String, more: String, onStep: (Int) -> Unit, modifier: Modifier) = Row(
    modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
) {
    SmallButton("−", { onStep(-1) }, Modifier.width(48.dp).semantics { contentDescription = less }, seed = less)
    FitText(text, SaiyanType.MovingNumber, LocalManga.current.ink, Modifier.weight(1f), centered = true)
    SmallButton("+", { onStep(1) }, Modifier.width(48.dp).semantics { contentDescription = more }, seed = more)
}

@Composable
private fun Sliders(goal: WarmupGoal, plan: WarmupPlan, settings: WarmupSettings, onChange: (WarmupSettings) -> Unit) {
    // All bars are calculated again, so the sets changed by hand go.
    fun calculate(picked: WarmupSettings) = onChange(picked.copy(changed = emptyMap()))
    MangaSlider("Sets", SetCounts, plan.setCount, { calculate(settings.copy(setCount = it)) })
    MangaSlider(
        "Start", plan.startOptions, plan.startKg, { calculate(settings.copy(startKg = it)) },
        text = { if (goal.isEmptyBar(it)) "Empty bar" else WeightFormatter.format(it) }
    )
    MangaSlider("Jumps", WarmupJumps.entries, plan.jumps, { calculate(settings.copy(jumps = it)) }, text = { it.label })
    MangaSlider("Reps at the start", StartReps, plan.startReps, { calculate(settings.copy(startReps = it)) })
    MangaSlider("Round to", plan.roundOptions, plan.roundKg, { calculate(settings.copy(roundKg = it)) }, text = WeightFormatter::format)
    MangaSlider("Rest after each", WarmupPlanner.REST_OPTIONS, plan.restSec, { onChange(settings.copy(restSec = it)) }, text = ::formatRestLabel)
}

/** "Add 7 sets", "Replace 5 with 7" */
internal fun addLabel(count: Int, openCount: Int): String = when {
    count == 0 -> "Add sets"
    openCount > 0 -> "Replace $openCount with $count"
    count == 1 -> "Add 1 set"
    else -> "Add $count sets"
}

@Composable
private fun WarmupPreviewOf(goal: WarmupGoal, saved: WarmupSettings = WarmupSettings(), openCount: Int = 0) = SaiyanTheme {
    Box(Modifier.background(LocalManga.current.panel).padding(top = 16.dp)) { WarmupContent("Squat (Barbell)", goal, saved, openCount) { _, _, _ -> } }
}

private val previewGoal = WarmupGoal(240.0, 1, WarmupStart.EMPTY_BAR, 2.5)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f, widthDp = 320)
@Composable
private fun WarmupPreview() = WarmupPreviewOf(previewGoal)

@Preview(name = "10 sets, some done")
@Composable
private fun WarmupTenSetsPreview() = WarmupPreviewOf(previewGoal.copy(weightKg = 262.5, doneKg = 20.0), WarmupSettings(setCount = 10, roundKg = 2.5), openCount = 5)

@Preview(name = "Too light")
@Composable
private fun WarmupTooLightPreview() = WarmupPreviewOf(previewGoal.copy(weightKg = 60.0, start = WarmupStart.FLOOR))
