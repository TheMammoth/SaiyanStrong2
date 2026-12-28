package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.REASON_PHONE_MOVED
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.SectionTitle
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnInk
import com.zudon.app.presentation.theme.ZudonType

/** "Rep 2, your best rep" or "Rep 3". */
internal fun repTitle(index: Int, bestIndex: Int): String = if (index == bestIndex) "Rep $index, your best rep" else "Rep $index"

/** The best rep against the last one, and the user's limit for this lift. */
@Composable
internal fun SpeedLossPanel(loss: Double?, level: ConfidenceLevel, limitPct: Int, onChangeLimit: (Int) -> Unit) = MangaPanel("speed loss") {
    val colors = LocalManga.current
    if (level == ConfidenceLevel.RED || loss == null) {
        Text("Speed loss: —", style = ZudonType.Title, color = colors.ink)
        if (level == ConfidenceLevel.RED) Text(REASON_PHONE_MOVED, style = ZudonType.Small, color = colors.muted)
    } else {
        Text(
            "%.0f%%".format(loss * 100) + if (level == ConfidenceLevel.AMBER) " est." else "", style = ZudonType.Display, color = colors.ink
        )
        Text("speed loss, best to last rep", style = ZudonType.Body, color = colors.ink)
    }
    Text("Your limit for this lift is $limitPct%.", style = ZudonType.Body, color = colors.ink, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallButton("−5%", { onChangeLimit(-5) }, Modifier.weight(1f))
        SmallButton("+5%", { onChangeLimit(5) }, Modifier.weight(1f))
    }
    if (level != ConfidenceLevel.RED) Text(
        "Speed loss within a set is the most reliable number: same video, same scale.", style = ZudonType.Small, color = colors.muted
    )
}

/** One row per rep. A tap shows that rep's numbers, ▶ plays it ([onPlay] null = there is no video). */
@Composable
internal fun RepRows(reps: List<RepResult>, shownIndex: Int, level: ConfidenceLevel, onSelect: (RepResult) -> Unit, onPlay: ((RepResult) -> Unit)?) {
    val colors = LocalManga.current
    val hidden = level == ConfidenceLevel.RED
    val fastest = reps.maxOf { it.analysis.meanConcentricVelocityMs }.coerceAtLeast(0.01)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(if (level == ConfidenceLevel.AMBER) "Each rep, est." else "Each rep")
        if (hidden) Text(REASON_PHONE_MOVED, style = ZudonType.Small, color = colors.ink)
        reps.forEach { rep ->
            val isShown = rep.index == shownIndex
            Box(
                Modifier.fillMaxWidth().cutBox("rep ${rep.index}", if (isShown) colors.ink else colors.panel, colors.ink, ink = BoxInk.CLEAN)
                    .selectable(isShown, role = Role.RadioButton) { onSelect(rep) }
            ) {
                val share = if (hidden) null else (rep.analysis.meanConcentricVelocityMs / fastest).toFloat()
                val content: @Composable () -> Unit = { RepRow(rep, hidden, share, onPlay?.let { play -> { play(rep) } }) }
                if (isShown) OnInk(content) else content()
            }
        }
        Text(
            if (onPlay != null) "Tap a rep to see its numbers, ▶ plays it." else "Tap a rep to see its numbers.",
            style = ZudonType.Small, color = colors.muted
        )
    }
}

@Composable
private fun RepRow(rep: RepResult, hidden: Boolean, share: Float?, onPlay: (() -> Unit)?) {
    val colors = LocalManga.current
    val name = "Rep ${rep.index}"
    val average = if (hidden) "—" else "${formatSpeed(rep.analysis.meanConcentricVelocityMs)} m/s"
    val rom = if (hidden) "—" else "%.0f cm".format(rep.analysis.rangeOfMotionCm)
    val peak = if (hidden) "—" else "about ${formatSpeed(rep.analysis.peakVelocityMs)} m/s"
    val down = rep.analysis.metrics?.takeIf { !hidden }?.eccentricDurationMs?.let(::loweringTime) ?: "—"
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).padding(vertical = 12.dp).padding(end = if (onPlay == null) 14.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (isBigText()) {
                Text(name, style = ZudonType.Body, color = colors.ink)
                Text("$average, $rom", style = ZudonType.Heading, color = colors.ink)
                SpeedBar(share, Modifier.fillMaxWidth())
            } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = ZudonType.Body, color = colors.ink)
                Text(average, style = ZudonType.Heading, color = colors.ink)
                SpeedBar(share, Modifier.weight(1f))
                Text(rom, style = ZudonType.Body, color = colors.ink)
            }
            Text("Peak $peak, down $down", style = ZudonType.Small, color = colors.ink)
        }
        if (onPlay != null) IconButton(onClick = onPlay) { Icon(Icons.Filled.PlayArrow, contentDescription = "Play rep ${rep.index}", tint = colors.ink) }
    }
}

/** How fast against the fastest rep, 0 to 1; null = nothing to show. */
@Composable
private fun SpeedBar(share: Float?, modifier: Modifier) {
    val ink = LocalManga.current.ink
    Box(modifier.height(14.dp).then(if (share != null) Modifier.border(2.dp, ink) else Modifier)) {
        if (share != null) Box(Modifier.fillMaxWidth(share.coerceIn(0f, 1f)).fillMaxHeight().background(ink))
    }
}
