package com.zudon.app.presentation.screens.template

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextAlign
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.DeleteButton
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.zudon.app.presentation.components.MangaSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateSet
import com.zudon.app.presentation.components.ArmorTextField
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.SetTypeChips
import com.zudon.app.presentation.components.toNumberOrNull
import com.zudon.app.presentation.screens.workout.fmtKg
import com.zudon.app.presentation.screens.workout.formatRestLabel
import com.zudon.app.presentation.theme.ZudonType

private val RPE_CHOICES = (12..20).map { it / 2f }
private const val DEFAULT_REST_SEC = 120

/** What the user typed for one set; [toTarget] is null while something is missing or out of range. */
@Serializable
internal data class SetTargetInput(
    val setType: SetType,
    val repsMin: String,
    val repsMax: String,
    val isAmrap: Boolean,
    val loadMode: TargetLoad,
    val kg: String,
    val percent: String,
    val rpe: Float,
    val restSec: Int?
) {
    fun toTarget(): TemplateSet? {
        val low = repsMin.trim().toIntOrNull()?.takeIf { it in 1..100 } ?: return null
        val high = if (isAmrap || repsMax.isBlank()) low else repsMax.trim().toIntOrNull()?.takeIf { it in low..100 } ?: return null
        val targetKg = if (loadMode == TargetLoad.KG) kg.toNumberOrNull()?.takeIf { it in 0.0..1000.0 } ?: return null else null
        val isPercent = loadMode == TargetLoad.PERCENT || loadMode == TargetLoad.TOP_SET_PERCENT
        val targetPercent = if (isPercent) percent.toNumberOrNull()?.takeIf { it in 1.0..150.0 } ?: return null else null
        return TemplateSet(setType, low, high, isAmrap, loadMode, targetKg, targetPercent, rpe.takeIf { loadMode == TargetLoad.RPE }, restSec)
    }

    companion object {
        fun of(set: TemplateSet) = SetTargetInput(
            set.setType, "${set.repsMin}", if (set.repsMax > set.repsMin) "${set.repsMax}" else "", set.isAmrap, set.loadMode,
            set.targetKg?.typed().orEmpty(), set.targetPercent?.typed().orEmpty(), set.targetRpe ?: 8f, set.restSec
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SetTargetSheet(
    initial: TemplateSet,
    exerciseName: String,
    /** Another set of this exercise is marked as top set. */
    hasOtherTopSet: Boolean,
    /** What a % or an RPE means in kg: "About 172.5 kg from your max of 200 kg". */
    meaningOf: (TemplateSet) -> String?,
    onSave: (TemplateSet) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var input by rememberSaveable(stateSaver = SetTargetInputSaver) { mutableStateOf(SetTargetInput.of(initial)) }
    val isBig = isBigText()
    val target = input.toTarget()
    MangaSheet("set target", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true), isClean = true) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(exerciseName, style = ZudonType.Title, color = LocalManga.current.ink)
            SetTypeChips(input.setType, { input = input.copy(setType = it) })

            Label("Reps")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArmorTextField(input.repsMin, { input = input.copy(repsMin = it) }, "Reps", Modifier.weight(1f), KeyboardType.Number)
                if (!input.isAmrap) {
                    ArmorTextField(input.repsMax, { input = input.copy(repsMax = it) }, "To (optional)", Modifier.weight(1f), KeyboardType.Number)
                }
                if (!isBig) OrMoreChip(input.isAmrap) { input = input.copy(isAmrap = it) }
            }
            if (isBig) OrMoreChip(input.isAmrap) { input = input.copy(isAmrap = it) }

            Label("Weight")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetLoad.entries.forEach { mode -> ZudonChip(mode.label(), input.loadMode == mode, { input = input.copy(loadMode = mode) }) }
            }
            when (input.loadMode) {
                TargetLoad.NONE -> Hint("The row starts with last time's weight.")
                TargetLoad.KG -> ArmorTextField(input.kg, { input = input.copy(kg = it) }, "kg", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                TargetLoad.PERCENT -> ArmorTextField(input.percent, { input = input.copy(percent = it) }, "% of max", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                TargetLoad.TOP_SET_PERCENT -> {
                    ArmorTextField(input.percent, { input = input.copy(percent = it) }, "% of top set", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                    if (!hasOtherTopSet) Hint("Mark another set of this exercise as Top set, so there is a weight to work from.")
                }
                TargetLoad.RPE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RPE_CHOICES.forEach { rpe -> ZudonChip(rpe.toDouble().fmtKg(), input.rpe == rpe, { input = input.copy(rpe = rpe) }) }
                }
            }

            target?.let(meaningOf)?.let {
                Text(
                    it, style = ZudonType.Body, color = LocalManga.current.ink,
                    modifier = Modifier.cutBox("set meaning", LocalManga.current.panel, LocalManga.current.ink, 2.dp, ink = BoxInk.CLEAN).padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            Label("Rest after this set")
            val rest = input.restSec
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallButton("−15 s", { input = input.copy(restSec = ((rest ?: DEFAULT_REST_SEC) - 15).coerceAtLeast(10)) }, Modifier.weight(1f))
                Text(
                    rest?.let(::formatRestLabel) ?: "Default", style = ZudonType.Heading, color = LocalManga.current.ink,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                SmallButton("+15 s", { input = input.copy(restSec = ((rest ?: DEFAULT_REST_SEC) + 15).coerceAtMost(600)) }, Modifier.weight(1f))
            }
            if (rest != null) SmallButton("Use default", { input = input.copy(restSec = null) }, Modifier.fillMaxWidth())

            MangaButton("Done", { target?.let(onSave) }, Modifier.fillMaxWidth().padding(top = 6.dp), enabled = target != null)
            DeleteButton("Delete set", onDelete, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun OrMoreChip(isOn: Boolean, onChange: (Boolean) -> Unit) = ZudonChip("Or more", isOn, { onChange(!isOn) })

private val SetTargetInputSaver = Saver<SetTargetInput, String>(save = { Json.encodeToString(it) }, restore = { Json.decodeFromString<SetTargetInput>(it) })

/** As the user would type it, with every decimal: 100, 101.25. */
internal fun Double.typed(): String = if (this == toLong().toDouble()) "${toLong()}" else "$this"

private fun TargetLoad.label(): String = when (this) {
    TargetLoad.NONE -> "None"
    TargetLoad.KG -> "kg"
    TargetLoad.PERCENT -> "% of max"
    TargetLoad.RPE -> "RPE"
    TargetLoad.TOP_SET_PERCENT -> "% of top set"
}

@Composable
private fun Label(text: String) = Text(text, style = ZudonType.Heading, color = LocalManga.current.ink)

@Composable
private fun Hint(text: String) = Text(text, style = ZudonType.Small, color = LocalManga.current.muted)
