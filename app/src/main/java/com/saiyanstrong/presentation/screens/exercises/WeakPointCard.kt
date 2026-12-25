package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.DemandJoint
import com.saiyanstrong.domain.usecase.JointAnswer
import com.saiyanstrong.domain.usecase.WeakPoint
import com.saiyanstrong.domain.util.StickingPattern
import com.saiyanstrong.domain.util.WeakPointFinder
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.ScouterGreen
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.WeightFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt

/** [note] = which sets are looked at, when that needs saying. */
data class WeakPointUi(val data: WeakPoint, val note: String?)

/** Where the bar slows in heavy sets, what works hardest there, and lifts worth trying. */
@Composable
internal fun WeakPointCard(ui: WeakPointUi, onOpenExercise: (Int) -> Unit) {
    val data = ui.data
    ArmorCard("weak point") {
        Text("Where it slows", style = SaiyanType.Title, color = TextHigh)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (val pattern = data.pattern) {
                is StickingPattern.Found -> FoundContent(pattern, data, onOpenExercise)
                else -> Text(notFoundText(pattern), style = SaiyanType.Body, color = TextHigh)
            }
            ui.note?.let { Text(it, style = SaiyanType.Small, color = TextMuted) }
            Text(heavyText(data.heavyFromKg), style = SaiyanType.Small, color = TextMuted)
        }
    }
}

@Composable
private fun FoundContent(found: StickingPattern.Found, data: WeakPoint, onOpenExercise: (Int) -> Unit) {
    Text(
        "${found.heightCm.roundToInt()} of ${found.romCm.roundToInt()} cm, ${(100 * found.fraction).roundToInt()}% up",
        style = SaiyanType.Number, color = ScouterGreen
    )
    Text("In ${found.matching} of your last ${found.sets} heavy filmed sets.", style = SaiyanType.Body, color = TextHigh)
    data.joint?.let { Text(jointText(it), style = SaiyanType.Body, color = TextHigh) }
    if (data.accessories.isEmpty()) return
    Text("Worth trying", style = SaiyanType.Small, color = TextMuted)
    data.accessories.forEach { accessory ->
        Column(
            Modifier.fillMaxWidth().cutBox("accessory ${accessory.id}", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
                .clickable(role = Role.Button) { onOpenExercise(accessory.id) }.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(accessory.name, style = SaiyanType.Body, color = LocalSaiyanAccent.current)
            Text(accessory.reason, style = SaiyanType.Small, color = TextMuted)
        }
    }
    Text(
        "A bar can slow for more than one reason, and no study has tested picking lifts this way. Treat these as ideas.",
        style = SaiyanType.Small, color = TextMuted
    )
}

private fun notFoundText(pattern: StickingPattern): String = when (pattern) {
    is StickingPattern.NeedsSets ->
        if (pattern.more == 1) "Film 1 more heavy set to see where the bar slows."
        else "Film ${pattern.more} more heavy sets to see where the bar slows."
    is StickingPattern.NoClearPoint -> "No clear slow point in your last ${pattern.sets} heavy filmed sets."
    is StickingPattern.Scattered ->
        "Your last ${pattern.sets} heavy filmed sets slow at different heights, so there is no pattern yet. Film more heavy sets."
    is StickingPattern.Found -> ""
}

private fun jointText(answer: JointAnswer): String = when (answer) {
    is JointAnswer.Known -> "The bar probably slows where your ${if (answer.joint == DemandJoint.HIPS) "hips" else "knees"} work hardest."
    JointAnswer.TooClose -> "≈ Hips and knees work about equally hard there."
    JointAnswer.NeedsKneeTravel -> "Hips or knees? Too close to say. Add your knee travel in Settings, Body measurements."
    JointAnswer.KneeTravelDoesNotFit -> "Hips or knees? Can't say, because your knee travel doesn't fit your other measurements."
    JointAnswer.NeedsBodyweight -> "Log your bodyweight on Home to see which joint works hardest there."
    JointAnswer.NeedsBody -> "Add your height in Settings, Body measurements, to see which joint works hardest there."
    JointAnswer.NeedsFrontView -> "The app can't work out the joints for this lift from the side."
}

private fun heavyText(heavyFromKg: Double?): String {
    val share = (100 * WeakPointFinder.HEAVY_SHARE).roundToInt()
    val from = heavyFromKg?.let { " (${WeightFormatter.format(ceil(it * 2) / 2)} or more)" }.orEmpty()
    return "Heavy = $share% of your estimated 1RM$from. Filmed in the last 90 days, not marked Path only."
}
