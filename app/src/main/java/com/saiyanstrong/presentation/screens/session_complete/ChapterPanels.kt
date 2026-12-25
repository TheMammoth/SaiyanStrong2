package com.saiyanstrong.presentation.screens.session_complete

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
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.Pr
import com.saiyanstrong.domain.util.PrKind
import com.saiyanstrong.domain.util.SetPr
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.LiftScene
import com.saiyanstrong.presentation.components.SpeechBubble
import com.saiyanstrong.presentation.components.SpeedLines
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.theme.FullColour
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter

private val Gap = 10.dp

/** The workout as a manga page: one panel per exercise, the first one with the name of the workout. A PR makes its panel red. */
@Composable
internal fun ChapterPanels(title: String, rows: List<ExerciseRow>, prs: Map<Int, SetPr>, nextDay: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        val first = rows.firstOrNull()
        TitlePanel(title, first, first?.let { prs[it.exerciseId] }, Modifier.panelEnter(0))
        rows.drop(1).chunked(if (isBigText()) 1 else 2).forEachIndexed { i, pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).panelEnter(i + 1), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                pair.forEach { LiftPanel(it, prs[it.exerciseId], Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        nextDay?.let { NextChapter(it) }
    }
}

@Composable
private fun TitlePanel(title: String, row: ExerciseRow?, pr: SetPr?, modifier: Modifier) {
    val colors = LocalManga.current
    val art = row?.art ?: LiftArt(null, HeroPose.PLATE)
    val box = modifier.fillMaxWidth().cutBox("chapter title panel", if (pr != null) colors.red else colors.panel, colors.ink, clip = true)
    val name = @Composable { nameModifier: Modifier ->
        FitText(
            title.uppercase(), SaiyanType.Display, colors.onInk, maxLines = 5,
            modifier = nameModifier.cutBox("chapter title", colors.ink, colors.ink).padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
    if (isBigText()) {
        Column(box) {
            name(Modifier.fillMaxWidth().padding(12.dp))
            LiftScene(art, pr != null, Modifier.fillMaxWidth().height(150.dp))
            row?.let { LiftWords(it, pr, Modifier.fillMaxWidth().background(colors.panel)) }
        }
        return
    }
    Row(box.height(IntrinsicSize.Min)) {
        Box(Modifier.weight(1.5f).fillMaxHeight().heightIn(min = 190.dp)) {
            SpeedLines(Modifier.matchParentSize(), if (pr != null) FullColour.Line else colors.ink)
            Column(Modifier.fillMaxHeight().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                name(Modifier.padding(bottom = 12.dp))
                row?.let { LiftWords(it, pr, Modifier.cutBox("first lift", colors.panel, colors.ink)) }
            }
        }
        LiftScene(art, pr != null, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun LiftPanel(row: ExerciseRow, pr: SetPr?, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.cutBox("lift panel ${row.logId}", colors.panel, colors.ink, clip = true)) {
        LiftScene(row.art, pr != null, Modifier.fillMaxWidth().height(140.dp))
        Spacer(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        LiftWords(row, pr, Modifier.fillMaxWidth())
    }
}

/** Always on a flat box, next to or under the drawing and never on it. With a PR it's the set of the PR, else the heaviest. */
@Composable
private fun LiftWords(row: ExerciseRow, pr: SetPr?, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (pr != null) {
            Text(
                "PR", style = SaiyanType.Small, color = colors.onRed,
                modifier = Modifier.padding(bottom = 4.dp).cutBox("pr ${row.logId}", colors.red, colors.ink, 2.dp).padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        Text(row.name, style = SaiyanType.Body, color = colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        val weightKg = pr?.set?.weightKg ?: row.bestWeightKg
        val reps = pr?.set?.reps ?: row.bestReps
        FitText("${WeightFormatter.format(weightKg)} × $reps", SaiyanType.Number, colors.ink)
        pr?.let { Text(prText(it), style = SaiyanType.Small, color = colors.ink) }
    }
}

@Composable
private fun NextChapter(day: String) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxWidth().cutBox("next chapter", colors.ink, colors.ink).padding(14.dp)) {
        SpeechBubble("Next chapter: $day", Modifier.align(Alignment.End))
        Text("To be continued…", style = SaiyanType.Title, color = colors.onInk)
    }
}

/** What is new about a PR, in a few words. */
internal fun prText(record: SetPr): String {
    val gainKg = record.pr.gainKg
    return when (record.pr.kind) {
        PrKind.HEAVIEST -> "${WeightFormatter.format(gainKg)} more than ever before"
        PrKind.REPS -> (if (record.set.reps == 1) "Your best single" else "Your best set of ${record.set.reps}") + ", ${WeightFormatter.format(gainKg)} more"
        // Under 0.05 kg would read "0.0 kg more".
        PrKind.ONE_RM -> "Estimated 1RM ${WeightFormatter.formatOneRm(record.oneRmKg)}" +
            if (gainKg >= 0.05) ", ${WeightFormatter.formatOneRm(gainKg)} more" else ""
    }
}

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
    SetLog(id.toLong(), 1, weightKg, reps), Pr(kind, 5.0), weightKg * (1 + reps / 30.0)
)

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun ChapterPanelsPreview() = SaiyanTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp)) {
        ChapterPanels("Deadlift night", previewRows, mapOf(2 to previewPr(2, "Squat (Barbell)", 190.0, 2, PrKind.REPS)), nextDay = "Bench day")
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun RedTitlePreview() = SaiyanTheme {
    ChapterPanels("Evening workout", previewRows.take(1), mapOf(1 to previewPr(1, "Deadlift (Barbell)", 250.0, 1, PrKind.HEAVIEST)), nextDay = null)
}
