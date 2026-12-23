package com.saiyanstrong.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ArmorShape
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void

// The shared building blocks every screen is rebuilt from, so spacing, type and shapes match.

/** Standard screen padding and gaps. */
object SaiyanSpacing {
    val Screen = 16.dp
    val Gap = 12.dp
    val Section = 24.dp
}

/** Top of a screen: optional back arrow, the title in the manga face, optional actions on the right. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    /** Side padding; null = the screen default (less when there's a back arrow). 0.dp inside padded lists. */
    horizontalPadding: Dp? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .padding(horizontal = horizontalPadding ?: if (onBack == null) SaiyanSpacing.Screen else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextHigh)
            }
        }
        Text(
            title.uppercase(), style = SaiyanType.Title, color = TextHigh,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        actions()
    }
}

/** A heading above a group of content, with an optional action on the right ("See all"). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action, style = SaiyanType.Small, color = LocalSaiyanAccent.current,
                modifier = Modifier.clip(ChipShape).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

/** The card: an armor plate (cut corners). [highlight] draws a coloured edge for the one card that matters. */
@Composable
fun ArmorCard(
    modifier: Modifier = Modifier,
    highlight: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(ArmorShape)
            .background(Armor)
            .border(1.dp, highlight?.copy(alpha = 0.7f) ?: Hairline, ArmorShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content
    )
}

/** The secondary action: outlined in the stage accent. (The main action is [SaiyanButton].) */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val accent = LocalSaiyanAccent.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        border = BorderStroke(1.dp, if (enabled) accent else accent.copy(alpha = 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent, disabledContentColor = TextMuted),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text, style = SaiyanType.Body)
    }
}

/** One number with its label underneath ("Streak", "This week", "DOTS"). */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalSaiyanAccent.current,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .clip(ArmorShapeSmall)
            .background(ArmorRaised)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(value, style = SaiyanType.Number, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = SaiyanType.Small, color = TextMuted, maxLines = 1)
        if (caption != null) Text(caption, style = SaiyanType.Small, color = TextMuted.copy(alpha = 0.7f), maxLines = caption.lines().size)
    }
}

/** A row of [StatTile]s with even widths. */
@Composable
fun StatRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** A selectable chip (filters, set type, options). */
@Composable
fun SaiyanChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalSaiyanAccent.current
    Text(
        text,
        style = SaiyanType.Small,
        color = if (selected) Void else TextHigh,
        modifier = modifier
            .clip(ChipShape)
            .background(if (selected) accent else ArmorRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** Gap between stacked sections on a screen. */
@Composable
fun SectionGap() = Spacer(Modifier.height(SaiyanSpacing.Section))
