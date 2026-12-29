package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.BuildLengths
import com.zudon.app.domain.util.ManNumbers
import com.zudon.app.domain.util.MotionTick
import com.zudon.app.domain.util.SideMan
import com.zudon.app.domain.util.buildMotion
import com.zudon.app.domain.util.numbers
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.NumberWithUnit
import com.zudon.app.presentation.components.RepClock
import com.zudon.app.presentation.components.SideManPicture
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.TurnedManPicture
import com.zudon.app.presentation.components.TurnedScene
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import kotlin.math.abs
import kotlin.math.roundToInt

/** The lifts the man does. */
private val MAN_LIFTS = listOf(LiftType.SQUAT, LiftType.DEADLIFT)

/** Squat or Deadlift: what he does on the cards and on the page of the own proportions. */
@Composable
internal fun LiftChips(chosen: LiftType, onLiftSelected: (LiftType) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MAN_LIFTS.forEach { lift ->
            ZudonChip(lift.displayName(), lift == chosen, { onLiftSelected(lift) }, Modifier.minimumInteractiveComponentSize())
        }
    }
}

/** One man with the red lines, in a frame. */
@Composable
internal fun OneMan(motion: BodyMotion, clock: RepClock) {
    SideManPicture(motion, clock, manFrame(), hasLevers = true)
}

/** The man from 45 degrees in the same frame. Empty while [scene] is null. */
@Composable
internal fun OneTurnedMan(scene: TurnedScene?, clock: RepClock) = TurnedManPicture(scene, clock, manFrame())

@Composable
private fun manFrame(): Modifier {
    val colors = LocalManga.current
    return Modifier.fillMaxSize().padding(horizontal = ZudonSpacing.Screen, vertical = 4.dp)
        .cutBox("man", colors.panel, colors.ink, 4.dp, clip = true, inkRoom = InkRoom(vertical = 4.dp))
}

/** Two men next to each other, equally big, with their numbers. */
@Composable
internal fun TwoMen(motions: List<BodyMotion>, names: List<String>, clock: RepClock) {
    val colors = LocalManga.current
    val viewCm = viewOf(motions)
    Row(
        Modifier.fillMaxSize().padding(horizontal = ZudonSpacing.Screen, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        motions.forEachIndexed { index, motion ->
            Column(Modifier.weight(1f)) {
                Text(
                    names.getOrElse(index) { "" }, style = ZudonType.Body, color = colors.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                SideManPicture(
                    motion, clock, Modifier.fillMaxWidth().weight(1f).cutBox("man $index", colors.panel, colors.ink, clip = true, inkRoom = InkRoom(10.dp, 0.dp)),
                    hasLevers = true, viewCm = viewCm
                )
                ManCaption(motion, clock, Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
    }
}

/** The same for all of [motions], so nobody looks bigger than he is. */
internal fun viewOf(motions: List<BodyMotion>): Double = motions.maxOfOrNull { SideMan.viewHeightCm(it) } ?: 0.0

/** Only builds what shows it again when one of the numbers changes. */
@Composable
private fun numbersAt(motion: BodyMotion, clock: RepClock): ManNumbers? {
    val numbers by remember(motion, clock) { derivedStateOf { motion.manAt?.invoke(clock.progress)?.numbers() } }
    return numbers
}

/** The three numbers as one text, for a small place. */
@Composable
internal fun ManCaption(motion: BodyMotion, clock: RepClock, modifier: Modifier = Modifier) {
    val numbers = numbersAt(motion, clock) ?: return
    Text(
        buildAnnotatedString {
            append("Back ")
            append(degrees(numbers.backDeg))
            append(", hip ${numbers.hipToBarCm} cm, knee ${numbers.kneeToBarCm} cm")
        },
        style = ZudonType.Small, color = LocalManga.current.ink, modifier = modifier
    )
}

/** The three numbers that follow the man: next to each other, or as lines with big text. */
@Composable
internal fun ManNumbersRow(motion: BodyMotion, clock: RepClock, modifier: Modifier = Modifier) {
    val numbers = numbersAt(motion, clock) ?: return
    val colors = LocalManga.current
    if (isBigText()) {
        Column(modifier) {
            ValueRow("Back leans forward", degrees(numbers.backDeg), valueStyle = ZudonType.Number)
            ValueRow("Hip to bar line", "${numbers.hipToBarCm} cm", valueStyle = ZudonType.Number)
            ValueRow("Knee to bar line", "${numbers.kneeToBarCm} cm", valueStyle = ZudonType.Number)
        }
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            FitText(degrees(numbers.backDeg), ZudonType.Number, colors.ink)
            Text("back leans forward", style = ZudonType.Small, color = colors.muted)
        }
        listOf("hip to bar line" to numbers.hipToBarCm, "knee to bar line" to numbers.kneeToBarCm).forEach { (name, cm) ->
            Column(Modifier.weight(1f)) {
                NumberWithUnit("$cm", "cm", colors.ink)
                Text(name, style = ZudonType.Small, color = colors.muted)
            }
        }
    }
}

/** With big text or the phone on its side the numbers go to the text below, or nothing is left for the man. */
@Composable
internal fun hasRoomForNumbers(): Boolean = !isBigText() && LocalConfiguration.current.let { it.screenHeightDp >= it.screenWidthDp }

/** Stop or Play, and the slider through the rep. */
@Composable
internal fun ManControls(clock: RepClock, ticks: List<BiomechanicsVisualizerViewModel.PhaseTick>) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SmallButton(if (clock.isPlaying) "Stop" else "Play", clock::toggle, Modifier.widthIn(min = 84.dp), seed = "stop or play")
        Box(Modifier.weight(1f)) { ClockSlider(clock, ticks) }
    }
}

/** Its own function, so only the slider is built again while he moves. */
@Composable
private fun ClockSlider(clock: RepClock, ticks: List<BiomechanicsVisualizerViewModel.PhaseTick>) {
    val progress = clock.progress
    RepSlider(progress, clock::slideTo, ticks, if (clock.isPlaying) "Playing" else "${(progress * 100).roundToInt()}%")
}

/**
 * "45°". Zen Kaku's ° is as wide as a Japanese letter, with its ink on the left, so the space after it looked three times too
 * wide: this ° comes from the phone's own font.
 */
internal fun degrees(value: Int): AnnotatedString = withNormalDegrees("$value°")

/** The same for a whole sentence: every ° in it from the phone's own font. */
internal fun withNormalDegrees(text: String): AnnotatedString = buildAnnotatedString {
    text.split("°").forEachIndexed { index, part ->
        if (index > 0) withStyle(SpanStyle(fontFamily = FontFamily.Default)) { append("°") }
        append(part)
    }
}

/** "45° forward", at the bottom of the squat or the start of the deadlift. */
internal fun BodyMotion.leanText(): AnnotatedString? = torsoLeanDeg?.let { lean ->
    buildAnnotatedString {
        append(degrees(abs(lean).roundToInt()))
        append(" forward")
    }
}

internal fun BodyMotion.phaseTicks() = ticks.asPhaseTicks()

internal fun List<MotionTick>.asPhaseTicks() = map { BiomechanicsVisualizerViewModel.PhaseTick(it.fraction, it.label) }

internal val previewMotion get() = buildMotion(BuildLengths.proportional(BuildLengths.DEFAULT_HEIGHT_CM), LiftType.SQUAT)
