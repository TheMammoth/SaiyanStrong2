package com.zudon.app.presentation.screens.stage

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.LAND_S
import com.zudon.app.domain.util.LevelHit
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.hitOf
import com.zudon.app.domain.util.powerText
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.LevelHero
import com.zudon.app.presentation.components.LevelView
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.panelsMove
import com.zudon.app.presentation.components.speaks
import com.zudon.app.presentation.theme.LevelColors
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** How the two panels share the page. */
private const val OLD_SHARE = 3f
private const val NEW_SHARE = 4f
private val NameRoom = 14.dp
/** Can't be seen, but a screen reader still reads it. At 0 it wouldn't. */
private const val HIDDEN = 0.002f

/**
 * One page after the workout that reached a new level: the body until now, and the new one lands on it. See [LevelHit].
 * [onAllLevels] null = a replay, opened from the page with all levels: the only button goes back there.
 */
@Composable
fun NewStageScreen(step: StageStep, onContinue: () -> Unit, onAllLevels: (() -> Unit)?, viewModel: NewStageViewModel = hiltViewModel()) {
    val isMoving = panelsMove()
    val endS = hitOf(step.to).endS
    val seconds = remember { mutableFloatStateOf(if (isMoving && !viewModel.isHitDone) 0f else endS) }
    LaunchedEffect(Unit) {
        viewModel.onOpen(step.to)
        if (seconds.floatValue < endS) {
            // The first frames take longer: the two pictures are made there.
            repeat(2) { withFrameNanos {} }
            val start = withFrameNanos { it }
            while (seconds.floatValue < endS) {
                seconds.floatValue = minOf(endS, (withFrameNanos { it } - start) / 1_000_000_000f)
                if (seconds.floatValue >= LAND_S) viewModel.onLanded()
            }
        }
        viewModel.onLanded()
    }
    val activity = LocalContext.current as? Activity
    // Another page, another app or the phone locked, but not turning it.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (activity?.isChangingConfigurations != true) viewModel.onLeave() }
    NewStagePage(step, { seconds.floatValue }, onContinue, onAllLevels)
}

