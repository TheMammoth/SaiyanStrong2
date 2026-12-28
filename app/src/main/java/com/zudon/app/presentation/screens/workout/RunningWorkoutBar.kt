package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.zudon.app.domain.model.DraftExercise
import com.zudon.app.domain.model.RunningRest
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutDraft
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.rest.RestState
import kotlinx.coroutines.delay

/** How far the raised Workout button of the tabs reaches into this bar, with a little air. */
private val RaisedHeight = 24.dp
/** Half of that button, with air. */
private val RaisedHalfWidth = 56.dp
/** From here on the text has room enough on the left of the button. */
private val WideBar = 560.dp
private const val LONGEST_NAME = 40

/** Directly above the tabs while a workout isn't finished: its time, or the rest. A tap anywhere opens the workout. */
@Composable
fun RunningWorkoutBar(draft: WorkoutDraft, onOpen: () -> Unit, viewModel: RunningWorkoutViewModel = hiltViewModel()) {
    val rest by viewModel.rest.collectAsStateWithLifecycle()
    val restSeconds = viewModel.restSeconds.collectAsStateWithLifecycle()
    RunningWorkoutBarContent(draft, rest, { restSeconds.value }, onOpen)
}

/** [restSeconds] is read by the time and the light part alone. */
@Composable
private fun RunningWorkoutBarContent(draft: WorkoutDraft, rest: RestState, restSeconds: () -> Int?, onOpen: () -> Unit) = AlwaysNight {
    val colors = LocalManga.current
    val name = remember(draft) { barTitle(draft.start.name, draft.setsText()) }
    Column(
        Modifier.fillMaxWidth().background(colors.paper)
            .semantics { contentDescription = "Open the workout"; stateDescription = name }.clickable(role = Role.Button, onClick = onOpen)
    ) {
        BarLine()
        // One button for a screen reader, that doesn't talk every second.
        BoxWithConstraints(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).clearAndSetSemantics {}) {
            val isWide = maxWidth >= WideBar
            val textWidth = if (isWide) Modifier.width(maxWidth / 2 - RaisedHalfWidth - BarSidePadding) else Modifier.fillMaxWidth()
            val size = Modifier.fillMaxWidth().heightIn(min = 72.dp)
            val padding = Modifier.padding(horizontal = BarSidePadding).padding(top = 8.dp, bottom = if (isWide) 8.dp else RaisedHeight)
            val running = rest.rest
            if (running != null) RestLight(running, restSeconds, size, padding) { lightWidth ->
                BarRow(textWidth) {
                    Column {
                        RestText("Rest", ZudonType.Small, lightWidth)
                        RestTime(restSeconds, lightWidth)
                    }
                }
            } else Box(size.then(padding), contentAlignment = Alignment.CenterStart) {
                BarRow(textWidth) {
                    if (rest.isOver) GoBurst() else Column(Modifier.fillMaxWidth()) {
                        Text(name, style = ZudonType.Small, color = colors.ink)
                        WorkoutTime(draft)
                    }
                }
            }
        }
    }
}

@Composable
private fun BarRow(textWidth: Modifier, text: @Composable () -> Unit) {
    val colors = LocalManga.current
    // As high as the two lines, so the page doesn't jump when "GO!" stands there.
    val textHeight = with(LocalDensity.current) { (ZudonType.Small.lineHeight.toPx() + BarTimeStyle.lineHeight.toPx()).toDp() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(end = 12.dp)) {
            Box(textWidth.heightIn(min = textHeight), contentAlignment = Alignment.Center) { text() }
        }
        Box(Modifier.size(48.dp).cutBox("open workout", colors.panel, colors.ink, 3.dp, ink = BoxInk.CLEAN), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = colors.ink, modifier = Modifier.size(28.dp))
        }
    }
}

/** Only this text is drawn again each second, and only while the app is open. */
@Composable
private fun WorkoutTime(draft: WorkoutDraft) {
    var elapsedMs by remember(draft) { mutableLongStateOf(draft.elapsedMs(System.currentTimeMillis())) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(draft, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                elapsedMs = draft.elapsedMs(System.currentTimeMillis())
                delay(1_000 - elapsedMs % 1_000)
            }
        }
    }
    FitText(formatElapsed((elapsedMs / 1_000).toInt()), BarTimeStyle, LocalManga.current.ink, Modifier.fillMaxWidth())
}

/** "Afternoon workout, 1 set". A very long name gets shorter, so the sets can always be read. */
internal fun barTitle(name: String, sets: String): String {
    val short = if (name.length > LONGEST_NAME) name.take(LONGEST_NAME).trimEnd() + "…" else name
    return "$short, ${sets.replaceFirstChar { it.lowercase() }}"
}

@Composable
private fun BarPreviewOf(rest: RestState = RestState(), seconds: Int? = null, setCount: Int = 1) = ZudonTheme {
    val sets = List(setCount) { SetLog(setNumber = it + 1, weightKg = 100.0, reps = 5) }
    val draft = remember { WorkoutDraft(System.currentTimeMillis() - 1_471_000, exercises = listOf(DraftExercise(1, sets))) }
    RunningWorkoutBarContent(draft, rest, { seconds }, onOpen = {})
}

private val previewRest = RestState(RunningRest(1, 0, null, totalSec = 240))

@Preview(name = "Workout time")
@Preview(name = "On its side", widthDp = 780)
@Composable
private fun BarTimePreview() = BarPreviewOf()

@Preview(name = "Rest")
@Preview(name = "Rest, on its side", widthDp = 780)
@Composable
private fun BarRestPreview() = BarPreviewOf(previewRest, seconds = 139)

@Preview(name = "Go")
@Composable
private fun BarGoPreview() = BarPreviewOf(RestState(isOver = true))

@Preview(name = "Big text", fontScale = 1.5f, widthDp = 320)
@Composable
private fun BarBigTextPreview() = BarPreviewOf(setCount = 12)

@Preview(name = "Big text, rest", fontScale = 1.5f, widthDp = 320)
@Composable
private fun BarBigTextRestPreview() = BarPreviewOf(previewRest, seconds = 20)
