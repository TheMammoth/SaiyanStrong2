package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.BarPosition
import com.saiyanstrong.domain.model.BenchArch
import com.saiyanstrong.domain.model.DeadliftStance
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.RepStop
import com.saiyanstrong.domain.model.StyleRole
import com.saiyanstrong.domain.model.StyledLift
import com.saiyanstrong.domain.util.BodyField
import com.saiyanstrong.domain.util.BodyMeasurementValidator
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.label
import com.saiyanstrong.presentation.components.summary
import com.saiyanstrong.presentation.screens.body.formatCm
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

private val DEPTH_RANGE = 15.0..85.0
private val GRIP_RANGE = 30.0..100.0
private val KNEE_RANGE = BodyField.KNEE_TRAVEL.min..BodyField.KNEE_TRAVEL.max

/** The lift's styles on the About tab: tap one to edit, add your own, remove or bring back. */
@Composable
internal fun LiftStyleCard(
    lift: StyledLift,
    styles: List<LiftStyle>,
    onSave: (LiftStyle) -> Unit,
    onRemove: (Long) -> Unit,
    onRestore: () -> Unit
) {
    var editing by remember { mutableStateOf<LiftStyle?>(null) }
    val active = styles.filter { !it.archived }

    ArmorCard {
        Text("Styles", style = SaiyanType.Heading, color = TextHigh)
        Text(
            "The same lift done another way. New singles get Competition, sets of 2 or more get Gym. Tap the style on a set to change it. " +
                "Pick a style at the top of the screen to measure its range of motion.",
            style = SaiyanType.Small, color = TextMuted
        )
        Spacer(Modifier.height(8.dp))
        active.forEach { style ->
            Row(
                Modifier.fillMaxWidth().clip(ChipShape).clickable { editing = style }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(style.name, style = SaiyanType.Body, color = TextHigh)
                    Text(style.summary() ?: "Tap to set it up", style = SaiyanType.Small, color = TextMuted)
                }
                Icon(Icons.Filled.Edit, contentDescription = "Edit ${style.name}", tint = TextMuted)
            }
        }
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            "Add a style", onClick = { editing = LiftStyle(exerciseId = lift.exerciseId, name = "") },
            modifier = Modifier.fillMaxWidth()
        )
        if (styles.any { it.archived }) {
            TextButton(onClick = onRestore, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Bring back removed styles", style = SaiyanType.Small, color = TextMuted)
            }
        }
    }

    editing?.let { style ->
        StyleEditorSheet(
            lift = lift,
            initial = style,
            others = styles.filter { it.id != style.id },
            onSave = { onSave(it); editing = null },
            onRemove = { onRemove(style.id); editing = null },
            onDismiss = { editing = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StyleEditorSheet(
    lift: StyledLift,
    initial: LiftStyle,
    others: List<LiftStyle>,
    onSave: (LiftStyle) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(initial) }
    var cmText by remember {
        mutableStateOf((if (lift == StyledLift.SQUAT) initial.squatHipCm else initial.gripWidthCm)?.let(::formatCm).orEmpty())
    }
    var kneeText by remember { mutableStateOf(initial.kneeTravelCm?.let(::formatCm).orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }

    fun save() {
        val nameError = LiftStyle.nameError(draft.name, others)
        val value = BodyMeasurementValidator.parse(cmText)
        val range = if (lift == StyledLift.SQUAT) DEPTH_RANGE else GRIP_RANGE
        val knee = BodyMeasurementValidator.parse(kneeText)
        error = when {
            nameError != null -> nameError
            lift != StyledLift.DEADLIFT && cmText.isNotBlank() && (value == null || value !in range) ->
                "Enter a number between ${formatCm(range.start)} and ${formatCm(range.endInclusive)} cm, or leave it empty."
            lift == StyledLift.SQUAT && kneeText.isNotBlank() && (knee == null || knee !in KNEE_RANGE) ->
                "Knee travel should be between ${formatCm(KNEE_RANGE.start)} and ${formatCm(KNEE_RANGE.endInclusive)} cm, or empty."
            else -> null
        }
        if (error != null) return
        onSave(
            when (lift) {
                StyledLift.SQUAT -> draft.copy(squatHipCm = value, kneeTravelCm = knee)
                StyledLift.BENCH -> draft.copy(gripWidthCm = value)
                StyledLift.DEADLIFT -> draft
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Armor
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (initial.id == 0L) "ADD A STYLE" else "EDIT STYLE", style = SaiyanType.Title, color = TextHigh)
            when (initial.role) {
                StyleRole.COMPETITION -> Text("Used for new singles.", style = SaiyanType.Small, color = TextMuted)
                StyleRole.GYM -> Text("Used for new sets of 2 or more reps.", style = SaiyanType.Small, color = TextMuted)
                StyleRole.CUSTOM -> Unit
            }
            StyleField("Name, like ${exampleName(lift)}", draft.name, KeyboardType.Text) { draft = draft.copy(name = it); error = null }
            when (lift) {
                StyledLift.SQUAT -> {
                    Choices("Bar position", BarPosition.entries, draft.barPosition, { it.label }) { draft = draft.copy(barPosition = it) }
                    StyleField("Hip height at the bottom (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("Floor to the bony point on the side of your hip, at the bottom of this squat.", style = SaiyanType.Small, color = TextMuted)
                    StyleField("Knee travel at the bottom (cm)", kneeText, KeyboardType.Decimal) { kneeText = it; error = null }
                    Text(
                        "How far your knee joint is in front of your ankle bone, straight along the floor. Used for joint demand.",
                        style = SaiyanType.Small, color = TextMuted
                    )
                }
                StyledLift.BENCH -> {
                    Choices("Arch", BenchArch.entries, draft.arch, { it.label }) { draft = draft.copy(arch = it) }
                    StyleField("Grip width (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("Between your index fingers. The rings on a competition bar are 81 cm apart.", style = SaiyanType.Small, color = TextMuted)
                    Choices("On the chest", RepStop.entries, draft.repStop, { it.label(lift) }) { draft = draft.copy(repStop = it) }
                }
                StyledLift.DEADLIFT -> {
                    Choices("Stance", DeadliftStance.entries, draft.stance, { it.label }) { draft = draft.copy(stance = it) }
                    Choices("On the floor", RepStop.entries, draft.repStop, { it.label(lift) }) { draft = draft.copy(repStop = it) }
                }
            }
            Text(
                "Everything except the name is optional. Styles with the same settings share their bar distance and speed.",
                style = SaiyanType.Small, color = TextMuted
            )
            error?.let { Text(it, style = SaiyanType.Small, color = Danger) }
            SaiyanButton(onClick = ::save, modifier = Modifier.fillMaxWidth()) { Text("Save", style = SaiyanType.Heading) }
            if (initial.id != 0L) {
                TextButton(onClick = { confirmRemove = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Remove style", style = SaiyanType.Body, color = Danger)
                }
            }
        }
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = "Remove ${initial.name}?",
            message = "It disappears from the list. Sets that already use it keep it, and you can bring it back later." +
                if (initial.role != StyleRole.CUSTOM) " New sets won't get it by themselves anymore." else "",
            confirmLabel = "Remove",
            onConfirm = onRemove,
            onDismiss = { confirmRemove = false }
        )
    }
}

private fun exampleName(lift: StyledLift) = when (lift) {
    StyledLift.SQUAT -> "High bar"
    StyledLift.BENCH -> "Flat back"
    StyledLift.DEADLIFT -> "Touch and go"
}

/** One row of chips; tapping the selected one clears it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(title: String, options: List<T>, selected: T?, label: (T) -> String, onSelect: (T?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = SaiyanType.Small, color = TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                SaiyanChip(label(option), selected = option == selected, onClick = { onSelect(if (option == selected) null else option) })
            }
        }
    }
}

@Composable
private fun StyleField(label: String, value: String, keyboardType: KeyboardType, onChange: (String) -> Unit) {
    val accent = LocalSaiyanAccent.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label, style = SaiyanType.Small) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = SaiyanType.Body,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent, unfocusedBorderColor = Hairline,
            focusedTextColor = TextHigh, unfocusedTextColor = TextHigh,
            focusedContainerColor = ArmorRaised, unfocusedContainerColor = ArmorRaised,
            focusedLabelColor = accent, unfocusedLabelColor = TextMuted, cursorColor = accent
        )
    )
}
