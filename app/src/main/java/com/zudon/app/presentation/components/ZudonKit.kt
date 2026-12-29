package com.zudon.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

// The shared building blocks every screen is rebuilt from, so spacing, type and shapes match.

/** Standard screen padding and gaps. */
object ZudonSpacing {
    val Screen = 16.dp
    val Gap = 12.dp
    val Section = 24.dp
}

/** Top of a screen: optional back arrow, the title, optional actions on the right. */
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
            .padding(horizontal = horizontalPadding ?: if (onBack == null) ZudonSpacing.Screen else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LocalManga.current.ink)
            }
        }
        FitText(title.uppercase(), ZudonType.Display, LocalManga.current.ink, Modifier.weight(1f).padding(vertical = 8.dp), maxLines = 2)
        actions()
    }
}

/** A heading above a group of content, with an optional action on the right ("See all"). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = ZudonType.Title, color = LocalManga.current.ink, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action, style = ZudonType.Small, color = LocalManga.current.ink,
                modifier = Modifier.clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

/** The card: a [MangaPanel] with the usual line. */
@Composable
fun ArmorCard(
    seed: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = MangaPanel(seed, modifier, onClick = onClick, content = content)

/** The second action. (The main action is [ZudonButton].) */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Give one if the text can change, or the box changes its shape with it. */
    seed: String = text,
) {
    val colors = LocalManga.current
    ShadowButton(onClick, fill = colors.panel, onFill = colors.ink, minHeight = 48.dp, seed = seed, modifier = modifier, enabled = enabled) {
        Text(text, textAlign = TextAlign.Center)
    }
}

/** One number with its label underneath ("Streak", "This week", "DOTS"). */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalManga.current.ink,
    caption: String? = null,
    /** Drawn smaller behind the value. */
    unit: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxHeight()
            .cutBox(label, LocalManga.current.panel, LocalManga.current.ink, 2.dp, inkRoom = InkRoom.Tight)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        NumberWithUnit(value, unit, valueColor)
        Text(label, style = ZudonType.Small, color = LocalManga.current.muted, maxLines = 1)
        if (caption != null) Text(caption, style = ZudonType.Small, color = LocalManga.current.muted, maxLines = caption.lines().size)
    }
}

/** The number gets smaller until both fit; the unit keeps its size. */
@Composable
fun NumberWithUnit(value: String, unit: String?, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        FitText(value, ZudonType.Number, color, Modifier.weight(1f, fill = false))
        if (unit != null) {
            Text(unit, style = ZudonType.Small, color = color, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
        }
    }
}

/** "172.5 kg" → "172.5" and "kg"; a text without a unit → itself and null. */
fun splitUnit(text: String): Pair<String, String?> =
    if (' ' in text) text.substringBeforeLast(' ') to text.substringAfterLast(' ') else text to null

/** A row of [StatTile]s with even widths, all as high as the highest. */
@Composable
fun StatRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** A selectable chip (filters, set type, options): solid ink when selected. */
@Composable
fun ZudonChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Text(
        text,
        style = ZudonType.Small,
        color = if (selected) colors.onInk else colors.ink,
        modifier = modifier
            .cutBox(text, if (selected) colors.ink else colors.panel, colors.ink, 2.dp, ink = BoxInk.CLEAN)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    )
}

/** The small chip on a set row ("+ RPE", the style, "Top"). It takes 48 dp of height, so it's easy to hit. */
@Composable
fun SetChip(text: String, isSet: Boolean, seed: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Text(
        text, style = ZudonType.Small, color = if (isSet) colors.ink else colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .cutBox(seed, colors.panel, colors.ink, 2.dp, ink = BoxInk.CLEAN)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

/**
 * A line in a panel: a name with maybe a [hint] on the left, a value on the right. With big text the value stands under
 * the name. [sidePadding] = for a panel without its own padding, so the whole line can be tapped.
 */
@Composable
fun ValueRow(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    hint: String? = null,
    valueStyle: TextStyle = ZudonType.Heading,
    sidePadding: Dp = 0.dp,
    enabled: Boolean = true,
    /** Drawn at the right edge, like an arrow. */
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) = ValueLine(label, value?.let { AnnotatedString(it) }, modifier, hint, valueStyle, sidePadding, enabled, end, onClick)

/** The same for a value with a sign in another font. */
@Composable
fun ValueRow(label: String, value: AnnotatedString, modifier: Modifier = Modifier, valueStyle: TextStyle = ZudonType.Heading) =
    ValueLine(label, value, modifier, hint = null, valueStyle, sidePadding = 0.dp, enabled = true, end = null, onClick = null)

@Composable
private fun ValueLine(
    label: String, value: AnnotatedString?, modifier: Modifier, hint: String?, valueStyle: TextStyle, sidePadding: Dp, enabled: Boolean,
    end: (@Composable () -> Unit)?, onClick: (() -> Unit)?,
) {
    val colors = LocalManga.current
    val ink = if (enabled) colors.ink else colors.muted
    val bigText = isBigText()
    Row(
        modifier.fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 48.dp)
                else Modifier.semantics(mergeDescendants = true) {}
            )
            .padding(horizontal = sidePadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = ZudonType.Body, color = ink)
            if (bigText && value != null) Text(value, style = valueStyle, color = ink)
            hint?.let { Text(it, style = ZudonType.Small, color = colors.muted) }
        }
        if (!bigText && value != null) Text(
            value, style = valueStyle, color = ink, textAlign = TextAlign.End,
            // At most 60% of the line: a long value wraps, the name keeps the rest.
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth * 6 / 10 else constraints.maxWidth))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        )
        end?.invoke()
    }
}

/** The line between two rows of a panel. */
@Composable
fun RowLine() = HorizontalDivider(thickness = 2.dp, color = LocalManga.current.ink)

/** Gap between stacked sections on a screen. */
@Composable
fun SectionGap() = Spacer(Modifier.height(ZudonSpacing.Section))
