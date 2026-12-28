package com.zudon.app.presentation.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BuiltInProgram
import com.zudon.app.domain.usecase.BarPathQuota
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.presentation.components.DarkPlate
import com.zudon.app.presentation.components.ExercisePicture
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.NumberWithUnit
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SectionTitle
import com.zudon.app.presentation.components.StatRow
import com.zudon.app.presentation.components.StatTile
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.isVeryBigText
import com.zudon.app.presentation.components.splitUnit
import com.zudon.app.presentation.screens.program.sizeLabel
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import com.zudon.app.util.WorkFormatter

private const val WEEKS = 12
/** From this many workouts a week's box is solid ink. */
private const val FULL_WEEK = 4
private const val LOADING = "…"
private const val NOTHING = "—"

/** Side by side with the same width and height; under each other with very big text. */
@Composable
private fun TileRow(tiles: List<@Composable (Modifier) -> Unit>) {
    if (isVeryBigText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { tiles.forEach { it(Modifier.fillMaxWidth()) } }
    else StatRow { tiles.forEach { it(Modifier.weight(1f)) } }
}

/** Streak, this week and DOTS. Null = still loading. */
@Composable
internal fun StatTiles(dashboard: DashboardStats?, week: WeekStats?, dots: Dots?, onOpenWeek: () -> Unit) {
    val (work, workUnit) = when {
        week == null -> LOADING to null
        week.workKj == null -> NOTHING to null
        else -> splitUnit(WorkFormatter.format(week.workKj, week.workEstimated))
    }
    val weekCaption = listOfNotNull(
        week?.workKj?.let { WorkFormatter.formatKwh(it) },
        week?.takeIf { it.sessions > 0 }?.let { WeightFormatter.formatVolume(it.volumeKg) }
    ).joinToString("\n").ifEmpty { null }
    TileRow(
        listOf(
            { modifier -> StatTile("Streak", dashboard?.streakWeeks?.toString() ?: LOADING, modifier, unit = "wk".takeIf { dashboard != null }) },
            { modifier -> StatTile("This week", work, modifier, caption = weekCaption, unit = workUnit, onClick = onOpenWeek) },
            { modifier -> StatTile("DOTS", if (dots == null) LOADING else dots.score?.let { "%.1f".format(it) } ?: NOTHING, modifier) },
        )
    )
}

/** Video analysis is the signature feature: its own card, not hidden in a tile. */
@Composable
internal fun ScanCard(quota: BarPathQuota, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).cutBox("scan a lift", colors.panel, colors.ink, clip = true).clickable(onClick = onClick)
    ) {
        Column(Modifier.weight(1.5f).padding(16.dp)) {
            Text("Scan a lift", style = ZudonType.Title, color = colors.ink)
            Text(
                "Record or upload a set to see bar speed, path and sticking point. " + when {
                    quota.isUnlimited -> "Unlimited with Coach."
                    quota.isExhausted -> "Monthly free limit reached."
                    else -> "${quota.usedThisMonth} of ${quota.limit} free this month."
                },
                style = ZudonType.Small, color = colors.ink
            )
        }
        DarkPlate(Modifier.weight(1f).fillMaxHeight().heightIn(min = 120.dp), speedLines = true)
    }
}

/** Bodyweight and recaps. */
@Composable
internal fun ToolTiles(bodyWeight: String, recaps: String, onBodyWeight: () -> Unit, onRecaps: () -> Unit) = TileRow(
    listOf(
        { modifier -> ToolTile(Icons.Filled.MonitorWeight, "Bodyweight", bodyWeight, onBodyWeight, modifier) },
        { modifier -> ToolTile(Icons.Filled.EmojiEvents, "Recaps", recaps, onRecaps, modifier) },
    )
)

@Composable
private fun ToolTile(icon: ImageVector, title: String, caption: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalManga.current
    Row(
        modifier.fillMaxHeight().heightIn(min = 64.dp).cutBox(title, colors.panel, colors.ink, clip = true, inkRoom = InkRoom.Tight).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = ZudonType.Body, color = colors.ink)
            Text(caption, style = ZudonType.Small, color = colors.muted)
        }
    }
}

