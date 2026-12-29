package com.zudon.app.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.GripSource
import com.zudon.app.domain.model.LoadMode
import com.zudon.app.domain.model.RomFormula
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.usecase.BarPathQuota
import com.zudon.app.domain.util.TapeRomCalculator
import com.zudon.app.presentation.components.ArmorCard
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.QuotaDialog
import com.zudon.app.presentation.components.DeleteButton
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.MangaTextField
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.screens.body.formatCm
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class RomSheet { SOURCE, MEASURE, TAPE }

/** Range of motion with its source badge. Tap = where the number comes from; Measure ROM = film or tape. */
@Composable
internal fun ExerciseRomCard(
    rom: ExerciseRom,
    onOpenSheet: (RomSheet) -> Unit,
    onOpenBodyMeasurements: () -> Unit,
    hasStyles: Boolean = false,
    /** The style this ROM belongs to; null = the lift's normal ROM. */
    styleName: String? = null,
) {
    val result = rom.result

    ArmorCard("range of motion", onClick = if (result != null) ({ onOpenSheet(RomSheet.SOURCE) }) else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (styleName == null) "Range of motion" else "Range of motion, $styleName", style = ZudonType.Title, color = LocalManga.current.ink)
                Text(
                    result?.let { (if (it.estimated) "≈ " else "") + "${formatCm(it.romCm)} cm" } ?: "—",
                    style = ZudonType.Number, color = LocalManga.current.ink
                )
            }
            if (result != null) RomSourceBadge(rom)
        }
        Spacer(Modifier.height(10.dp))
        val hint = when {
            rom.grip != null -> gripText(rom.grip)
            rom.fromNormal && result != null -> "$styleName has no measurement yet, so this is the lift's normal number."
            hasStyles && styleName == null -> "Used for sets without a style. Pick a style at the top to measure it."
            else -> null
        }
        if (hint != null) {
            Text(hint, style = ZudonType.Small, color = LocalManga.current.muted)
            Spacer(Modifier.height(10.dp))
        }
        if (result == null) {
            Text(
                "Add your height to get an estimate, or measure this lift.",
                style = ZudonType.Small, color = LocalManga.current.muted
            )
            Spacer(Modifier.height(10.dp))
        }
        val buttons = @Composable { modifier: Modifier ->
            SecondaryButton("Measure ROM", onClick = { onOpenSheet(RomSheet.MEASURE) }, modifier = modifier)
            if (result == null) SecondaryButton("Add your height", onClick = onOpenBodyMeasurements, modifier = modifier)
        }
        if (isBigText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.fillMaxWidth()) }
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
    }
}

/** The ROM sheets; they live on the screen so they open from any tab. */
@Composable
internal fun ExerciseRomSheets(
    sheet: RomSheet?,
    onSheetChange: (RomSheet?) -> Unit,
    exercise: Exercise,
    rom: ExerciseRom,
    quota: BarPathQuota,
    styleName: String?,
    onFilmSet: () -> Unit,
    onSaveTape: (Double) -> Unit,
    onRemoveTape: () -> Unit,
    onOpenCoachUpgrade: () -> Unit,
) {
    var showQuotaUpsell by rememberSaveable { mutableStateOf(false) }

    when (sheet) {
        RomSheet.SOURCE -> RomBottomSheet("Where this comes from", onDismiss = { onSheetChange(null) }) {
            SourceExplanation(rom, styleName)
            if (rom.tape != null) {
                DeleteButton("Remove tape measurement", { onRemoveTape(); onSheetChange(null) }, Modifier.fillMaxWidth())
            }
        }
        RomSheet.MEASURE -> RomBottomSheet("Measure ROM", onDismiss = { onSheetChange(null) }) {
            val filmedBy = rom.mechanics.filmedBy
            if (filmedBy != null) {
                val text = if (filmedBy.isBody) "The app follows your belt and measures each rep. Your arm is the ruler."
                else "Most accurate. The app follows the plate and measures each rep."
                MeasureOption("Film a set", text) {
                    onSheetChange(null)
                    if (quota.isExhausted) showQuotaUpsell = true else onFilmSet()
                }
            } else {
                Text(
                    "Filming needs a round plate on the bar, so this exercise is measured by tape.",
                    style = ZudonType.Small, color = LocalManga.current.muted
                )
            }
            MeasureOption("Tape method", "A broomstick, a wall and a tape measure. Takes two minutes.") {
                onSheetChange(RomSheet.TAPE)
            }
        }
        RomSheet.TAPE -> RomBottomSheet("Tape method", onDismiss = { onSheetChange(null) }) {
            TapeForm(exercise, rom) { cm -> onSaveTape(cm); onSheetChange(null) }
        }
        null -> Unit
    }

    if (showQuotaUpsell) {
        QuotaDialog(quota.limit, onUpgrade = onOpenCoachUpgrade, onDismiss = { showQuotaUpsell = false }, more = "The tape method is always free.")
    }
}

