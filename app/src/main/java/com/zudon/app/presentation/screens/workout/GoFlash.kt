package com.zudon.app.presentation.screens.workout

import android.animation.ValueAnimator
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.SpeedLines
import com.zudon.app.presentation.components.burstPath
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.rest.RestState
import com.zudon.app.util.rest.RestTimerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class GoFlashViewModel @Inject constructor(rest: RestTimerController) : ViewModel() {
    val rest: StateFlow<RestState> = rest.state
}

/** One picture of "GO!". [share] = how much of the screen it takes; [isSwapped] = black and white the other way round. */
internal data class GoFrame(val share: Float, val isSwapped: Boolean, val durationMs: Long)

/**
 * The first two start with the two rings of the bell, at 0 and 0.2 s. Never more than these three changes: more flashes in a second can
 * cause a seizure.
 */
internal val GO_FRAMES = listOf(GoFrame(0.45f, false, 200), GoFrame(0.72f, true, 200), GoFrame(1f, false, 600))
/** For somebody who doesn't want movement. */
internal val GO_STILL = listOf(GoFrame(1f, false, 1_000))

/** Too late when the app was opened after the end of the rest: the bell already rang. */
internal fun isGoInTime(endsMs: Long, nowMs: Long): Boolean = nowMs - endsMs in 0..500

/**
 * "GO!" over the whole app when a rest ends while it's open. It takes no focus, so what the user types stays, and the keyboard too. A tap
 * closes it. [isAllowed] = not on the camera and video screens.
 */
@Composable
fun GoFlash(isAllowed: Boolean, viewModel: GoFlashViewModel = hiltViewModel()) {
    val rest by viewModel.rest.collectAsStateWithLifecycle()
    val endedMs = rest.ended?.endsMs?.takeIf { rest.isOver }
    val isMoving = LocalAppearance.current.movingPanels
    /** The rest it was shown for: never twice, also when the phone is turned. */
    var shownForMs by rememberSaveable { mutableLongStateOf(0L) }
    var frame by remember { mutableStateOf<GoFrame?>(null) }
    var isClosed by remember { mutableStateOf(false) }
    LaunchedEffect(endedMs) {
        frame = null
        if (endedMs == null || endedMs == shownForMs || !isAllowed || !isGoInTime(endedMs, System.currentTimeMillis())) return@LaunchedEffect
        shownForMs = endedMs
        isClosed = false
        for (next in if (isMoving && ValueAnimator.areAnimatorsEnabled()) GO_FRAMES else GO_STILL) {
            frame = next
            delay(next.durationMs)
        }
        frame = null
    }
    frame?.takeIf { isAllowed && !isClosed }?.let { GoPicture(it, onTap = { isClosed = true }) }
}

@Composable
private fun GoPicture(frame: GoFrame, onTap: () -> Unit) {
    val colors = LocalManga.current
    val page = if (frame.isSwapped) colors.ink else colors.panel
    val ink = if (frame.isSwapped) colors.panel else colors.ink
    BoxWithConstraints(
        // The bell and the notification say it to a screen reader.
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTap() } }.clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        val isFull = frame.share == 1f
        Box(
            Modifier.size(maxWidth * frame.share, maxHeight * frame.share)
                // The whole screen has no edge.
                .then(if (isFull) Modifier.drawWithCache { onDrawBehind { drawRect(page) } } else Modifier.cutBox("go", page, ink, 6.dp, clip = true, ink = BoxInk.CLEAN))
        ) {
            SpeedLines(Modifier.fillMaxSize(), ink)
            // Above the keyboard.
            BoxWithConstraints(Modifier.fillMaxSize().then(if (isFull) Modifier.imePadding() else Modifier), contentAlignment = Alignment.Center) {
                val width = min(maxWidth, maxHeight / STAR_HEIGHT)
                Box(Modifier.size(width, width * STAR_HEIGHT).star(page, ink), contentAlignment = Alignment.Center) { GoWord(width.value * WORD_WIDTH, ink) }
            }
        }
    }
}

/** Keeps the word off the lines. */
private fun Modifier.star(fill: Color, line: Color) = drawWithCache {
    val width = 5.dp.toPx()
    val star = burstPath(size, inset = width)
    onDrawBehind {
        drawPath(star, fill)
        drawPath(star, line, style = Stroke(width, join = StrokeJoin.Miter))
    }
}

/** [widthDp] wide, whatever the phone's text size: it's a picture. */
@Composable
private fun GoWord(widthDp: Float, color: Color) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val style = ZudonType.BigNumber.copy(fontSize = 100.sp, lineHeight = 110.sp)
        val widthAt100 = remember(measurer) { measurer.measure(GO, style).size.width / density.density }
        val size = 100 * widthDp / widthAt100
        Text(
            GO, style = style.copy(fontSize = size.sp, lineHeight = (size * 1.1f).sp), color = color, maxLines = 1, softWrap = false,
            modifier = Modifier.graphicsLayer { rotationZ = -6f }
        )
    }
}

private const val GO = "GO!"
/** The star's height and the word's width, as a share of the star's width. */
private const val STAR_HEIGHT = 0.7f
private const val WORD_WIDTH = 0.5f

@PreviewLightDark
@Composable
private fun GoFirstPreview() = ZudonTheme { GoPicture(GO_FRAMES[0]) {} }

@PreviewLightDark
@Composable
private fun GoSecondPreview() = ZudonTheme { GoPicture(GO_FRAMES[1]) {} }

@PreviewLightDark
@Composable
private fun GoLastPreview() = ZudonTheme { GoPicture(GO_FRAMES[2]) {} }
