package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.zudon.app.domain.util.PressFigure
import com.zudon.app.domain.util.PressNumbers
import com.zudon.app.domain.util.PressView
import com.zudon.app.domain.util.SideMan
import com.zudon.app.domain.util.TurnedMan
import com.zudon.app.domain.util.buildMotion
import com.zudon.app.domain.util.numbers
import com.zudon.app.domain.util.pressNumbers
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.NumberWithUnit
import com.zudon.app.presentation.components.PressManPicture
import com.zudon.app.presentation.components.RepClock
import com.zudon.app.presentation.components.SideManPicture
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.screens.body.formatCm
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import kotlin.math.abs
import kotlin.math.roundToInt

/** The four lifts with their names on a chip or button. */
internal val MAN_LIFTS = listOf(
    LiftType.SQUAT to "Squat", LiftType.DEADLIFT to "Deadlift", LiftType.OVERHEAD_PRESS to "Overhead press", LiftType.BENCH to "Bench press"
)

/** What he does on the cards and on the page of the own proportions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiftChips(chosen: LiftType, onLiftSelected: (LiftType) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MAN_LIFTS.forEach { (lift, name) ->
            ZudonChip(name, lift == chosen, { onLiftSelected(lift) }, Modifier.minimumInteractiveComponentSize())
        }
    }
}

/** What has to fit into a picture: [sideCm] for the squat and the deadlift, [press] for the presses. */
internal class ManView(val sideCm: Double, val press: PressView?)

/** The same for all of [motions], so nobody looks bigger than he is. */
internal fun viewOf(motions: List<BodyMotion>) = ManView(
    sideCm = motions.maxOfOrNull { SideMan.viewHeightCm(it) } ?: 0.0, press = motions.mapNotNull { it.press?.view }.reduceOrNull(PressView::with)
)

/**
 * The man of any lift. [hasLines] = with the red lines, [isFramed] = inside `cutBox(clip = true)`. [view] = the one of all men
 * that are compared. Empty when the file of his drawing is broken.
 */
@Composable
internal fun ManPicture(
    motion: BodyMotion, clock: RepClock, modifier: Modifier, view: ManView? = null, hasLines: Boolean = false, isFramed: Boolean = false
) {
    val press = motion.press
    when {
        press != null -> PressManPicture(press, clock, modifier, hasLines, view?.press ?: press.view, isFramed)
        motion.manAt != null -> SideManPicture(motion, clock, modifier, hasLines, view?.sideCm ?: SideMan.viewHeightCm(motion))
        else -> Spacer(modifier)
    }
}

/** One man with the red lines, in a frame. */
@Composable
internal fun OneMan(motion: BodyMotion, clock: RepClock) {
    if (motion.press != null || motion.manAt != null) ManPicture(motion, clock, manFrame(), hasLines = true, isFramed = true)
}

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
    val view = viewOf(motions)
    Row(
        Modifier.fillMaxSize().padding(horizontal = ZudonSpacing.Screen, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        motions.forEachIndexed { index, motion ->
            Column(Modifier.weight(1f)) {
                Text(
                    names.getOrElse(index) { "" }, style = ZudonType.Body, color = colors.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                ManPicture(
                    motion, clock, Modifier.fillMaxWidth().weight(1f).cutBox("man $index", colors.panel, colors.ink, clip = true, inkRoom = InkRoom(10.dp, 0.dp)),
                    view, hasLines = true, isFramed = true
                )
                ManCaption(motion, clock, Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
    }
}

/** Only builds what shows it again when one of the numbers changes. */
@Composable
private fun numbersAt(motion: BodyMotion, clock: RepClock): ManNumbers? {
    val numbers by remember(motion, clock) { derivedStateOf { motion.manAt?.invoke(clock.progress)?.numbers() } }
    return numbers
}

/** The same for a press. */
@Composable
private fun pressNumbersAt(motion: BodyMotion, clock: RepClock): PressNumbers? {
    val numbers by remember(motion, clock) { derivedStateOf { motion.pressNumbers(TurnedMan.frameAt(clock.progress, PressFigure.FRAMES)) } }
    return numbers
}

private fun PressNumbers.wayText() = "${if (isWayEstimated) "≈ " else ""}${formatCm(wayCm)}"

private fun PressNumbers.gripText() = "${if (isGripEstimated) "≈ " else ""}${formatCm(gripCm)}"

/** The three numbers as one text, for a small place. */
@Composable
internal fun ManCaption(motion: BodyMotion, clock: RepClock, modifier: Modifier = Modifier) {
    val press = pressNumbersAt(motion, clock)
    val numbers = numbersAt(motion, clock)
    if (press == null && numbers == null) return
    Text(
        if (numbers == null) AnnotatedString(press?.caption().orEmpty()) else buildAnnotatedString {
            append("Back ")
            append(degrees(numbers.backDeg))
            append(", hip ${numbers.hipToBarCm} cm, knee ${numbers.kneeToBarCm} cm")
        },
        style = ZudonType.Small, color = LocalManga.current.ink, modifier = modifier
    )
}

private fun PressNumbers.caption() = "Bar moves ${wayText()} cm, grip ${gripText()} cm, bar to shoulder line ≈ $barToShoulderCm cm"

/** A number with its unit, or as it is without one, and what it says. */
private class ShownNumber(val value: AnnotatedString, val unit: String?, val name: String)

private fun ManNumbers.shown() = listOf(
    ShownNumber(degrees(backDeg), null, "back leans forward"), ShownNumber(AnnotatedString("$hipToBarCm"), "cm", "hip to bar line"),
    ShownNumber(AnnotatedString("$kneeToBarCm"), "cm", "knee to bar line")
)

private fun PressNumbers.shown() = listOf(
    ShownNumber(AnnotatedString(wayText()), "cm", "the bar moves"), ShownNumber(AnnotatedString(gripText()), "cm", "grip width"),
    ShownNumber(AnnotatedString("≈ $barToShoulderCm"), "cm", "bar to shoulder line")
)

/** The three numbers that follow the man: next to each other, or as lines with big text. */
@Composable
internal fun ManNumbersRow(motion: BodyMotion, clock: RepClock, modifier: Modifier = Modifier) {
    val numbers = pressNumbersAt(motion, clock)?.shown() ?: numbersAt(motion, clock)?.shown() ?: return
    val colors = LocalManga.current
    if (isBigText()) {
        Column(modifier) {
            numbers.forEach { number ->
                val value = if (number.unit == null) number.value else AnnotatedString("${number.value} ${number.unit}")
                ValueRow(number.name.replaceFirstChar { it.uppercase() }, value, valueStyle = ZudonType.Number)
            }
        }
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        numbers.forEach { number ->
            Column(Modifier.weight(1f)) {
                if (number.unit == null) FitText(number.value, ZudonType.Number, colors.ink) else NumberWithUnit(number.value.text, number.unit, colors.ink)
                Text(number.name, style = ZudonType.Small, color = colors.muted)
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

/** Under the name on a card: how far his back leans, or how far the bar moves in a press. */
internal fun BodyMotion.cardText(): AnnotatedString? = pressNumbers(0)?.let { AnnotatedString("Bar moves ${it.wayText()} cm") } ?: leanText()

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
