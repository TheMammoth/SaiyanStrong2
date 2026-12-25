package com.saiyanstrong.presentation.screens.session_complete

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.PrKind
import com.saiyanstrong.domain.util.SetPr
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.presentation.components.Burst
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.HiddenShareCard
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.RedLifter
import com.saiyanstrong.presentation.components.SHARE_CARD_HEIGHT_PX
import com.saiyanstrong.presentation.components.SHARE_CARD_WIDTH_PX
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.ShareCardCapture
import com.saiyanstrong.presentation.components.ShareCardPage
import com.saiyanstrong.presentation.components.SoundWord
import com.saiyanstrong.presentation.components.SpeedLines
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.FullColour
import com.saiyanstrong.presentation.theme.LocalAppearance
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter
import kotlinx.coroutines.launch

/** Once, right after a workout with a PR. [prs]: 1RM PRs first, then the biggest; never empty. */
@Composable
internal fun PrPage(prs: List<SetPr>, onShare: (Bitmap) -> Unit, onContinue: () -> Unit) {
    val colors = LocalManga.current
    val scope = rememberCoroutineScope()
    val top = topLift(prs)
    val shareCard = remember { ShareCardCapture() }
    HiddenShareCard(shareCard, SHARE_CARD_WIDTH_PX, SHARE_CARD_HEIGHT_PX) { PrShareCard(prs) }
    Column(Modifier.fillMaxSize().background(colors.paper).padding(horizontal = SaiyanSpacing.Screen)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
        ) {
            PrPoster(top, Modifier.fillMaxWidth(), if (isBigText()) 190.dp else 290.dp)
            if (prs.size > top.size) MoreRecords(prs - top.toSet())
        }
        SecondaryButton("Share this page", { scope.launch { shareCard.capture()?.let(onShare) } }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SecondaryButton("See the workout", onContinue, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
    }
}

/** The first PR and, if its exercise has both kinds, the other one. */
private fun topLift(prs: List<SetPr>): List<SetPr> = prs.filter { it.exercise.id == prs.first().exercise.id }

/**
 * The lift on red with its records in a burst. Everything stands in rows, so big text makes it longer and covers nothing.
 * [pictureHeight] null = what the text leaves of a fixed height.
 */
@Composable
private fun PrPoster(records: List<SetPr>, modifier: Modifier, pictureHeight: Dp?) {
    val colors = LocalManga.current
    val exercise = records.first().exercise
    val art = artFor(exercise)
    Box(modifier.cutBox("pr poster", colors.red, colors.ink, 4.dp, clip = true)) {
        SpeedLines(Modifier.matchParentSize(), FullColour.Line)
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                records.forEach {
                    Text(
                        "${it.pr.kind.label}!", style = SaiyanType.Title, color = colors.ink,
                        modifier = Modifier.cutBox("new pr ${it.pr.kind}", colors.panel, colors.ink).padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
            Row(Modifier.fillMaxWidth().then(if (pictureHeight != null) Modifier.height(pictureHeight) else Modifier.weight(1f))) {
                if (LocalAppearance.current.soundWords) {
                    SoundWord(soundWordOf(art.pose), big = !isBigText(), color = FullColour.White, outlineColor = FullColour.Line)
                }
                RedLifter(art, Modifier.weight(1f).fillMaxHeight())
            }
            Burst(Modifier.fillMaxWidth(), PaddingValues(horizontal = 52.dp, vertical = 34.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        exercise.name, style = SaiyanType.Body, color = colors.ink,
                        textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                    records.forEachIndexed { i, it ->
                        val reps = it.set.reps
                        FitText(
                            WeightFormatter.format(it.set.weightKg) + if (reps > 1) " × $reps" else "",
                            if (i == 0) SaiyanType.BigNumber.copy(fontSize = SaiyanType.Display.fontSize * 1.3f) else SaiyanType.Title, colors.ink, centered = true
                        )
                        Text(prText(it), style = SaiyanType.Small, color = colors.ink, textAlign = TextAlign.Center)
                    }
                    estimateText(records)?.let { Text(it, style = SaiyanType.Small, color = colors.ink, textAlign = TextAlign.Center) }
                }
            }
        }
    }
}

@Composable
private fun MoreRecords(prs: List<SetPr>) {
    val colors = LocalManga.current
    MangaPanel("more records") {
        Text(if (prs.size == 1) "One more PR" else "${prs.size} more PRs", style = SaiyanType.Title, color = colors.ink)
        prs.forEach {
            Text(it.exercise.name, style = SaiyanType.Heading, color = colors.ink, modifier = Modifier.padding(top = 10.dp))
            Text("${it.pr.kind.label}: ${WeightFormatter.format(it.set.weightKg)} × ${it.set.reps}", style = SaiyanType.Body, color = colors.ink)
            Text(prText(it), style = SaiyanType.Small, color = colors.muted)
            estimateText(listOf(it))?.let { text -> Text(text, style = SaiyanType.Small, color = colors.muted) }
        }
    }
}

@Composable
private fun PrShareCard(prs: List<SetPr>) = ShareCardPage {
    val top = topLift(prs)
    val more = prs.size - top.size
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        PrPoster(top, Modifier.fillMaxWidth().weight(1f), pictureHeight = null)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SaiyanStrong", style = SaiyanType.Heading, color = colors.ink)
            if (more > 0) Text("and $more more ${if (more == 1) "PR" else "PRs"}", style = SaiyanType.Body, color = colors.ink)
        }
    }
}

/** One sign per line, from top to bottom. */
internal fun soundWordOf(pose: HeroPose): String = when (pose) {
    HeroPose.SQUAT -> "ズ\nン"
    HeroPose.BENCH -> "グ\nン"
    HeroPose.OVERHEAD_PRESS -> "ド\nン"
    HeroPose.DEADLIFT, HeroPose.PRESS, HeroPose.PLATE -> "ガ\nン"
}

private val previewPrs = listOf(
    previewPr(1, "Deadlift (Barbell)", 250.0, 1, PrKind.ONE_RM), previewPr(1, "Deadlift (Barbell)", 220.0, 5, PrKind.REPS),
    previewPr(2, "Squat (Barbell)", 190.0, 5, PrKind.REPS)
)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun PrPagePreview() = SaiyanTheme { PrPage(previewPrs, onShare = {}, onContinue = {}) }

@Preview(name = "Card", widthDp = 360, heightDp = 450)
@Composable
private fun PrCardPreview() = SaiyanTheme { PrShareCard(previewPrs) }
