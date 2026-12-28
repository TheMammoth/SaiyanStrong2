package com.zudon.app.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.Accessory
import com.zudon.app.domain.model.DemandJoint
import com.zudon.app.domain.usecase.JointAnswer
import com.zudon.app.domain.usecase.WeakPoint
import com.zudon.app.domain.util.StickingPattern
import com.zudon.app.domain.util.WeakPointFinder
import com.zudon.app.presentation.components.ArmorCard
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt

/** [note] = which sets are looked at, when that needs saying. */
data class WeakPointUi(val data: WeakPoint, val note: String?)

/** Where the bar slows in heavy sets, what works hardest there, and lifts worth trying. */
@Composable
internal fun WeakPointCard(ui: WeakPointUi, onOpenExercise: (Int) -> Unit) {
    val data = ui.data
    ArmorCard("weak point") {
        Text("Where it slows", style = ZudonType.Title, color = LocalManga.current.ink)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (val pattern = data.pattern) {
                is StickingPattern.Found -> FoundContent(pattern, data, onOpenExercise)
                else -> Text(notFoundText(pattern), style = ZudonType.Body, color = LocalManga.current.ink)
            }
            ui.note?.let { Text(it, style = ZudonType.Small, color = LocalManga.current.muted) }
            Text(heavyText(data.heavyFromKg), style = ZudonType.Small, color = LocalManga.current.muted)
        }
    }
}

@Composable
private fun FoundContent(found: StickingPattern.Found, data: WeakPoint, onOpenExercise: (Int) -> Unit) {
    Text(
        "${found.heightCm.roundToInt()} of ${found.romCm.roundToInt()} cm, ${(100 * found.fraction).roundToInt()}% up",
        style = ZudonType.Number, color = LocalManga.current.ink
    )
    Text("In ${found.matching} of your last ${found.sets} heavy filmed sets.", style = ZudonType.Body, color = LocalManga.current.ink)
    data.joint?.let { Text(jointText(it), style = ZudonType.Body, color = LocalManga.current.ink) }
    if (data.accessories.isEmpty()) return
    Text("Worth trying", style = ZudonType.Small, color = LocalManga.current.muted)
    data.accessories.forEach { accessory ->
        Column(
            Modifier.fillMaxWidth().cutBox("accessory ${accessory.id}", LocalManga.current.panel, LocalManga.current.ink, 2.dp, inkRoom = InkRoom.InList)
                .clickable(role = Role.Button) { onOpenExercise(accessory.id) }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(accessory.name, style = ZudonType.Body, color = LocalManga.current.ink)
            Text(accessory.reason, style = ZudonType.Small, color = LocalManga.current.muted)
        }
    }
    Text(
        "A bar can slow for more than one reason, and no study has tested picking lifts this way. Treat these as ideas.",
        style = ZudonType.Small, color = LocalManga.current.muted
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

@ScreenPreviews
@Composable
private fun WeakPointPreview() = ZudonTheme {
    val found = WeakPoint(
        StickingPattern.Found(fraction = 0.35, romCm = 58.0, massKg = 180.0, matching = 3, sets = 4), heavyFromKg = 178.0, joint = JointAnswer.TooClose,
        accessories = listOf(Accessory(1, "Close-grip bench press with a three second pause", "More work at the height where you slow down."))
    )
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WeakPointCard(WeakPointUi(found, note = null)) {}
        WeakPointCard(WeakPointUi(WeakPoint(StickingPattern.NeedsSets(1), heavyFromKg = null), note = "Only sets with this style.")) {}
    }
}
