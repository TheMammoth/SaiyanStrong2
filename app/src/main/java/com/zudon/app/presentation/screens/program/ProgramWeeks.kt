package com.zudon.app.presentation.screens.program

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.ExercisePicture
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.theme.AlwaysNight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.domain.util.ProgramDayState
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnInk
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** More boxes than this go under the name of the week. */
private const val MAX_DAYS_BESIDE = 5

/** One day in the line of its week. [isEmpty] = nothing planned, drawn with a dashed line. */
internal data class DayBox(val day: Int, val state: ProgramDayState = ProgramDayState.OPEN, val isEmpty: Boolean = false)

/** A line of the contents: the week and a box per day. Only the whole line can be tapped, the boxes are too small for that. */
@Composable
internal fun WeekLine(week: Int, days: List<DayBox>, isCurrent: Boolean, isOpen: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val page = LocalManga.current
    val spoken = weekDescription(week, days)
    Box(
        modifier.fillMaxWidth().cutBox("week $week", if (isCurrent) page.ink else page.panel, page.ink, clip = true, inkRoom = InkRoom.InList)
            .clickable(onClickLabel = if (isOpen) "Close" else "Open", role = Role.Button, onClick = onTap)
            .semantics { contentDescription = spoken; stateDescription = if (isOpen) "Open" else "Closed" }
    ) {
        val content = @Composable {
            Column(
                Modifier.fillMaxWidth().clearAndSetSemantics {}.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
            ) {
                val isBeside = days.size <= MAX_DAYS_BESIDE && !isBigText()
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitText("Week $week", ZudonType.Title.copy(fontSize = 18.sp), LocalManga.current.ink, Modifier.weight(1f))
                    if (isBeside) days.forEach { DayBoxView(week, it, Modifier.width(34.dp)) }
                    Icon(
                        if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null,
                        tint = LocalManga.current.ink
                    )
                }
                if (!isBeside) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    days.forEach { DayBoxView(week, it, Modifier.weight(1f, fill = false).width(52.dp)) }
                }
            }
        }
        if (isCurrent) OnInk(content) else content()
    }
}

@Composable
private fun DayBoxView(week: Int, box: DayBox, modifier: Modifier) {
    val colors = LocalManga.current
    val fill = when (box.state) {
        ProgramDayState.DONE -> colors.ink
        ProgramDayState.TODAY -> colors.red
        ProgramDayState.SKIPPED, ProgramDayState.OPEN -> colors.panel
    }
    Box(
        modifier.heightIn(min = 36.dp)
            .cutBox("week $week day ${box.day}", fill, colors.ink, 2.dp, dashed = box.isEmpty && box.state == ProgramDayState.OPEN, ink = BoxInk.CLEAN)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        val number = ZudonType.Number.copy(fontSize = 16.sp, lineHeight = 22.sp)
        when (box.state) {
            ProgramDayState.DONE -> Icon(Icons.Default.Check, contentDescription = null, tint = colors.onInk, modifier = Modifier.size(22.dp))
            ProgramDayState.SKIPPED -> FitText("–", number, colors.ink, centered = true)
            ProgramDayState.TODAY -> FitText("${box.day}", number, colors.onRed, centered = true)
            ProgramDayState.OPEN -> FitText("${box.day}", number, colors.ink, centered = true)
        }
    }
}

/** The number of weeks on a dark tile. */
@Composable
internal fun WeeksTile(weeks: Int, modifier: Modifier) = AlwaysNight {
    Box(modifier.background(LocalManga.current.paper).padding(8.dp), contentAlignment = Alignment.Center) {
        FitText("$weeks", ZudonType.Display, LocalManga.current.ink, centered = true)
    }
}

/** A line inside a panel: the small dark picture of an exercise with text next to it. */
@Composable
internal fun PictureLine(exerciseId: Int, seed: String, modifier: Modifier = Modifier, text: @Composable ColumnScope.() -> Unit) = Row(
    modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
) {
    val colors = LocalManga.current
    ExercisePicture(
        LiftArt(exerciseId, HeroPose.PLATE),
        Modifier.size(56.dp, 50.dp).cutBox("$seed picture", colors.panel, colors.ink, 2.dp, clip = true, ink = BoxInk.CLEAN), dark = true
    )
    Column(Modifier.weight(1f), content = text)
}

/** "Week 3, 4 days. Done: 1. Skipped: 2. Today: day 3" */
private fun weekDescription(week: Int, days: List<DayBox>): String {
    fun daysIn(state: ProgramDayState) = days.filter { it.state == state }.joinToString(", ") { "${it.day}" }.ifEmpty { null }
    return listOfNotNull(
        "Week $week, " + if (days.size == 1) "1 day" else "${days.size} days",
        daysIn(ProgramDayState.DONE)?.let { "Done: $it" },
        daysIn(ProgramDayState.SKIPPED)?.let { "Skipped: $it" },
        daysIn(ProgramDayState.TODAY)?.let { "Today: day $it" }
    ).joinToString(". ")
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Preview(name = "Narrow", widthDp = 320)
@Composable
private fun WeekLinePreview() = ZudonTheme {
    val states = listOf(ProgramDayState.DONE, ProgramDayState.SKIPPED, ProgramDayState.TODAY) + List(4) { ProgramDayState.OPEN }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WeekLine(1, listOf(DayBox(1)), isCurrent = false, isOpen = false, onTap = {})
        WeekLine(3, states.take(5).mapIndexed { i, state -> DayBox(i + 1, state) }, isCurrent = true, isOpen = true, onTap = {})
        WeekLine(51, states.mapIndexed { i, state -> DayBox(i + 1, state) }, isCurrent = true, isOpen = false, onTap = {})
        WeekLine(52, List(7) { DayBox(it + 1, isEmpty = it > 4) }, isCurrent = false, isOpen = false, onTap = {})
    }
}