/** Best estimated 1RM of the three lifts; one sentence when there is none yet. [lifts] null = still loading. */
@Composable
internal fun BestLifts(lifts: List<LiftStat>?) {
    if (lifts != null && lifts.any { it.bestE1RmKg > 0.0 }) {
        TileRow(lifts.map { lift -> { modifier -> LiftTile(lift, modifier) } })
    } else {
        Text(
            if (lifts == null) LOADING else "Log a squat, bench press or deadlift and your best lands here.",
            style = ZudonType.Body, color = LocalManga.current.muted
        )
    }
}

@Composable
private fun LiftTile(lift: LiftStat, modifier: Modifier) {
    val colors = LocalManga.current
    val (name, art) = when (lift.label) {
        "SQ" -> "Squat" to LiftArt(exerciseId = 1, HeroPose.SQUAT)
        "BP" -> "Bench" to LiftArt(exerciseId = 3, HeroPose.BENCH)
        else -> "Deadlift" to LiftArt(exerciseId = 2, HeroPose.DEADLIFT)
    }
    val (value, unit) = if (lift.bestE1RmKg > 0.0) splitUnit(WeightFormatter.formatOneRm(lift.bestE1RmKg)) else NOTHING to null
    Column(modifier.fillMaxHeight().cutBox(lift.label, colors.panel, colors.ink, clip = true, inkRoom = InkRoom.Tight)) {
        ExercisePicture(art, Modifier.fillMaxWidth().height(84.dp), dark = true)
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
            NumberWithUnit(value, unit, colors.ink)
            Text(name, style = ZudonType.Small, color = colors.ink)
            SparkLine(lift.spark, colors.ink, Modifier.fillMaxWidth().padding(top = 4.dp).height(16.dp))
        }
    }
}

@Composable
internal fun SparkLine(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.min()
        val maxVal = values.max()
        val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        val stepX = size.width / (values.size - 1).toFloat()
        val pts = values.mapIndexed { i, v ->
            Offset(i * stepX, size.height * (1f - ((v - minVal) / range).toFloat() * 0.8f - 0.1f))
        }
        for (i in 0 until pts.size - 1) {
            drawLine(color, pts[i], pts[i + 1], strokeWidth = 2.dp.toPx())
        }
    }
}

/** One box per week with its number of workouts, oldest first; this week has a red line under it. Two rows with big text. */
@Composable
internal fun WeekBoxes(workouts: List<Int>, modifier: Modifier = Modifier) {
    val weeks = workouts.ifEmpty { List(WEEKS) { 0 } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        weeks.withIndex().chunked(if (isBigText()) WEEKS / 2 else WEEKS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (index, count) -> WeekBox(count, isThisWeek = index == weeks.lastIndex, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun WeekBox(count: Int, isThisWeek: Boolean, modifier: Modifier) {
    val colors = LocalManga.current
    val isFull = count >= FULL_WEEK
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 38.dp).background(if (isFull) colors.ink else colors.panel).border(3.dp, colors.ink),
            contentAlignment = Alignment.Center
        ) {
            if (count > 0) {
                Text(
                    "$count", style = ZudonType.Number.copy(fontSize = ZudonType.Small.fontSize), color = if (isFull) colors.onInk else colors.ink,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Visible
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(5.dp).background(if (isThisWeek) colors.red else Color.Transparent))
    }
}

/** On the first day: two programs to begin with, and the way to the others. */
@Composable
internal fun StarterPrograms(programs: List<BuiltInProgram>, onOpen: (key: String) -> Unit, onSeeAll: () -> Unit) {
    val colors = LocalManga.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Or follow a program")
        programs.forEach { program ->
            Column(
                Modifier.fillMaxWidth().cutBox(program.key, colors.panel, colors.ink, clip = true).clickable { onOpen(program.key) }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(program.name, style = ZudonType.Title, color = colors.ink)
                Text("${program.level} · ${sizeLabel(program.weeks, program.daysPerWeek)}", style = ZudonType.Small, color = colors.muted)
            }
        }
        SecondaryButton("See all programs", onSeeAll, Modifier.fillMaxWidth())
    }
}
