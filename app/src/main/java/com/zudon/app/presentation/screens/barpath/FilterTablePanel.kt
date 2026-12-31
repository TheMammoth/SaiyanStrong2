package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.zudon.app.BuildConfig
import com.zudon.app.domain.util.FilterRep
import com.zudon.app.domain.util.FilterTable
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import java.util.Locale

/** Debug app only: today's filter next to the Butterworth ones, for every rep. */
@Composable
internal fun FilterTablePanel(table: FilterTable, label: String?) = MangaPanel("filter table") {
    val colors = LocalManga.current
    val clipboard = LocalClipboardManager.current
    var isCopied by remember(table) { mutableStateOf(false) }
    // The columns only line up with letters of the same width.
    val letters = ZudonType.Small.copy(fontFamily = FontFamily.Monospace)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Filters (debug)", style = ZudonType.Title, color = colors.ink)
        Text("Swipe a table to the side for all columns.", style = ZudonType.Small, color = colors.ink)
        table.reps.forEach { rep ->
            Column {
                Text(repHeading(rep), style = ZudonType.Small, color = colors.ink)
                Text(repTable(rep), style = letters, color = colors.ink, softWrap = false, modifier = Modifier.horizontalScroll(rememberScrollState()))
            }
        }
        Text(tableNotes(table), style = ZudonType.Small, color = colors.ink)
        SmallButton(if (isCopied) "Copied" else "Copy table", {
            clipboard.setText(AnnotatedString(filterTableText(table, label, BuildConfig.VERSION_NAME)))
            isCopied = true
        }, Modifier.fillMaxWidth(), seed = "copy table")
    }
}

/** Everything as text, to send it. */
internal fun filterTableText(table: FilterTable, label: String?, version: String): String = buildString {
    appendLine("ZUDON debug v$version, filters")
    if (label != null) appendLine(label)
    table.reps.forEach { rep ->
        appendLine()
        appendLine(repHeading(rep))
        appendLine(repTable(rep))
    }
    appendLine()
    append(tableNotes(table))
}

internal fun repHeading(rep: FilterRep): String = buildString {
    append("Rep ${rep.index}")
    if (rep.hasGap) append(", estimated: the plate was lost in part of the lift, Butterworth peaks only from measured parts")
    if (rep.isStartHidden) append(". A gap hides the start of the lift")
    if (rep.isEndHidden) append(". A gap hides the end of the lift")
}

private const val NAME_WIDTH = 13
private const val COLUMN_WIDTH = 10

/** Speeds in m/s, range of motion in cm, times in seconds of the video. */
internal fun repTable(rep: FilterRep): String {
    fun line(name: String, cells: List<String>) = name.padEnd(NAME_WIDTH) + cells.joinToString("") { it.padStart(COLUMN_WIDTH) }
    fun number(value: Double?, digits: Int) = value?.let { "%.${digits}f".format(Locale.US, it) } ?: "-"
    fun seconds(ms: Double?) = number(ms?.div(1000.0), 3)
    val head = line("", listOf("mean m/s", "peak m/s", "ROM cm", "start s", "end s", "own start", "own end"))
    return (listOf(head) + rep.rows.map { row ->
        line(
            row.name,
            listOf(
                number(row.meanMs, 3), number(row.peakMs, 3), number(row.romCm, 1), seconds(rep.startMs), seconds(rep.endMs),
                seconds(row.ownStartMs), seconds(row.ownEndMs)
            )
        )
    }).joinToString("\n")
}

internal fun tableNotes(table: FilterTable): String = listOfNotNull(
    table.noiseMm?.let { "Tracking noise: %.2f mm, measured while the bar is still".format(Locale.US, it) }
        ?: "Tracking noise: not measured, there is no still part",
    "Frame rate: %.1f fps".format(Locale.US, table.framesPerSecond),
    "Gaps over 0.2 s: ${table.gapCount}",
    if (table.longestGapMs > 0) "Longest gap: %.2f s".format(Locale.US, table.longestGapMs / 1000) else "Longest gap: none",
    "* the automatic cutoff couldn't be worked out, so 6 Hz".takeIf { table.reps.any { rep -> rep.rows.any { it.name.endsWith("*") } } }
).joinToString("\n")
