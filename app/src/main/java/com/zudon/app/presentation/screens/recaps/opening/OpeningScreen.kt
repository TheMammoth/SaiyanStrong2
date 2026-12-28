package com.zudon.app.presentation.screens.recaps.opening

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.core.content.res.ResourcesCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.R
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.LocalExerciseArt
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Longer than this to make the pictures: no opening, the page is there at once. */
private const val PREPARE_MS = 1_000L
/** The drawings are read when the app starts, so this only matters right after a tap on the notification. */
private const val DRAWINGS_MS = 3_000L
/** How long the picture without movement stays. */
private const val STILL_MS = 2_000L

/** The opening of a week or month with example numbers, from Settings. */
@Composable
fun OpeningExampleScreen(onBack: () -> Unit, viewModel: OpeningViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state == OpeningUiState.Over) onBack() }
    OpeningScreen(state, viewModel)
}

/** The opening over the whole screen; empty paper while it isn't known if there is one. */
@Composable
fun OpeningScreen(state: OpeningUiState, viewModel: OpeningViewModel) {
    Box(Modifier.fillMaxSize().background(LocalManga.current.paper)) {
        val plan = (state as? OpeningUiState.Playing)?.plan ?: return@Box
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.onOver() }
        // Left while the page was still sliding in: there's no "pause" then.
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onOver() }
        BackHandler { viewModel.onOver() }
        Opening(plan, viewModel::awaitSound, viewModel::onStarted, viewModel::onOver)
    }
}

/** When the opening started. The sound sets it right as soon as it's heard. */
private class OpeningClock(@Volatile var startNs: Long)

@Composable
private fun Opening(plan: OpeningPlan, awaitSound: suspend () -> Unit, onStarted: (Boolean, (Float) -> Unit) -> Unit, onOver: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalManga.current
    val book = LocalExerciseArt.current
    val isMoving = LocalAppearance.current.movingPanels && ValueAnimator.areAnimatorsEnabled()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var painter by remember(plan) { mutableStateOf<OpeningPainter?>(null) }
    var seconds by remember(plan) { mutableFloatStateOf(0f) }

    LaunchedEffect(plan, size, book) {
        if (size == IntSize.Zero || painter != null) return@LaunchedEffect
        if (book == null) {
            delay(DRAWINGS_MS)
            return@LaunchedEffect onOver()
        }
        val typeface = ResourcesCompat.getFont(context, R.font.dela_gothic_one) ?: return@LaunchedEffect onOver()
        painter = withTimeoutOrNull(PREPARE_MS) {
            OpeningPainter.prepare(plan, OpeningLayout(size.width, size.height), colors, typeface, book).also { awaitSound() }
        }
        if (painter == null) onOver()
    }

    LaunchedEffect(painter) {
        if (painter == null) return@LaunchedEffect
        val clock = OpeningClock(withFrameNanos { it })
        onStarted(isMoving) { heardSec -> clock.startNs = System.nanoTime() - (heardSec * 1e9).toLong() }
        if (isMoving) {
            // Never back: when the speaker is late, the first page just stays a little longer.
            while (seconds < plan.times.end) withFrameNanos { seconds = maxOf(seconds, ((it - clock.startNs) / 1e9).toFloat()) }
        } else delay(STILL_MS)
        onOver()
    }

    val words = when (plan.kind) {
        RecapKind.WEEK -> "Opening of your week. Skip."
        RecapKind.MONTH -> "Opening of your month. Skip."
    }
    Box(
        Modifier.fillMaxSize().pointerInput(plan) { detectTapGestures { onOver() } }.clearAndSetSemantics {
            contentDescription = words
            onClick { onOver(); true }
        }
    ) {
        Canvas(Modifier.wholeWindow().onSizeChanged { size = it }) {
            val ready = painter ?: return@Canvas
            drawIntoCanvas { if (isMoving) ready.draw(it.nativeCanvas, seconds) else ready.drawStill(it.nativeCanvas) }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { CleanBoxes { SmallButton("Skip", onOver) } }
    }
}

/** As big as the window, also behind the bars of the system. */
@Composable
private fun Modifier.wholeWindow(): Modifier {
    val view = LocalView.current
    return layout { measurable, constraints ->
        val width = view.width.takeIf { it > 0 } ?: constraints.maxWidth
        val height = view.height.takeIf { it > 0 } ?: constraints.maxHeight
        val picture = measurable.measure(Constraints.fixed(width, height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val place = coordinates?.positionInRoot()?.round()
            picture.place(-(place?.x ?: 0), -(place?.y ?: 0))
        }
    }
}
