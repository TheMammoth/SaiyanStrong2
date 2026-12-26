package com.zudon.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.nextStage
import com.zudon.app.domain.util.powerBubble
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** The bar of the drawing is above this; the sound word and the bubble start below it. */
private val UnderTheBar = 104.dp

/**
 * The hero with the Power Level in a burst. The words stand in rows, so with big text the panel grows and nothing covers
 * anything else. [power] null = still loading. [isFirstDay] = no workout yet: the plain sketch, without a number.
 */
@Composable
fun PowerPanel(
    power: PowerLevel?,
    modifier: Modifier = Modifier,
    isFirstDay: Boolean = false,
    minHeight: Dp = 360.dp,
    /** Opens the explanation; null = no "?" and no tap. */
    onInfo: (() -> Unit)? = null,
) {
    val colors = LocalManga.current
    val bigText = isBigText()
    Box(
        modifier.fillMaxWidth()
            .cutBox("power panel", colors.panel, colors.ink, clip = true)
            .then(if (onInfo != null) Modifier.clickable(onClickLabel = INFO_LABEL, onClick = onInfo) else Modifier)
    ) {
        if (power != null) Hero(HeroPose.PRESS, power.stage, Modifier.matchParentSize(), speedLines = !isFirstDay)
        Column(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth().padding(top = UnderTheBar), horizontalArrangement = Arrangement.SpaceBetween) {
                Box { if (power != null && !isFirstDay) HeroSoundWord("ド\nン", power.stage, big = !bigText) }
                if (power != null) {
                    SpeechBubble(
                        if (isFirstDay) "I'm only a sketch. Draw me!" else powerBubble(power.current),
                        Modifier.widthIn(max = if (bigText) 200.dp else 150.dp)
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                if (isFirstDay) ChapterTitle("Chapter 1", "The first lift", Modifier.weight(1f)) else {
                    Burst(Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Power level", style = ZudonType.Body, color = colors.ink, textAlign = TextAlign.Center)
                            FitText(power?.let { "%,d".format(it.current) } ?: "…", ZudonType.Display, colors.ink, centered = true)
                        }
                    }
                }
                if (onInfo != null) MangaIconButton(Icons.Filled.QuestionMark, INFO_LABEL, onInfo)
            }
        }
    }
}

private const val INFO_LABEL = "What is Power Level?"

@Composable
private fun ChapterTitle(chapter: String, title: String, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.cutBox("chapter", colors.ink, colors.ink).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(chapter, style = ZudonType.Body, color = colors.onInk)
        FitText(title.uppercase(), ZudonType.Display, colors.onInk, maxLines = 2)
    }
}

/** A sound word on the hero's drawing, unless sound words are off. On the red drawing it's white. */
@Composable
fun HeroSoundWord(word: String, stage: ZudonStage, big: Boolean, modifier: Modifier = Modifier) {
    if (!LocalAppearance.current.soundWords) return
    if (stage == ZudonStage.RED_PRINT) SoundWord(word, big, modifier, FullColour.White, FullColour.Line) else SoundWord(word, big, modifier)
}

/** The stage's name, a bar and "62% to Ink". [power] null = still loading. */
@Composable
fun StageLine(power: PowerLevel?, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val next = power?.let { nextStage(it.current) }
    val left = when {
        power == null -> "…"
        next == null -> "Top stage"
        power.current == 0 -> "${"%,d".format(next.threshold)} to ${next.label}"
        else -> "${(power.progressToNext * 100).toInt()}% to ${next.label}"
    }
    val progress = if (power != null && next == null) 1f else power?.progressToNext ?: 0f
    val name = @Composable {
        Text(
            power?.stage?.label ?: "…", style = ZudonType.Title, color = colors.onInk, maxLines = 1,
            modifier = Modifier.cutBox("stage name", colors.ink, colors.ink).padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
    if (isBigText()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            name()
            ProgressBar(progress, Modifier.fillMaxWidth())
            Text(left, style = ZudonType.Body, color = colors.ink)
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            name()
            ProgressBar(progress, Modifier.weight(1f))
            Text(left, style = ZudonType.Body, color = colors.ink, maxLines = 1)
        }
    }
}

/** [progress] 0 to 1. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Box(modifier.height(16.dp).background(colors.panel).border(3.dp, colors.ink).padding(3.dp)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(colors.red))
    }
}

@Composable
private fun PowerPreview(current: Int, stage: ZudonStage, progress: Float, isFirstDay: Boolean = false) = ZudonTheme {
    val power = PowerLevel(current, stage, nextStage(current)?.threshold ?: current, progress)
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PowerPanel(power, isFirstDay = isFirstDay, onInfo = {})
        StageLine(power)
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun SketchPreview() = PowerPreview(12_480, ZudonStage.SKETCH, 0.62f)

@PreviewLightDark
@Composable
private fun FirstDayPreview() = PowerPreview(0, ZudonStage.SKETCH, 0f, isFirstDay = true)

@PreviewLightDark
@Composable
private fun RedPrintPreview() = PowerPreview(512_000, ZudonStage.RED_PRINT, 0.47f)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun TopStagePreview() = PowerPreview(1_250_000, ZudonStage.FULL_COLOUR, 1f)
