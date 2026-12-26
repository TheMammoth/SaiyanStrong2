package com.zudon.app.presentation.screens.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.FinishedRun
import com.zudon.app.domain.model.LiftChange
import com.zudon.app.domain.model.ProgramResult
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.SaiyanSpacing
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.SaiyanTheme
import com.zudon.app.presentation.theme.SaiyanType
import com.zudon.app.util.WeightFormatter
import kotlin.math.abs

/** Takes the place of the "Today" card after the last day. */
@Composable
internal fun ProgramResultCard(result: ProgramResult, onRunAgain: () -> Unit, onClose: () -> Unit) {
    val colors = LocalManga.current
    val program = result.run.program
    MangaPanel("program finished", modifier = Modifier.padding(bottom = SaiyanSpacing.Gap)) {
        Text(
            "Program finished", style = SaiyanType.Body, color = colors.onInk,
            modifier = Modifier.cutBox("program finished label", colors.ink, colors.ink).padding(horizontal = 10.dp, vertical = 4.dp)
        )
        FitText(program.name, SaiyanType.Title, colors.ink, Modifier.padding(top = 8.dp), maxLines = 3)
        Text("${result.daysDone} of ${program.weeks * program.daysPerWeek} workouts done", style = SaiyanType.Small, color = colors.muted)
        if (result.lifts.isNotEmpty()) {
            Text(
                "Best estimated 1RM, 90 days before → during the program", style = SaiyanType.Small, color = colors.muted,
                modifier = Modifier.padding(top = 8.dp)
            )
            result.lifts.forEach { lift ->
                PictureLine(lift.exerciseId, "result ${lift.exerciseId}", Modifier.padding(top = 8.dp)) {
                    Text(lift.name, style = SaiyanType.Body, color = colors.ink)
                    Text(lift.label(), style = SaiyanType.Body, color = colors.ink)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryButton("Run again", onClick = onRunAgain, modifier = Modifier.weight(1f))
            SecondaryButton("Close", onClick = onClose, modifier = Modifier.weight(1f))
        }
    }
}

/** "180.0 kg → 187.5 kg (+7.5 kg)". */
private fun LiftChange.label(): String {
    val changeKg = duringKg - beforeKg
    val sign = if (changeKg < 0) "−" else "+"
    return "${WeightFormatter.formatOneRm(beforeKg)} → ${WeightFormatter.formatOneRm(duringKg)} ($sign${WeightFormatter.formatOneRm(abs(changeKg))})"
}

@PreviewLightDark
@Composable
private fun ProgramResultPreview() {
    SaiyanTheme {
        ProgramResultCard(
            ProgramResult(
                FinishedRun(1, previewActiveProgram.program, 0, 1), daysDone = 5,
                lifts = listOf(LiftChange("Squat", 1, 180.0, 187.5), LiftChange("Bench press", 3, 120.0, 119.0))
            ),
            onRunAgain = {}, onClose = {}
        )
    }
}
