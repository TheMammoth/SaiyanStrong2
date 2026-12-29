package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zudon.app.domain.util.SetNumber
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

private const val MIN_REST = 10
private const val MAX_REST = 600

/**
 * The rest between two sets: a thin line with the time in the middle. A tap changes it. [running] = the seconds left while this rest
 * runs, read only here. [isOwn] = this set rests longer or shorter than the others.
 */
@Composable
internal fun RestLine(seconds: Int, isOwn: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, running: (() -> Int?)? = null) {
    val colors = LocalManga.current
    val left = running?.invoke()
    val color = if (left != null) colors.ink else colors.muted
    Row(
        modifier.fillMaxWidth().zIndex(1f).tapOver(7.dp).clickable(onClickLabel = "Change the rest", role = Role.Button, onClick = onClick)
            .padding(vertical = 7.dp).heightIn(min = 26.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        val rule = Modifier.weight(1f).height(2.dp).background(colors.muted)
        Box(rule)
        Text(
            if (left != null) "Resting ${formatElapsed(left)}" else formatRestLabel(seconds),
            style = if (left != null) ZudonType.Small.copy(fontFeatureSettings = "tnum") else ZudonType.Small, color = color
        )
        if (isOwn) Icon(Icons.Default.Edit, contentDescription = "Only this set", tint = color, modifier = Modifier.size(14.dp))
        Box(rule)
    }
}

/** What follows is [by] higher on both sides than the room it takes, so it can be tapped over the edge of its neighbours. */
private fun Modifier.tapOver(by: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val over = by.roundToPx()
    layout(placeable.width, (placeable.height - 2 * over).coerceAtLeast(0)) { placeable.place(0, -over) }
}

/** The rest after one set: change it for this set or for all of the exercise, or start it now. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RestSheet(
    /** Null for a moment, when its set was just deleted. */
    number: SetNumber?,
    exerciseName: String,
    currentSeconds: Int,
    onOnlyThisSet: (Int) -> Unit,
    onAllSets: (Int) -> Unit,
    onStart: (Int) -> Unit,
    onDismiss: () -> Unit
) = MangaSheet("rest sheet", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true), isClean = true) {
    var seconds by remember { mutableIntStateOf(currentSeconds) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val colors = LocalManga.current
        val isBig = isBigText()
        FitText("Rest after ${number?.inText ?: "this set"}", ZudonType.Title, colors.ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallButton("−15 s", { seconds = (seconds - 15).coerceAtLeast(MIN_REST) })
            FitText(
                formatRestLabel(seconds), ZudonType.MovingNumber.copy(fontSize = 32.sp, lineHeight = 38.sp), colors.ink,
                Modifier.weight(1f), centered = true
            )
            SmallButton("+15 s", { seconds = (seconds + 15).coerceAtMost(MAX_REST) })
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (isBig) 3 else 5
        ) {
            restChoices(currentSeconds).forEach { TimeBox(it, isChosen = it == seconds, Modifier.weight(1f)) { seconds = it } }
        }
        val onlyThis = @Composable { modifier: Modifier ->
            SmallButton("Only this set", { onOnlyThisSet(seconds); onDismiss() }, modifier, solid = true)
        }
        val all = @Composable { modifier: Modifier ->
            SmallButton("All sets of $exerciseName", { onAllSets(seconds); onDismiss() }, modifier, seed = "all sets")
        }
        if (isBig) {
            onlyThis(Modifier.fillMaxWidth())
            all(Modifier.fillMaxWidth())
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            onlyThis(Modifier.weight(1f))
            all(Modifier.weight(1.3f))
        }
        SmallButton("Start now", { onStart(seconds); onDismiss() }, Modifier.fillMaxWidth())
    }
}

/** Five times around what is usual for the exercise. */
internal fun restChoices(currentSeconds: Int): List<Int> =
    if (currentSeconds < 150) listOf(60, 90, 120, 180, 240) else listOf(120, 180, 240, 300, 360)

@Composable
private fun TimeBox(seconds: Int, isChosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalManga.current
    Box(
        modifier.heightIn(min = 48.dp).cutBox("rest $seconds", if (isChosen) colors.ink else colors.panel, colors.ink, ink = BoxInk.CLEAN)
            .clickable(role = Role.Button, onClick = onClick).semantics { selected = isChosen }.padding(horizontal = 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { FitText(formatRestLabel(seconds), ZudonType.Heading, if (isChosen) colors.onInk else colors.ink, centered = true) }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun RestLinePreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.panel).padding(12.dp)) {
        RestLine(240, isOwn = false, onClick = {}, running = { 139 })
        RestLine(240, isOwn = false, onClick = {})
        RestLine(300, isOwn = true, onClick = {})
    }
}
