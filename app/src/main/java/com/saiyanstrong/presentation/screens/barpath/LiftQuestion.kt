package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.SaiyanTheme

/** The workout of a saved video has [setCount] sets of [oldName]: which of them were really [exercise]? */
data class LiftQuestion(val exercise: Exercise, val oldName: String, val setCount: Int)

@Composable
internal fun LiftQuestionDialog(question: LiftQuestion, onAnswer: (allSets: Boolean) -> Unit, onDismiss: () -> Unit) =
    LiftQuestionDialog(question.exercise.name, question.oldName, question.setCount, onAnswer, onDismiss)

@Composable
private fun LiftQuestionDialog(newName: String, oldName: String, setCount: Int, onAnswer: (allSets: Boolean) -> Unit, onDismiss: () -> Unit) {
    val others = setCount - 1
    MangaDialog("Change to $newName?", onDismiss, buttons = { SmallButton("Cancel", onDismiss, Modifier.weight(1f)) }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "This workout has $others more ${if (others == 1) "set" else "sets"} of $oldName.",
                style = SaiyanType.Body, color = LocalManga.current.ink
            )
            SmallButton("Only this set", { onAnswer(false) }, Modifier.fillMaxWidth())
            SmallButton("All $setCount sets", { onAnswer(true) }, Modifier.fillMaxWidth(), seed = "All sets")
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun LiftQuestionDialogPreview() {
    SaiyanTheme { LiftQuestionDialog("Bench Press (Barbell)", "Squat (Barbell)", setCount = 4, onAnswer = {}, onDismiss = {}) }
}
