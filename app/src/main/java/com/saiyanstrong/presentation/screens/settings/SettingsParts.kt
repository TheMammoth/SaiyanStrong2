package com.saiyanstrong.presentation.screens.settings

import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import com.saiyanstrong.presentation.components.cutBox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh

/** One part of the Settings page; slides in as a whole. [index] = its place on the page. */
@Composable
internal fun SettingsGroup(index: Int, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().panelEnter(index), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)

@Composable
internal fun SectionHeader(title: String) {
    Text(title, style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.padding(top = 8.dp))
}

@Composable
internal fun SettingsRow(label: String, value: String, valueColor: Color = TextHigh) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .cutBox(label, LocalManga.current.panel, LocalManga.current.ink, 2.dp)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = SaiyanType.Body, color = TextHigh, modifier = Modifier.weight(1f))
        // At most 60% of the row: a long value wraps, the label keeps the rest.
        Text(
            value, style = SaiyanType.Body, color = valueColor, textAlign = TextAlign.End,
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth * 6 / 10))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        )
    }
}

@Composable
internal fun ActionButton(
    text: String,
    color: Color,
    enabled: Boolean = true,
    seed: String = text,
    onClick: () -> Unit
) {
    // Red text only for something that takes away; the rest is ink.
    val colors = LocalManga.current
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .cutBox(seed, if (enabled) colors.panel else Color.Transparent, if (enabled) colors.ink else colors.muted, clip = true)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = SaiyanType.Heading, color = if (enabled) color else colors.muted, textAlign = TextAlign.Center) }
}
