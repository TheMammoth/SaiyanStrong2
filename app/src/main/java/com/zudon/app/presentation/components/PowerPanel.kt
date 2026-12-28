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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.nextStage
import com.zudon.app.domain.util.powerBubble
import com.zudon.app.domain.util.powerText
import com.zudon.app.domain.util.spokenPower
import com.zudon.app.presentation.theme.LevelColors
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** The bar and his face are free down to here; the sound word and the bubble start below it. */
private val UnderTheBar = 120.dp

/**
 * The hero with his power in a burst. The words stand in rows, so with big text the panel grows and nothing covers
 * anything else. [power] null = still loading. [isFirstDay] = no workout yet: without a number.
 */
@Composable
fun PowerPanel(
    power: PowerLevel?,
    modifier: Modifier = Modifier,
    isFirstDay: Boolean = false,
    minHeight: Dp = 360.dp,
    /** Opens the page with all levels; null = no "?" and no tap. */
    onInfo: (() -> Unit)? = null,
) {
    val colors = LocalManga.current
    val bigText = isBigText()
    Box(
        modifier.fillMaxWidth()
            .cutBox("power panel", colors.panel, colors.ink, clip = true)
            .then(if (onInfo != null) Modifier.clickable(onClickLabel = INFO_LABEL, onClick = onInfo) else Modifier)
    ) {
        if (power != null) LevelHero(power.stage, Modifier.matchParentSize(), LevelView.CLOSE)
        Column(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth().padding(top = UnderTheBar), horizontalArrangement = Arrangement.SpaceBetween) {
                Box { if (power != null && !isFirstDay) HeroSoundWord("ド\nン", power.stage, big = !bigText) }
                if (power != null) {
                    val words = if (isFirstDay) "I'm only a sketch. Draw me!" else powerBubble(power.current)
                    SpeechBubble(words, Modifier.widthIn(max = if (bigText) 200.dp else 128.dp).speaks(words))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                if (isFirstDay) ChapterTitle("Chapter 1", "The first lift", Modifier.weight(1f)) else {
                    Burst(Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Power", style = ZudonType.Body, color = colors.ink, textAlign = TextAlign.Center)
                            PowerNumber(power?.current, centered = true)
                        }
                    }
                }
                if (onInfo != null) MangaIconButton(Icons.Filled.QuestionMark, INFO_LABEL, onInfo)
            }
        }
    }
}

private const val INFO_LABEL = "All levels"

@Composable
private fun ChapterTitle(chapter: String, title: String, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.cutBox("chapter", colors.ink, colors.ink).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(chapter, style = ZudonType.Body, color = colors.onInk)
        FitText(title.uppercase(), ZudonType.Display, colors.onInk, maxLines = 2)
    }
}

/** Power in big letters; null = still loading. */
@Composable
fun PowerNumber(power: Int?, modifier: Modifier = Modifier, centered: Boolean = false) {
    val words = power?.let(::powerText) ?: "…"
    FitText(words, ZudonType.Display, LocalManga.current.ink, modifier.speaks(words), centered = centered)
}

/** For a text with a [powerText] in it, see [spokenPower]. */
fun Modifier.speaks(text: String): Modifier = semantics { contentDescription = spokenPower(text) }

/** A sound word on the hero's drawing, unless sound words are off. */
@Composable
fun HeroSoundWord(word: String, stage: ZudonStage, big: Boolean, modifier: Modifier = Modifier) {
    if (!LocalAppearance.current.soundWords) return
    val (color, outline) = heroWordColors(stage)
    SoundWord(word, big, modifier, color, outline)
}

/** The colour and the outline of a sound word: they stand out on the background of [stage]. */
@Composable
fun heroWordColors(stage: ZudonStage): Pair<Color, Color> = when (stage) {
    ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN, ZudonStage.ENHANCED_HUMAN -> LocalManga.current.redText to LocalManga.current.panel
    ZudonStage.TITAN -> LevelColors.White to LevelColors.Line
    ZudonStage.SUPERHUMAN, ZudonStage.MYTHIC, ZudonStage.PLANETARY, ZudonStage.COSMIC -> LevelColors.Cape to LevelColors.White
}

/** The level's name, a bar and "62% to Peak human". [power] null = still loading. */
@Composable
fun StageLine(power: PowerLevel?, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val next = power?.let { nextStage(it.current) }
    val left = when {
        power == null -> "…"
        next == null -> "You are at the top."
        power.current == 0 -> "${powerText(next.threshold)} to ${next.label}"
        else -> "${(power.progressToNext * 100).toInt()}% to ${next.label}"
    }
    val progress = if (power != null && next == null) 1f else power?.progressToNext ?: 0f
    val bigText = isBigText()
    val name = @Composable {
        FitText(
            power?.stage?.label ?: "…", ZudonType.Title, colors.onInk, maxLines = if (bigText) 2 else 1,
            modifier = Modifier.cutBox("stage name", colors.ink, colors.ink).padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (bigText) 8.dp else 4.dp)) {
        if (bigText) {
            name()
            ProgressBar(progress, Modifier.fillMaxWidth())
        } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            name()
            ProgressBar(progress, Modifier.weight(1f))
        }
        Text(left, style = ZudonType.Body, color = colors.ink, modifier = Modifier.speaks(left))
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
private fun PowerPreview(power: Int, isFirstDay: Boolean = false) = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PowerPanel(previewPower(power), isFirstDay = isFirstDay, onInfo = {})
        StageLine(previewPower(power))
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun HumanPreview() = PowerPreview(12_480)

@PreviewLightDark
@Composable
private fun FirstDayPreview() = PowerPreview(0, isFirstDay = true)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun EnhancedHumanPreview() = PowerPreview(ZudonStage.ENHANCED_HUMAN.threshold)

@PreviewLightDark
@Composable
private fun TitanPreview() = PowerPreview(ZudonStage.TITAN.threshold)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun CosmicPreview() = PowerPreview(ZudonStage.COSMIC.threshold)
