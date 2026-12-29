package com.zudon.app.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BarPosition
import com.zudon.app.domain.model.BenchArch
import com.zudon.app.domain.model.DeadliftStance
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.RepStop
import com.zudon.app.domain.model.StyleRole
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.util.BodyField
import com.zudon.app.domain.util.BodyMeasurementValidator
import com.zudon.app.presentation.components.ArmorCard
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.DeleteButton
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.MangaTextField
import com.zudon.app.presentation.components.RowLine
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.label
import com.zudon.app.presentation.components.summary
import com.zudon.app.presentation.screens.body.formatCm
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

private val DEPTH_RANGE = 15.0..85.0
private val GRIP_RANGE = 30.0..100.0
/** Pull-ups, chin-ups and dips. */
private val WIDE_GRIP_RANGE = 20.0..120.0
private val PRESS_GRIP_RANGE = 30.0..120.0
private val STANCE_RANGE = 10.0..150.0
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

    ArmorCard("styles") {
        Text("Styles", style = ZudonType.Title, color = LocalManga.current.ink)
        Text(
            if (lift.isGripLift) "The same lift with another grip. New sets get Normal. Tap the style on a set to change it. " +
                "A wide grip makes the way shorter, so it's less work."
            else if (lift.startsWithNormal) "The same lift done another way. New sets get Normal. Tap the style on a set to change it."
            else "The same lift done another way. New singles get Competition, sets of 2 or more get Gym. Tap the style on a set to change it. " +
                "Pick a style at the top of the screen to measure its range of motion.",
            style = ZudonType.Small, color = LocalManga.current.muted
        )
        Spacer(Modifier.height(8.dp))
        active.forEachIndexed { index, style ->
            if (index > 0) RowLine()
            ValueRow(
                style.name, null, hint = style.summary() ?: "Tap to set it up", onClick = { editing = style },
                end = { Icon(Icons.Filled.Edit, contentDescription = "Edit ${style.name}", tint = LocalManga.current.ink) }
            )
        }
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            "Add a style", onClick = { editing = LiftStyle(exerciseId = lift.exerciseId, name = "") },
            modifier = Modifier.fillMaxWidth()
        )
        if (styles.any { it.archived }) {
            SmallButton("Bring back removed styles", onRestore, Modifier.fillMaxWidth().padding(top = 8.dp))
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
    var stanceText by remember { mutableStateOf(initial.stanceWidthCm?.let(::formatCm).orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }

    fun save() {
        val nameError = LiftStyle.nameError(draft.name, others)
        val value = BodyMeasurementValidator.parse(cmText)
        val range = when {
            lift == StyledLift.SQUAT -> DEPTH_RANGE
            lift.isGripLift -> WIDE_GRIP_RANGE
            lift == StyledLift.OVERHEAD_PRESS -> PRESS_GRIP_RANGE
            else -> GRIP_RANGE
        }
        val knee = BodyMeasurementValidator.parse(kneeText)
        val stanceWidth = BodyMeasurementValidator.parse(stanceText)
        error = when {
            nameError != null -> nameError
            lift != StyledLift.DEADLIFT && cmText.isNotBlank() && (value == null || value !in range) ->
                "Enter a number between ${formatCm(range.start)} and ${formatCm(range.endInclusive)} cm, or leave it empty."
            lift == StyledLift.SQUAT && kneeText.isNotBlank() && (knee == null || knee !in KNEE_RANGE) ->
                "Knee travel should be between ${formatCm(KNEE_RANGE.start)} and ${formatCm(KNEE_RANGE.endInclusive)} cm, or empty."
            stanceText.isNotBlank() && (stanceWidth == null || stanceWidth !in STANCE_RANGE) ->
                "Stance width should be between ${formatCm(STANCE_RANGE.start)} and ${formatCm(STANCE_RANGE.endInclusive)} cm, or empty."
            else -> null
        }
        if (error != null) return
        onSave(
            when (lift) {
                StyledLift.SQUAT -> draft.copy(squatHipCm = value, kneeTravelCm = knee, stanceWidthCm = stanceWidth)
                StyledLift.DEADLIFT -> draft.copy(stanceWidthCm = stanceWidth)
                StyledLift.BENCH, StyledLift.OVERHEAD_PRESS,
                StyledLift.PULL_UP, StyledLift.CHIN_UP, StyledLift.DIPS_CHEST, StyledLift.DIPS_TRICEPS ->
                    draft.copy(gripWidthCm = value)
            }
        )
    }

    MangaSheet("style sheet", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (initial.id == 0L) "ADD A STYLE" else "EDIT STYLE", style = ZudonType.Title, color = LocalManga.current.ink)
            when (initial.role) {
                StyleRole.COMPETITION -> Text("Used for new singles.", style = ZudonType.Small, color = LocalManga.current.muted)
                StyleRole.GYM -> Text(
                    if (lift.startsWithNormal) "Used for new sets." else "Used for new sets of 2 or more reps.",
                    style = ZudonType.Small, color = LocalManga.current.muted
                )
                StyleRole.CUSTOM -> Unit
            }
            StyleField("Name, like ${exampleName(lift)}", draft.name, KeyboardType.Text) { draft = draft.copy(name = it); error = null }
            when (lift) {
                StyledLift.SQUAT -> {
                    Choices("Bar position", BarPosition.entries, draft.barPosition, { it.label }) { draft = draft.copy(barPosition = it) }
                    StyleField("Hip height at the bottom (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("Floor to the bony point on the side of your hip, at the bottom of this squat.", style = ZudonType.Small, color = LocalManga.current.muted)
                    StyleField("Knee travel at the bottom (cm)", kneeText, KeyboardType.Decimal) { kneeText = it; error = null }
                    Text(
                        "How far your knee joint is in front of your ankle bone, straight along the floor. Used for joint demand.",
                        style = ZudonType.Small, color = LocalManga.current.muted
                    )
                    StanceField(stanceText) { stanceText = it; error = null }
                }
                StyledLift.BENCH -> {
                    Choices("Arch", BenchArch.entries, draft.arch, { it.label }) { draft = draft.copy(arch = it) }
                    StyleField("Grip width (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("Between your index fingers. The rings on a competition bar are 81 cm apart.", style = ZudonType.Small, color = LocalManga.current.muted)
                    Choices("On the chest", RepStop.entries, draft.repStop, { it.label(lift) }) { draft = draft.copy(repStop = it) }
                }
                StyledLift.DEADLIFT -> {
                    Choices("Stance", DeadliftStance.entries, draft.stance, { it.label }) { draft = draft.copy(stance = it) }
                    StanceField(stanceText) { stanceText = it; error = null }
                    Choices("On the floor", RepStop.entries, draft.repStop, { it.label(lift) }) { draft = draft.copy(repStop = it) }
                }
                StyledLift.OVERHEAD_PRESS -> {
                    StyleField("Grip width (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("Between your index fingers.", style = ZudonType.Small, color = LocalManga.current.muted)
                }
                StyledLift.PULL_UP, StyledLift.CHIN_UP -> {
                    StyleField("Grip width (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("From the middle of one hand to the middle of the other.", style = ZudonType.Small, color = LocalManga.current.muted)
                }
                StyledLift.DIPS_CHEST, StyledLift.DIPS_TRICEPS -> {
                    StyleField("Width of the bars (cm)", cmText, KeyboardType.Decimal) { cmText = it; error = null }
                    Text("From the middle of one bar to the middle of the other.", style = ZudonType.Small, color = LocalManga.current.muted)
                }
            }
            Text(
                if (lift.isGripLift) "The width is optional. Styles with the same width share their tape measurement."
                else "Everything except the name is optional. Styles with the same settings share their bar distance and speed.",
                style = ZudonType.Small, color = LocalManga.current.muted
            )
            error?.let { Text("! $it", style = ZudonType.Small, color = LocalManga.current.redText) }
            MangaButton("Save", ::save, Modifier.fillMaxWidth())
            if (initial.id != 0L) DeleteButton("Remove style", { confirmRemove = true }, Modifier.fillMaxWidth())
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
    StyledLift.OVERHEAD_PRESS -> "Wide"
    StyledLift.PULL_UP, StyledLift.CHIN_UP, StyledLift.DIPS_CHEST, StyledLift.DIPS_TRICEPS -> "Extra wide"
}

/** For squat and deadlift. */
@Composable
private fun StanceField(value: String, onChange: (String) -> Unit) {
    StyleField("Stance width (cm)", value, KeyboardType.Decimal, onChange)
    Text("From the middle of one heel to the middle of the other.", style = ZudonType.Small, color = LocalManga.current.muted)
}

/** One row of chips; tapping the selected one clears it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(title: String, options: List<T>, selected: T?, label: (T) -> String, onSelect: (T?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = ZudonType.Small, color = LocalManga.current.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                ZudonChip(label(option), selected = option == selected, onClick = { onSelect(if (option == selected) null else option) })
            }
        }
    }
}

@Composable
private fun StyleField(label: String, value: String, keyboardType: KeyboardType, onChange: (String) -> Unit) {
    MangaTextField(
        value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(), label = label,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
    )
}

@ScreenPreviews
@Composable
private fun LiftStylePreview() = ZudonTheme {
    val styles = listOf(
        LiftStyle(id = 1, exerciseId = 1, name = "Competition", barPosition = BarPosition.entries.first()),
        LiftStyle(id = 2, exerciseId = 1, name = "High bar with a very long pause at the bottom"),
        LiftStyle(id = 3, exerciseId = 1, name = "Old", archived = true)
    )
    val grips = listOf(
        LiftStyle(id = 721, exerciseId = 72, name = "Normal", role = StyleRole.GYM, gripWidthCm = 60.0),
        LiftStyle(id = 723, exerciseId = 72, name = "Wide", gripWidthCm = 85.0)
    )
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LiftStyleCard(StyledLift.SQUAT, styles, {}, {}, {})
        LiftStyleCard(StyledLift.PULL_UP, grips, {}, {}, {})
    }
}
