package com.zudon.app.presentation.screens.session_complete

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.MuscleGroup
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.Pr
import com.zudon.app.domain.util.PrKind
import com.zudon.app.domain.util.SetPr
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.LiftScene
import com.zudon.app.presentation.components.SpeechBubble
import com.zudon.app.presentation.components.SpeedLines
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.panelEnter
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter

private val Gap = 10.dp

/** The workout as a manga page: one panel per exercise, the first one with the name of the workout. A PR makes its panel red. */
@Composable
internal fun ChapterPanels(title: String, rows: List<ExerciseRow>, prs: Map<Int, List<SetPr>>, nextDay: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        val first = rows.firstOrNull()
        TitlePanel(title, first, first?.let { prs[it.exerciseId] }.orEmpty(), Modifier.panelEnter(0))
        rows.drop(1).chunked(if (isBigText()) 1 else 2).forEachIndexed { i, pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).panelEnter(i + 1), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                pair.forEach { LiftPanel(it, prs[it.exerciseId].orEmpty(), Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        nextDay?.let { NextChapter(it) }
    }
}

@Composable
private fun TitlePanel(title: String, row: ExerciseRow?, prs: List<SetPr>, modifier: Modifier) {
    val colors = LocalManga.current
    val art = row?.art ?: LiftArt(null, HeroPose.PLATE)
    val box = modifier.fillMaxWidth().cutBox("chapter title panel", if (prs.isNotEmpty()) colors.red else colors.panel, colors.ink, clip = true)
    val name = @Composable { nameModifier: Modifier ->
        FitText(
            title.uppercase(), ZudonType.Display, colors.onInk, maxLines = 5,
            modifier = nameModifier.cutBox("chapter title", colors.ink, colors.ink).padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
    if (isBigText()) {
        Column(box) {
            name(Modifier.fillMaxWidth().padding(12.dp))
            LiftScene(art, prs.isNotEmpty(), Modifier.fillMaxWidth().height(150.dp))
            row?.let { LiftWords(it, prs, Modifier.fillMaxWidth().background(colors.panel)) }
        }
        return
    }
    Row(box.height(IntrinsicSize.Min)) {
        Box(Modifier.weight(1.5f).fillMaxHeight().heightIn(min = 190.dp)) {
            SpeedLines(Modifier.matchParentSize(), if (prs.isNotEmpty()) FullColour.Line else colors.ink)
            Column(Modifier.fillMaxHeight().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                name(Modifier.padding(bottom = 12.dp))
                row?.let { LiftWords(it, prs, Modifier.cutBox("first lift", colors.panel, colors.ink)) }
            }
        }
        LiftScene(art, prs.isNotEmpty(), Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun LiftPanel(row: ExerciseRow, prs: List<SetPr>, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.cutBox("lift panel ${row.logId}", colors.panel, colors.ink, clip = true, inkRoom = InkRoom(10.dp, 10.dp))) {
        LiftScene(row.art, prs.isNotEmpty(), Modifier.fillMaxWidth().height(140.dp))
        Spacer(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        LiftWords(row, prs, Modifier.fillMaxWidth())
    }
}

/** Always on a flat box, next to or under the drawing and never on it. With a PR it's the set of the PR (or both), else the heaviest. */
@Composable
private fun LiftWords(row: ExerciseRow, prs: List<SetPr>, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(row.name, style = ZudonType.Body, color = colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (prs.isEmpty()) FitText("${WeightFormatter.format(row.bestWeightKg)} × ${row.bestReps}", ZudonType.Number, colors.ink)
        prs.forEach { record ->
            PrLabel(record, seed = "${record.pr.kind} ${row.logId}", Modifier.padding(top = 6.dp, bottom = 4.dp))
            FitText("${WeightFormatter.format(record.set.weightKg)} × ${record.set.reps}", ZudonType.Number, colors.ink)
            Text(prText(record), style = ZudonType.Small, color = colors.ink)
        }
        estimateText(prs)?.let { Text(it, style = ZudonType.Small, color = colors.muted, modifier = Modifier.padding(top = 4.dp)) }
    }
}

/** "1RM PR" or "Rep PR" on red. */
@Composable
internal fun PrLabel(record: SetPr, seed: String, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Text(
        record.pr.kind.label, style = ZudonType.Small, color = colors.onRed,
        modifier = modifier.cutBox(seed, colors.red, colors.ink, 2.dp, ink = BoxInk.CLEAN).padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun NextChapter(day: String) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxWidth().cutBox("next chapter", colors.ink, colors.ink).padding(14.dp)) {
        SpeechBubble("Next chapter: $day", Modifier.align(Alignment.End))
        Text("To be continued…", style = ZudonType.Title, color = colors.onInk)
    }
}

/** What is new about a PR, in a few words. */
internal fun prText(record: SetPr): String {
    val (kind, gainKg, gainReps) = record.pr
    val reps = record.set.reps
    val kg = WeightFormatter.format(record.set.weightKg)
    return when {
        kind == PrKind.ONE_RM -> "${WeightFormatter.format(gainKg)} more than ever before"
        gainKg > 0.0 -> "${WeightFormatter.format(gainKg)} more than ever for $reps reps"
        gainReps > 0 -> "$gainReps ${if (gainReps == 1) "rep" else "reps"} more than ever with $kg"
        else -> "Your first set of $reps"
    }
}

/** The new estimated 1RM of an exercise with [prs]; null = it didn't get better. Never a PR by itself. */
internal fun estimateText(prs: List<SetPr>): String? =
    prs.firstNotNullOfOrNull { it.estimatedOneRmKg }?.let { "Estimated 1RM now ${WeightFormatter.formatOneRm(it)}" }

internal fun previewRow(id: Int, name: String, pose: HeroPose, weightKg: Double, reps: Int) = ExerciseRow(
    name, weightKg, weightKg * (1 + reps / 30.0), reps, 1, listOf(SetLog(id.toLong(), 1, weightKg, reps)), id, id.toLong(), reps, LiftArt(null, pose)
)

internal val previewRows = listOf(
    previewRow(1, "Deadlift (Barbell)", HeroPose.DEADLIFT, 250.0, 1),
    previewRow(2, "Squat (Barbell)", HeroPose.SQUAT, 190.0, 2),
    previewRow(3, "Romanian Deadlift (Dumbbell)", HeroPose.DEADLIFT, 40.0, 10),
)

internal fun previewPr(id: Int, name: String, weightKg: Double, reps: Int, kind: PrKind) = SetPr(
    Exercise(id, name, if (id == 2) ExerciseCategory.SQUAT else ExerciseCategory.HINGE, listOf(MuscleGroup.GLUTEUS_MAXIMUS), emptyList(), "", ""),
    SetLog(id.toLong(), 1, weightKg, reps), Pr(kind, 5.0), weightKg * (1 + reps / 30.0),
    estimatedOneRmKg = if (reps > 1) weightKg * (1 + reps / 30.0) else null
)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun ChapterPanelsPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp)) {
        ChapterPanels("Deadlift night", previewRows, mapOf(2 to listOf(previewPr(2, "Squat (Barbell)", 200.0, 1, PrKind.ONE_RM), previewPr(2, "Squat (Barbell)", 190.0, 2, PrKind.REPS))), nextDay = "Bench day")
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun RedTitlePreview() = ZudonTheme {
    ChapterPanels("Evening workout", previewRows.take(1), mapOf(1 to listOf(previewPr(1, "Deadlift (Barbell)", 250.0, 1, PrKind.ONE_RM))), nextDay = null)
}
