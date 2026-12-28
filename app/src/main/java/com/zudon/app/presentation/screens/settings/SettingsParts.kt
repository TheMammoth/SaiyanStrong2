package com.zudon.app.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.MangaIconButton
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.panelEnter
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** Padding left and right of a line in a settings panel; the lines themselves go from edge to edge. */
internal val SettingsPadding = 14.dp

/** One part of the Settings page; slides in as a whole. [index] = its place on the page. */
@Composable
internal fun SettingsGroup(index: Int, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().panelEnter(index), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@Composable
internal fun SectionHeader(title: String, hint: String? = null) = Column {
    Text(title, style = ZudonType.Title, color = LocalManga.current.ink)
    hint?.let { Text(it, style = ZudonType.Small, color = LocalManga.current.muted) }
}

/** One box for all lines of a group. Put a [com.zudon.app.presentation.components.RowLine] between them. */
@Composable
internal fun SettingsPanel(seed: String, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().cutBox(seed, LocalManga.current.panel, LocalManga.current.ink, clip = true).padding(vertical = 3.dp), content = content)

/** A line that opens or does something. */
@Composable
internal fun ActionRow(label: String, onClick: () -> Unit, value: String? = null, hint: String? = null, enabled: Boolean = true) = ValueRow(
    label, value, hint = hint, sidePadding = SettingsPadding, enabled = enabled, onClick = onClick,
    end = {
        val colors = LocalManga.current
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = if (enabled) colors.ink else colors.muted)
    }
)

/** A name and a number with − and +; with big text the buttons stand under the name. */
@Composable
internal fun StepRow(label: String, value: String, onStep: (Int) -> Unit, hint: String? = null) {
    val colors = LocalManga.current
    val name = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(label, style = ZudonType.Body, color = colors.ink)
            hint?.let { Text(it, style = ZudonType.Small, color = colors.muted) }
        }
    }
    val buttons = @Composable {
        // The value stands close to the buttons.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CleanBoxes { MangaIconButton(Icons.Filled.Remove, "$label, less", { onStep(-1) }) }
            Text(
                value, style = ZudonType.MovingNumber.copy(fontSize = ZudonType.Heading.fontSize), color = colors.ink, maxLines = 1,
                textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 56.dp)
            )
            CleanBoxes { MangaIconButton(Icons.Filled.Add, "$label, more", { onStep(1) }) }
        }
    }
    val padding = Modifier.fillMaxWidth().padding(horizontal = SettingsPadding, vertical = 8.dp)
    if (isBigText()) Column(padding, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        name(Modifier)
        buttons()
    } else Row(padding, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        name(Modifier.weight(1f))
        buttons()
    }
}

/** Something went wrong: "!" and words, never only a colour. */
@Composable
internal fun SettingsError(text: String) = Text(
    "! $text", style = ZudonType.Small, color = LocalManga.current.redText,
    modifier = Modifier.padding(horizontal = SettingsPadding, vertical = 8.dp)
)