@Composable
internal fun RomSourceBadge(rom: ExerciseRom) {
    val source = rom.result?.source ?: return
    val measured = !rom.fromNormal && (source == RomSource.VIDEO || source == RomSource.TAPE)
    Text(
        when {
            rom.fromNormal -> "Normal"
            rom.grip != null -> "Grip"
            else -> source.label
        },
        style = ZudonType.Small,
        color = if (measured) LocalManga.current.ink else LocalManga.current.muted,
        modifier = Modifier.cutBox(source.label, LocalManga.current.panel, LocalManga.current.ink, 2.dp, ink = BoxInk.CLEAN).padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun SourceExplanation(rom: ExerciseRom, styleName: String?) {
    val result = rom.result ?: return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text((if (result.estimated) "≈ " else "") + "${formatCm(result.romCm)} cm", style = ZudonType.Number, color = LocalManga.current.ink)
        RomSourceBadge(rom)
    }
    val lift = StyledLift.of(rom.mechanics.id)
    val ownNumber = when {
        lift?.isGripLift == true -> "the style's grip, then "
        lift == StyledLift.OVERHEAD_PRESS -> ""
        else -> "the style's squat depth, then "
    }
    Text(sourceText(rom), style = ZudonType.Body, color = LocalManga.current.ink)
    val tape = rom.tape
    if (tape != null && result.source == RomSource.VIDEO) {
        Text(
            "You also measured ${formatCm(tape.romCm)} cm by tape on ${formatDate(tape.measuredAtMs)}. Video is used first.",
            style = ZudonType.Body, color = LocalManga.current.muted
        )
    }
    Text(
        if (styleName == null) "Order: Video, then Tape, then Body, then Default. A new number applies to all your past sets of this exercise."
        else "Order: Video, then Tape, then ${ownNumber}the lift's normal number. " +
            "A new number applies to all your past sets with this style.",
        style = ZudonType.Small, color = LocalManga.current.muted
    )
}

private fun sourceText(rom: ExerciseRom): String = when {
    rom.fromNormal -> "This style has no measurement of its own, so it uses the lift's normal number. " +
        "${if (rom.mechanics.filmedBy != null) "Film or tape" else "Tape"} it for the real one."
    rom.grip != null -> gripText(rom.grip) + ". With your arms at an angle the way is shorter. Film it, or measure it by tape, for your real number."
    rom.fromStyleDepth -> "Calculated from your body lengths and this style's hip height at the bottom."
    else -> measuredText(rom)
}

/** "From your arm length and a grip of 85 cm" */
internal fun gripText(grip: GripSource): String {
    val from = when (grip.normal) {
        RomSource.BODY -> "arm length"
        RomSource.DEFAULT -> "height"
        RomSource.TAPE, RomSource.VIDEO -> "normal distance"
    }
    return "From your $from and a grip of ${formatCm(grip.widthCm)} cm"
}

private fun measuredText(rom: ExerciseRom): String = when (rom.result?.source) {
    RomSource.VIDEO ->
        if (rom.videoCount == 1) "Measured in your last filmed set."
        else "The middle value of your last ${rom.videoCount} filmed sets."
    RomSource.TAPE -> "You measured this by tape on ${rom.tape?.let { formatDate(it.measuredAtMs) } ?: "—"}."
    RomSource.BODY -> "Calculated from your body measurements: " + when (rom.mechanics.romFormula) {
        RomFormula.KNUCKLE_MINUS_PLATE -> "your knuckle height minus the height of the bar on the floor."
        RomFormula.CALF ->
            if (rom.result?.estimated == true) "an estimate from the length of your foot. Measure your calf range for your real number."
            else "your calf range."
        RomFormula.CURL -> "your curl range."
        RomFormula.SQUAT -> "your body lengths and your squat depth. If you haven't measured your depth, it assumes thighs level at the bottom."
        RomFormula.SQUAT_LEVEL -> "your thigh, shin and torso length, with your thighs about level at the bottom."
        RomFormula.LUNGE -> "the length of your thigh, with your front thigh level at the bottom."
        RomFormula.HINGE -> "the length of your torso, tipping forward until it's almost level."
        RomFormula.ARM_LENGTH -> "the length of your arm."
        RomFormula.DIP -> "the length of your upper arm, going down until it's level."
        null -> "your own lengths."
    }
    RomSource.DEFAULT -> "A rough estimate from your height. Measure this lift to get your real number."
    null -> ""
}

@Composable
private fun MeasureOption(title: String, text: String, onClick: () -> Unit) {
    ArmorCard(title, onClick = onClick) {
        Text(title, style = ZudonType.Heading, color = LocalManga.current.ink)
        Text(text, style = ZudonType.Body, color = LocalManga.current.muted)
    }
}

@Composable
private fun TapeForm(exercise: Exercise, rom: ExerciseRom, onSave: (Double) -> Unit) {
    var start by rememberSaveable { mutableStateOf("") }
    var end by rememberSaveable { mutableStateOf("") }
    val romCm = TapeRomCalculator.romCm(start, end)

    Text(exercise.name, style = ZudonType.Heading, color = LocalManga.current.ink)
    Text(
        "Only the difference in height counts. If the weight moves in a curve, ignore the curve.",
        style = ZudonType.Body, color = LocalManga.current.muted
    )
    tapeSteps(exercise.category, rom.mechanics).forEachIndexed { index, step ->
        Text("${index + 1}. $step", style = ZudonType.Body, color = LocalManga.current.ink)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HeightField("Start height (cm)", start, ImeAction.Next, Modifier.weight(1f)) { start = it }
        HeightField("End height (cm)", end, ImeAction.Done, Modifier.weight(1f)) { end = it }
    }
    when {
        romCm != null -> Text("ROM: ${formatCm(romCm)} cm", style = ZudonType.Number, color = LocalManga.current.ink)
        start.isNotBlank() && end.isNotBlank() -> Text(
            "! Check the two heights. They should be ${formatCm(TapeRomCalculator.MIN_CM)} to " +
                "${formatCm(TapeRomCalculator.MAX_CM)} cm apart.",
            style = ZudonType.Small, color = LocalManga.current.redText
        )
    }
    MangaButton("Save", { romCm?.let(onSave) }, Modifier.fillMaxWidth(), enabled = romCm != null)
}

/** What to hold and mark. Bodyweight lifts move the lifter, cables and machines a weight stack. */
private fun tapeSteps(category: ExerciseCategory, mechanics: ExerciseMechanics): List<String> {
    if (mechanics.stack) return listOf(
        "On a cable or machine, measure the weight stack, not your hands.",
        "Set a light weight and get into the start position. Have someone measure from the floor to the top plate that moves.",
        "Do the rep and hold the end position. Measure the same plate again."
    )
    if (mechanics.loadMode == LoadMode.BODYWEIGHT_PLUS) return listOf(
        "Set up next to a wall, or have someone hold a tape measure beside you.",
        "Pick one point that moves with you: the top of your head for pull-ups, your shoulder for dips and push-ups.",
        "Take the bottom position and measure from the floor to that point.",
        "Take the top position and measure the same point again."
    )
    val (startPose, endPose) = when (category) {
        ExerciseCategory.SQUAT -> "your usual bottom position" to "standing tall"
        ExerciseCategory.HINGE -> "your start position, at the height the weight starts from" to "the locked-out top position"
        ExerciseCategory.PUSH -> "the bottom of the lift" to "the top, arms straight or fully finished"
        ExerciseCategory.PULL -> "the start, arms long" to "the end of the pull"
    }
    return listOf(
        "Hold a broomstick the way you hold the weight, with one end touching a wall.",
        "Get into $startPose. Mark where the stick touches the wall.",
        "Move to $endPose. Mark the wall again.",
        "Measure both marks from the floor."
    )
}

@Composable
private fun HeightField(label: String, value: String, imeAction: ImeAction, modifier: Modifier, onChange: (String) -> Unit) {
    MangaTextField(
        value = value, onValueChange = onChange, modifier = modifier, label = label, textStyle = ZudonType.MovingNumber,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RomBottomSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    MangaSheet(title, onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title.uppercase(), style = ZudonType.Title, color = LocalManga.current.ink)
            content()
        }
    }
}

private fun formatDate(ms: Long): String = SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(ms))

@ScreenPreviews
@Composable
private fun ExerciseRomPreview() = ZudonTheme {
    val measured = ExerciseRom(ExerciseMechanics(1, "Squat"), RomResult(58.5, RomSource.VIDEO, estimated = false), tape = null, videoCount = 3)
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExerciseRomCard(measured, {}, {}, hasStyles = true)
        ExerciseRomCard(measured.copy(fromNormal = true), {}, {}, styleName = "Competition with a long pause")
        ExerciseRomCard(
            ExerciseRom(ExerciseMechanics(72, "Pull-Up"), RomResult(55.8, RomSource.BODY, estimated = true), null, 0, grip = GripSource(85.0, RomSource.BODY)),
            {}, {}, hasStyles = true, styleName = "Wide"
        )
        ExerciseRomCard(measured.copy(result = null), {}, {})
    }
}