/** [seconds] since the page opened; read only while drawing. */
@Composable
private fun NewStagePage(step: StageStep, seconds: () -> Float, onContinue: () -> Unit, onAllLevels: (() -> Unit)?) {
    val hit = hitOf(step.to)
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalManga.current.paper).padding(ZudonSpacing.Screen)) {
        val isWide = maxWidth > maxHeight
        val shaking = Modifier.fillMaxSize().graphicsLayer {
            translationX = hit.shakeXDp(seconds()).dp.toPx()
            translationY = hit.shakeYDp(seconds()).dp.toPx()
        }
        // The buttons come after the panels, so nothing that flies covers them.
        Column(shaking, verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)) {
            Panels(step, isWide, isReplay = onAllLevels == null, seconds, Modifier.weight(1f).fillMaxWidth())
            if (onAllLevels == null) MangaButton("Back", onContinue, Modifier.fillMaxWidth())
            else if (isWide) Row(horizontalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton("All levels", onAllLevels, Modifier.weight(3f))
                MangaButton("Continue", onContinue, Modifier.weight(4f))
            } else {
                SecondaryButton("All levels", onAllLevels, Modifier.fillMaxWidth())
                MangaButton("Continue", onContinue, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Panels(step: StageStep, isWide: Boolean, isReplay: Boolean, seconds: () -> Float, modifier: Modifier) {
    var nameBox by remember { mutableStateOf(IntSize.Zero) }
    Box(modifier) {
        if (isWide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)) {
            BeforePanel(step, isWide, seconds, Modifier.weight(OLD_SHARE).fillMaxHeight())
            NewPanel(step.to, isReplay, seconds, { nameBox = it }, Modifier.weight(NEW_SHARE).fillMaxHeight())
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)) {
            BeforePanel(step, isWide, seconds, Modifier.weight(OLD_SHARE).fillMaxWidth())
            NewPanel(step.to, isReplay, seconds, { nameBox = it }, Modifier.weight(NEW_SHARE).fillMaxWidth())
        }
        HitOverlay(
            step.to, isWide,
            newPanelStart = { size ->
                val gap = ZudonSpacing.Gap.toPx()
                ((if (isWide) size.width else size.height) - gap) * OLD_SHARE / (OLD_SHARE + NEW_SHARE) + gap
            },
            nameBox = { nameBox }, seconds, Modifier.matchParentSize()
        )
    }
}

@Composable
private fun BeforePanel(step: StageStep, isWide: Boolean, seconds: () -> Float, modifier: Modifier) {
    val colors = LocalManga.current
    val hit = hitOf(step.to)
    Box(modifier.graphicsLayer { rotationZ = hit.tilt(seconds()) }.cutBox("before", colors.panel, colors.ink, clip = true)) {
        LevelHero(step.from.ranks.last(), Modifier.fillMaxSize(), isFramed = true)
        HitCracks(step.to, isWide, seconds, Modifier.matchParentSize())
        Text(
            "Before", style = ZudonType.Body, color = colors.ink,
            modifier = Modifier.padding(12.dp).cutBox("before label", colors.panel, colors.ink).padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/** [onNameBox] gets the size of the box with the name, with its distance from the corner. */
@Composable
private fun NewPanel(stage: ZudonStage, isReplay: Boolean, seconds: () -> Float, onNameBox: (IntSize) -> Unit, modifier: Modifier) {
    val colors = LocalManga.current
    val hit = hitOf(stage)
    val coming = modifier.graphicsLayer {
        val scale = hit.panelScale(seconds())
        scaleX = scale
        scaleY = scale
        alpha = hit.panelAlpha(seconds()).coerceAtLeast(HIDDEN)
    }
    // The frame gets heavier with the level too.
    val line = (3 + 0.3f * stage.ordinal).dp
    Box(coming.cutBox("new stage", colors.panel, colors.ink, line, clip = true, ink = BoxInk.SPILLED, inkRoom = InkRoom.Spilled)) {
        LevelHero(stage.ranks.first(), Modifier.fillMaxSize(), LevelView.CLOSE, isFramed = true)
        Spacer(Modifier.matchParentSize().drawBehind { if (hit.isWhite(seconds())) drawRect(LevelColors.White, alpha = 0.6f) })
        Column(
            Modifier.align(Alignment.BottomStart).onSizeChanged(onNameBox).padding(start = NameRoom, bottom = NameRoom)
                .graphicsLayer { alpha = hit.nameAlpha(seconds()).coerceAtLeast(HIDDEN) }
                .cutBox("new stage name", colors.panel, colors.ink).padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(if (isReplay) "Level" else "New level", style = ZudonType.Body, color = colors.ink)
            FitText(stage.label.uppercase(), ZudonType.Display, colors.ink, maxLines = 2)
            val limit = "From ${powerText(stage.threshold)} power"
            Text(limit, style = ZudonType.Small, color = colors.ink, modifier = Modifier.speaks(limit))
        }
    }
}

@Composable
private fun StagePreview(from: ZudonStage, to: ZudonStage, seconds: Float = hitOf(to).endS, isReplay: Boolean = false) =
    ZudonTheme { NewStagePage(StageStep(from, to), { seconds }, {}, if (isReplay) null else ({})) }

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun EnhancedHumanPreview() = StagePreview(ZudonStage.PEAK_HUMAN, ZudonStage.ENHANCED_HUMAN)

@PreviewLightDark
@Composable
private fun CosmicPreview() = StagePreview(ZudonStage.PLANETARY, ZudonStage.COSMIC)

@Preview(name = "Just after the hit")
@Composable
private fun JustLandedPreview() = StagePreview(ZudonStage.PLANETARY, ZudonStage.COSMIC, seconds = LAND_S + 0.2f)

@Preview(name = "Replay")
@Composable
private fun ReplayPreview() = StagePreview(ZudonStage.TITAN, ZudonStage.MYTHIC, isReplay = true)

@Preview(name = "On its side", widthDp = 720, heightDp = 340)
@Composable
private fun SidewaysPreview() = StagePreview(ZudonStage.SUPERHUMAN, ZudonStage.TITAN)
