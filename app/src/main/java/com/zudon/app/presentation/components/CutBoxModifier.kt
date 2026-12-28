package com.zudon.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.Slant

/** How far a clipped [cutBox] can reach over its content. What has to be seen whole in a picture stays this far from the edge. */
internal val FrameRoom = InkSizes.MAX_IN.dp

private val LocalCleanBoxes = staticCompositionLocalOf { false }

/** All boxes in [content] are [BoxInk.CLEAN]: for what somebody reads or types in during a set, and over a video. */
@Composable
fun CleanBoxes(isClean: Boolean = true, content: @Composable () -> Unit) = CompositionLocalProvider(LocalCleanBoxes provides isClean, content = content)

/**
 * Draws a hand-cut box behind the content: hard shadow, ink line, fill (see [cutBox]) and the brush ([inkShape]). It never
 * changes the size or the tap area.
 *
 * [seed] decides the shape. Use something that stays the same while the box is on the screen and the next time it
 * opens: a label or "exercise 3 set 2", never a value the user changes. Neighbours need different seeds.
 *
 * [clip] cuts the content off at the line, not the ink outside. Only for pictures and fills that reach the edge.
 *
 * [ink] null = by the size, or none in [CleanBoxes]. A dashed box, a see-through one and one in the colour of its line never have
 * any. [inkRoom] = the gap to what stands next to it.
 */
fun Modifier.cutBox(
    seed: String,
    fill: Color,
    line: Color,
    lineWidth: Dp = 3.dp,
    slant: Slant = Slant.NONE,
    shadow: Dp = 0.dp,
    shadowColor: Color = line,
    dashed: Boolean = false,
    clip: Boolean = false,
    ink: BoxInk? = null,
    inkRoom: InkRoom = InkRoom.Usual,
): Modifier = this then CutBoxElement(seed, fill, line, lineWidth, slant, shadow, shadowColor, dashed, clip, ink, inkRoom)

/** A data class, so typing or a new number in the box doesn't build the shape again. */
private data class CutBoxElement(
    val seed: String,
    val fill: Color,
    val line: Color,
    val lineWidth: Dp,
    val slant: Slant,
    val shadow: Dp,
    val shadowColor: Color,
    val dashed: Boolean,
    val clip: Boolean,
    val ink: BoxInk?,
    val inkRoom: InkRoom,
) : ModifierNodeElement<CutBoxNode>() {
    override fun create() = CutBoxNode(this)
    override fun update(node: CutBoxNode) = node.update(this)
    override fun InspectorInfo.inspectableProperties() {
        name = "cutBox"
        properties["seed"] = seed
    }
}

private class CutBoxNode(private var box: CutBoxElement) : DelegatingNode(), CompositionLocalConsumerModifierNode {
    // The same cache as Modifier.drawWithCache.
    private val drawing = delegate(CacheDrawModifierNode {
        build(box, isClean = currentValueOf(LocalCleanBoxes), page = currentValueOf(LocalManga).paper)
    })

    fun update(element: CutBoxElement) {
        box = element
        drawing.invalidateDrawCache()
    }
}

private fun CacheDrawScope.build(box: CutBoxElement, isClean: Boolean, page: Color): DrawResult {
    if (size.width <= 0f || size.height <= 0f) return onDrawWithContent { drawContent() }
    val line = box.lineWidth.toPx()
    val shape = cutBox(size.width, size.height, density, box.seed, line, box.slant)
    val outer = shape.outer.toPath()
    val inner = shape.inner.toPath()
    val frame = Path().apply { addPath(outer); addPath(inner); fillType = PathFillType.EvenOdd }
    // A dashed line is the same everywhere and runs in the middle of where the solid one would be.
    val middle = shape.middle.toPath()
    val dash = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
    val shadow = box.shadow.toPx()
    val kind = inkOf(
        size.width / density, size.height / density, box.ink ?: BoxInk.CLEAN.takeIf { isClean },
        isPlain = box.dashed || box.fill.alpha < 1f || box.fill == box.line
    )
    val ink = inkShape(shape, size.width, size.height, density, box.seed, kind, box.inkRoom.horizontal.toPx(), box.inkRoom.vertical.toPx())
    val spots = if (ink.spots.isEmpty()) null else Path().apply { ink.spots.forEach { addCorners(it) } }
    val dryLines = if (ink.dryLines.isEmpty()) null else Path().apply {
        ink.dryLines.forEach { (from, to) ->
            moveTo(from.x, from.y)
            lineTo(to.x, to.y)
        }
    }
    val dryLine = Stroke(InkSizes.DRY_LINE_WIDTH.dp.toPx())
    return onDrawWithContent {
        if (shadow > 0f) translate(shadow, shadow) { drawPath(outer, box.shadowColor) }
        when {
            box.dashed -> {
                drawPath(middle, box.fill)
                drawPath(middle, box.line, style = dash)
            }
            // No fill: the line is a frame, so what is behind the box stays visible.
            box.fill.alpha < 1f -> {
                drawPath(frame, box.line)
                drawPath(inner, box.fill)
            }
            else -> {
                drawPath(outer, box.line)
                drawPath(inner, box.fill)
            }
        }
        spots?.let { drawPath(it, box.line) }
        dryLines?.let { drawPath(it, page, style = dryLine) }
        if (box.clip) clipPath(inner) { this@onDrawWithContent.drawContent() } else drawContent()
    }
}

internal fun List<Corner>.toPath() = Path().apply { addCorners(this@toPath) }

private fun Path.addCorners(corners: List<Corner>) {
    corners.forEachIndexed { i, corner -> if (i == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y) }
    close()
}
