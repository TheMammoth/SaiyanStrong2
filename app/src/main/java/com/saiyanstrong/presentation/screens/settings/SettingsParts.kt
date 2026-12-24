package com.saiyanstrong.presentation.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.Hairline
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
            .clip(ArmorShapeSmall)
            .background(Armor)
            .border(1.dp, Hairline, ArmorShapeSmall)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = SaiyanType.Body, color = TextHigh, modifier = Modifier.weight(1f, fill = false))
        Text(value, style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = valueColor)
    }
}

@Composable
internal fun ActionButton(
    text: String,
    color: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    // Red text only for something that takes away; the rest is ink.
    val colors = LocalManga.current
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.panel,
            contentColor = color,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = colors.muted
        ),
        border = BorderStroke(3.dp, if (enabled) colors.ink else colors.muted),
        shape = ButtonShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Text(text, style = SaiyanType.Heading)
    }
}
