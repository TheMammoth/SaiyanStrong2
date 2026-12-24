package com.saiyanstrong.presentation.screens.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.FinishedRun
import com.saiyanstrong.domain.model.LiftChange
import com.saiyanstrong.domain.model.ProgramResult
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.WeightFormatter
import kotlin.math.abs

/** Takes the place of the "Today" card after the last day. */
@Composable
internal fun ProgramResultCard(result: ProgramResult, onRunAgain: () -> Unit, onClose: () -> Unit) {
    val program = result.run.program
    ArmorCard("program finished", modifier = Modifier.padding(bottom = SaiyanSpacing.Gap), highlight = LocalSaiyanAccent.current) {
        Text("Program finished", style = SaiyanType.Small, color = LocalSaiyanAccent.current)
        Text(program.name, style = SaiyanType.Heading, color = TextHigh, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${result.daysDone} of ${program.weeks * program.daysPerWeek} workouts done", style = SaiyanType.Small, color = TextMuted)
        if (result.lifts.isNotEmpty()) {
            Text(
                "Best estimated 1RM, 90 days before → during the program", style = SaiyanType.Small, color = TextMuted,
                modifier = Modifier.padding(top = 8.dp)
            )
            result.lifts.forEach { lift ->
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(lift.name, style = SaiyanType.Body, color = TextHigh)
                    Text(lift.label(), style = SaiyanType.Body, color = TextHigh)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryButton("Run again", onClick = onRunAgain, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", style = SaiyanType.Body, color = TextMuted) }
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
                lifts = listOf(LiftChange("Squat", 180.0, 187.5), LiftChange("Bench press", 120.0, 119.0))
            ),
            onRunAgain = {}, onClose = {}
        )
    }
}
