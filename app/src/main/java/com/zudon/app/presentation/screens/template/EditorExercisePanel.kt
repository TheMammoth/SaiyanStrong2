package com.zudon.app.presentation.screens.template

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateSet
import com.zudon.app.domain.model.weightStepKg
import com.zudon.app.domain.util.SetNumber
import com.zudon.app.domain.util.Supersets
import com.zudon.app.domain.util.TargetWeightCalculator
import com.zudon.app.domain.util.artFor
import com.zudon.app.domain.util.setNumbers
import com.zudon.app.presentation.components.AddButton
import com.zudon.app.presentation.components.ArmorTextField
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.ExercisePicture
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.LiftRow
import com.zudon.app.presentation.components.MangaIconButton
import com.zudon.app.presentation.components.MangaMenu
import com.zudon.app.presentation.components.MenuEntry
import com.zudon.app.presentation.components.SupersetLabel
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.supersetBar
import com.zudon.app.presentation.screens.workout.SwipeToDeleteRow
import com.zudon.app.presentation.screens.workout.formatRestLabel
import com.zudon.app.presentation.screens.workout.rowLabel
import com.zudon.app.presentation.screens.workout.summary
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnInk
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter

/** What can be done with one exercise of the editor. */
internal class EditorExerciseActions(
    val onToggleOpen: () -> Unit = {},
    val onLinkWithNext: () -> Unit = {},
    val onUnlink: () -> Unit = {},
    /** -1 = up, 1 = down. */
    val onMove: (Int) -> Unit = {},
    val onRemove: () -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onProgressionChange: (String) -> Unit = {},
    val onAddSet: () -> Unit = {},
    val onOpenSet: (key: Int) -> Unit = {},
    val onDeleteSet: (key: Int) -> Unit = {}
)

/** An exercise that isn't open: its picture, name and plan in one line. */
@Composable
internal fun ClosedEditorExercise(number: Int, row: EditorExercise, isLinked: Boolean, onOpen: () -> Unit) = LiftRow(
    seed = "exercise ${row.exercise.id}", title = "$number. ${row.exercise.name}",
    detail = row.sets.map { it.target }.setLines().joinToString(", ").ifEmpty { "No planned sets" },
    onClick = onOpen, modifier = Modifier.supersetBar(isLinked), arrow = Icons.Default.KeyboardArrowDown, onClickLabel = "Open",
    over = if (isLinked) "Superset" else null, detailLines = 3
) { ExercisePicture(artFor(row.exercise), it, dark = true) }

