package com.zudon.app.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.Slant

private val PanelLine = 3.dp
private val ButtonLine = 3.dp
private val ButtonShadow = 5.dp
private val TouchSize = 48.dp
private const val SWITCH_MS = 150

/** The panel: ink line, slanted top edge, as high as its content. [halftone] adds a strip of dots at the bottom. */
@Composable
fun MangaPanel(
    /** Decides the shape, see [cutBox]: the title or the key of the item. */
    seed: String,
    modifier: Modifier = Modifier,
    slant: Slant = Slant.RIGHT,
    line: Color = LocalManga.current.ink,
    halftone: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .cutBox(seed, LocalManga.current.panel, line, PanelLine, slant, clip = halftone || onClick != null)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).padding(top = if (slant == Slant.NONE) 0.dp else SLANT_DROP_DP.dp),
            content = content
        )
        if (halftone) Halftone(Modifier.fillMaxWidth().height(20.dp))
    }
}

/** A box with a hard shadow that closes when it's pressed. Can't be used yet = muted line, no fill, no shadow. */
@Composable
internal fun ShadowButton(
    onClick: () -> Unit,
    fill: Color,
    onFill: Color,
    minHeight: Dp,
    seed: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalManga.current
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val shift = if (pressed && enabled) ButtonShadow else 0.dp
    Row(
        modifier
            .heightIn(min = minHeight + ButtonShadow)
            .clickable(touches, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(end = ButtonShadow, bottom = ButtonShadow)
            .offset(shift, shift)
            .cutBox(
                seed, if (enabled) fill else Color.Transparent, if (enabled) colors.ink else colors.muted, ButtonLine,
                shadow = if (enabled) ButtonShadow - shift else 0.dp, shadowColor = colors.ink, inkRoom = InkRoom.Tight
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) onFill else colors.muted) {
            ProvideTextStyle(ZudonType.Heading) { content() }
        }
    }
}

/** The one main action on a screen. */
@Composable
fun MangaButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    /** Give one if the text can change. */
    seed: String = text,
) =
    ZudonButton(onClick, modifier, enabled, seed = seed) {
        Text(text.uppercase(), style = ZudonType.Title.copy(fontSize = ZudonType.Heading.fontSize), textAlign = TextAlign.Center)
    }

/** A flat button inside a panel, a bar or a dialog. [solid] = the one most people want there. */
@Composable
fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    solid: Boolean = false,
    /** Give one if the text can change. */
    seed: String = text,
) {
    val colors = LocalManga.current
    val fill = if (!enabled) Color.Transparent else if (solid) colors.ink else colors.panel
    Box(
        modifier.heightIn(min = TouchSize).cutBox(seed, fill, if (enabled) colors.ink else colors.muted, PanelLine, inkRoom = InkRoom.Tight)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, style = ZudonType.Heading, textAlign = TextAlign.Center,
            color = if (!enabled) colors.muted else if (solid) colors.onInk else colors.ink
        )
    }
}

/** "+ Add …" */
@Composable
fun AddButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = DashedButton("+ $text", null, onClick, modifier)

/** Never red: a dashed line with a red cross. The caller asks first (see [ConfirmDialog]). */
@Composable
fun DeleteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, seed: String = text) =
    DashedButton(text, Icons.Default.Close, onClick, modifier, enabled, seed)

@Composable
private fun DashedButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true, seed: String = text) {
    val colors = LocalManga.current
    val ink = if (enabled) colors.ink else colors.muted
    Row(
        modifier.heightIn(min = TouchSize).cutBox(seed, Color.Transparent, ink, 2.5.dp, dashed = true).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = if (enabled) colors.redText else colors.muted, modifier = Modifier.size(22.dp))
        Text(text, style = ZudonType.Heading, color = ink, textAlign = TextAlign.Center)
    }
}

@Composable
fun MangaIconButton(
    icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    /** Give one if the description can change. */
    seed: String = description,
) {
    val colors = LocalManga.current
    Box(
        modifier.size(TouchSize)
            .cutBox(
                seed, if (enabled) colors.panel else Color.Transparent, if (enabled) colors.ink else colors.muted, PanelLine, inkRoom = InkRoom.Tight
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = description, tint = if (enabled) colors.ink else colors.muted) }
}

/** Pick one of a few: the chosen one is solid ink. All segments are as high as the highest. */
@Composable
fun <T> SegmentedChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min)
            .cutBox(options.joinToString { it.second }, colors.panel, colors.ink, PanelLine, clip = true, ink = BoxInk.CLEAN)
    ) {
        options.forEachIndexed { index, (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = TouchSize)
                    .background(if (on) colors.ink else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }
                    // The first and the last one stand at the line.
                    .padding(start = if (index == 0) 14.dp else 7.dp, end = if (index == options.lastIndex) 14.dp else 7.dp)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, style = ZudonType.Body, color = if (on) colors.onInk else colors.ink, textAlign = TextAlign.Center) }
        }
    }
}

/** A line with a switch; the whole line can be tapped. */
@Composable
fun SwitchRow(
    label: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, hint: String? = null, enabled: Boolean = true
) {
    val colors = LocalManga.current
    Row(
        modifier.fillMaxWidth().toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange).heightIn(min = TouchSize)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = ZudonType.Body, color = if (enabled) colors.ink else colors.muted)
            hint?.let { Text(it, style = ZudonType.Small, color = colors.muted) }
        }
        MangaSwitch(on, seed = label, enabled = enabled)
    }
}

/**
 * On: red, a big white block on the right with a tick. Off: an empty thin grey frame with a small grey block on the left.
 * So the fill, the size, the place and the tick all say it, not only the colour. [SwitchRow] says it to TalkBack.
 */
@Composable
private fun MangaSwitch(on: Boolean, seed: String, enabled: Boolean) {
    val colors = LocalManga.current
    val moving = LocalAppearance.current.movingPanels
    val progress by animateFloatAsState(if (on) 1f else 0f, if (moving) tween(SWITCH_MS) else snap(), label = "switch")
    val grey = lerp(colors.muted, colors.panel, 0.25f)
    Canvas(
        Modifier.width(60.dp).height(34.dp).alpha(if (enabled) 1f else 0.45f).cutBox(
            "$seed switch", colors.red.copy(alpha = progress), lerp(grey, colors.ink, progress), lerp(1.5.dp, PanelLine, progress),
            ink = BoxInk.CLEAN
        )
    ) {
        val block = lerp(12.dp, 18.dp, progress).toPx()
        val inset = 8.dp.toPx()
        val left = inset + (size.width - 2 * inset - block) * progress
        val top = (size.height - block) / 2f
        drawRect(lerp(grey, colors.onRed, progress), Offset(left, top), Size(block, block))
        val tick = Path().apply {
            moveTo(left + block * 0.2f, top + block * 0.52f)
            lineTo(left + block * 0.42f, top + block * 0.74f)
            lineTo(left + block * 0.8f, top + block * 0.28f)
        }
        // Only in the last half of the move, when the block is nearly white.
        drawPath(tick, colors.red, alpha = (progress * 2f - 1f).coerceIn(0f, 1f), style = Stroke(3.dp.toPx()))
    }
}
