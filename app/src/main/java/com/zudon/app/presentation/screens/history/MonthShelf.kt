package com.zudon.app.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** A book for every month with a workout, the newest on the right. The red one is the month you see; a tap jumps to a month. */
@Composable
internal fun MonthShelf(months: List<HistoryItem.MonthHeader>, shown: YearMonth?, onPick: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (months.size - 1).coerceAtLeast(0))
    LaunchedEffect(shown, months.size) {
        val index = months.indexOfFirst { it.month == shown }
        val isOnScreen = state.layoutInfo.visibleItemsInfo.any { it.index == index && it.offset >= 0 && it.offset + it.size <= state.layoutInfo.viewportEndOffset }
        if (index >= 0 && !isOnScreen) state.animateScrollToItem(index)
    }
    Column(modifier.fillMaxWidth()) {
        LazyRow(
            state = state, contentPadding = PaddingValues(horizontal = ZudonSpacing.Screen),
            horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom
        ) { items(months, key = { it.month.toString() }) { Book(it, isShown = it.month == shown, onClick = { onPick(it.month) }) } }
        Spacer(Modifier.padding(horizontal = ZudonSpacing.Screen).fillMaxWidth().height(6.dp).background(colors.ink))
    }
}

@Composable
private fun Book(month: HistoryItem.MonthHeader, isShown: Boolean, onClick: () -> Unit) {
    val colors = LocalManga.current
    val onBook = if (isShown) colors.onRed else colors.onInk
    Column(
        Modifier.widthIn(min = 56.dp).heightIn(min = if (isShown) 92.dp else 82.dp)
            .cutBox("volume ${month.month}", if (isShown) colors.red else colors.ink, colors.ink, ink = BoxInk.CLEAN)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "Volume ${month.volume}, ${monthName(month.month)} ${month.month.year}, ${chapters(month.count)}"
                role = Role.Button
                selected = isShown
                onClick { onClick(); true }
            }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "${month.volume}", style = ZudonType.Heading, color = colors.ink, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 34.dp).background(colors.panel).padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Text(month.month.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), style = ZudonType.Small, color = onBook, maxLines = 1)
        if (month.month.year != YearMonth.now().year) Text("${month.month.year}", style = ZudonType.Small, color = onBook, maxLines = 1)
    }
}

/** "Volume 3, December", the number of workouts and the tonnage. */
@Composable
internal fun MonthTitle(header: HistoryItem.MonthHeader) {
    val colors = LocalManga.current
    val year = if (header.month.year == YearMonth.now().year) "" else " ${header.month.year}"
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp)) {
        Text("Volume ${header.volume}, ${monthName(header.month)}$year", style = ZudonType.Title, color = colors.ink)
        Row { Text("${chapters(header.count)}, ${WeightFormatter.formatVolume(header.volumeKg)}", style = ZudonType.Small, color = colors.muted) }
    }
}

private fun monthName(month: YearMonth) = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

private fun chapters(count: Int) = if (count == 1) "1 chapter" else "$count chapters"