/** An open exercise: its black title bar, its sets, and what belongs to all of them. */
@Composable
internal fun EditorExercisePanel(
    number: Int,
    row: EditorExercise,
    isProgramDay: Boolean,
    options: Supersets.Options,
    /** The set whose sheet is open. */
    editedKey: Int?,
    actions: EditorExerciseActions
) {
    val colors = LocalManga.current
    val id = row.exercise.id
    val weights = TargetWeightCalculator.weightsKg(row.sets.map { it.target }, row.maxKg, row.exercise.weightStepKg)
    Column(Modifier.fillMaxWidth().supersetBar(options.isLinked).cutBox("exercise $id", colors.panel, colors.ink, clip = true)) {
        TitleBar(number, row, isProgramDay, options, actions)
        Column(Modifier.padding(horizontal = 14.dp).padding(top = 10.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (options.isLinked) SupersetLabel()
            if (row.sets.isEmpty()) {
                Text("No planned sets: it starts with one empty row.", style = ZudonType.Small, color = colors.muted)
            }
            val numbers = setNumbers(row.sets.map { it.target.setType })
            row.sets.forEachIndexed { index, set ->
                key(set.key) {
                    SwipeToDeleteRow(onDelete = { actions.onDeleteSet(set.key) }) {
                        SetRow("exercise $id set ${index + 1}", numbers[index], set.target, weights[index], set.key == editedKey) { actions.onOpenSet(set.key) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AddButton("Add set", actions.onAddSet, Modifier.weight(1f))
                MangaIconButton(Icons.Default.KeyboardArrowUp, "Move up", { actions.onMove(-1) }, enabled = options.canMoveUp)
                MangaIconButton(Icons.Default.KeyboardArrowDown, "Move down", { actions.onMove(1) }, enabled = options.canMoveDown)
            }
            if (row.canProgress) ProgressionField(row, isProgramDay, actions.onProgressionChange)
            ArmorTextField(row.note, actions.onNoteChange, "Note", Modifier.fillMaxWidth(), singleLine = false)
        }
    }
}

@Composable
private fun TitleBar(number: Int, row: EditorExercise, isProgramDay: Boolean, options: Supersets.Options, actions: EditorExerciseActions) {
    val sets = if (row.sets.size == 1) "1 set" else "${row.sets.size} sets"
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(LocalManga.current.ink)
            .clickable(onClickLabel = "Close", role = Role.Button, onClick = actions.onToggleOpen),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExercisePicture(artFor(row.exercise), Modifier.width(64.dp).fillMaxHeight(), dark = true)
        OnInk {
            val colors = LocalManga.current
            Column(Modifier.weight(1f).heightIn(min = 68.dp).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
                FitText("$number. ${row.exercise.name}", ZudonType.Title, colors.ink, maxLines = 4)
                Text(sets, style = ZudonType.Small, color = colors.ink)
            }
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = colors.ink)
            Box(Modifier.padding(start = 4.dp, end = 10.dp)) { EditorExerciseMenu(row, sets, isProgramDay, options, actions) }
        }
    }
}

@Composable
private fun EditorExerciseMenu(row: EditorExercise, sets: String, isProgramDay: Boolean, options: Supersets.Options, actions: EditorExerciseActions) {
    var isOpen by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    MangaIconButton(Icons.Default.MoreVert, "Exercise options", { isOpen = true })
    MangaMenu("exercise menu", isOpen, onDismiss = { isOpen = false }) {
        buildList {
            if (options.canLinkNext) add(MenuEntry("Superset with next", onClick = actions.onLinkWithNext))
            if (options.isLinked) add(MenuEntry("Remove from superset", onClick = actions.onUnlink))
            add(MenuEntry("Remove exercise", isDelete = true) { confirmRemove = true })
        }
    }
    if (confirmRemove) ConfirmDialog(
        title = "Remove exercise?",
        message = "${row.exercise.name} ($sets) and its note will be removed from this ${if (isProgramDay) "day" else "template"}.",
        confirmLabel = "Remove", onConfirm = actions.onRemove, onDismiss = { confirmRemove = false }
    )
}

@Composable
private fun ProgressionField(row: EditorExercise, isProgramDay: Boolean, onChange: (String) -> Unit) = Column {
    ArmorTextField(
        row.progressionText, onChange, "Add kg when all reps are done", Modifier.fillMaxWidth(), keyboardType = KeyboardType.Decimal
    )
    val hint = when {
        row.progressionKg == null && row.progressionText.isNotBlank() ->
            "Type a number from 0 to ${WeightFormatter.format(EditorExercise.MAX_PROGRESSION_KG)}. Now it's off."
        row.progressionKg == null -> "Empty = off."
        isProgramDay -> "Added while the program runs, on every day with this exercise and this setting. The plan here stays the same. " +
            "Kg you add with \"Copy week\" comes on top."
        else -> "The kg here goes up after a workout with all reps done at the planned kg. For a range, reach the top number."
    }
    Text(hint, style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 4.dp))
}

/** One planned set. The red line = its sheet is open. */
@Composable
private fun SetRow(seed: String, number: SetNumber, target: TemplateSet, weightKg: Double?, isEdited: Boolean, onClick: () -> Unit) {
    val colors = LocalManga.current
    val isBig = isBigText()
    // A kg target already shows its weight.
    val kg = when (target.loadMode) {
        TargetLoad.NONE, TargetLoad.KG -> null
        TargetLoad.PERCENT, TargetLoad.RPE -> weightKg?.let { "≈ ${WeightFormatter.format(it)}" } ?: "no max yet"
        TargetLoad.TOP_SET_PERCENT -> weightKg?.let { "≈ ${WeightFormatter.format(it)}" } ?: "from the top set"
    }
    val details = listOfNotNull(target.setType.label.takeIf { isBig }, kg, target.restSec?.let { "rest ${formatRestLabel(it)}" })
    Row(
        Modifier.fillMaxWidth().cutBox(seed, colors.panel, if (isEdited) colors.redText else colors.ink, 2.dp, ink = BoxInk.CLEAN)
            .clickable(onClickLabel = "Edit", role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        FitText(rowLabel(number, target.setType, isFailure = false), ZudonType.Number, colors.ink, Modifier.width(30.dp))
        Column(Modifier.weight(1f)) {
            Text(target.summary(), style = ZudonType.Heading, color = colors.ink)
            if (details.isNotEmpty()) Text(details.joinToString(" · "), style = ZudonType.Small, color = colors.muted)
        }
        if (!isBig) Text(target.setType.label, style = ZudonType.Small, color = colors.muted)
    }
}
