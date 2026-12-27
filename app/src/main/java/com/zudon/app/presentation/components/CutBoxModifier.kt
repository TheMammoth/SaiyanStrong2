package com.zudon.app.presentation.components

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
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.Slant

/**
 * How far a clipped [cutBox] can reach over its content: a corner that is 4 dp off plus a line of 4 dp at its thickest.
 * What has to be seen whole in a picture stays this far from the edge.
 */
internal val FrameRoom = 10.dp

/**
 * Draws a hand-cut box behind the content: hard shadow, ink line, fill (see [cutBox]). It never changes the size or
 * the tap area.
 *
 * [seed] decides the shape. Use something that stays the same while the box is on the screen and the next time it
 * opens: a label or "exercise 3 set 2", never a value the user changes. Neighbours need different seeds.
 *
 * [clip] cuts the content off at the line. Only for pictures and fills that reach the edge.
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
): Modifier = this then CutBoxElement(seed, fill, line, lineWidth, slant, shadow, shadowColor, dashed, clip)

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
) : ModifierNodeElement<CutBoxNode>() {
    override fun create() = CutBoxNode(this)
    override fun update(node: CutBoxNode) = node.update(this)
    override fun InspectorInfo.inspectableProperties() {
        name = "cutBox"
        properties["seed"] = seed
    }
}

private class CutBoxNode(private var box: CutBoxElement) : DelegatingNode() {
    // The same cache as Modifier.drawWithCache.
    private val drawing = delegate(CacheDrawModifierNode { build(box) })

    fun update(element: CutBoxElement) {
        box = element
        drawing.invalidateDrawCache()
    }
}

private fun CacheDrawScope.build(box: CutBoxElement): DrawResult {
    if (size.width <= 0f || size.height <= 0f) return onDrawWithContent { drawContent() }
    val shape = cutBox(size.width, size.height, density, box.seed, box.lineWidth.toPx(), box.slant)
    val outer = shape.outer.toPath()
    val inner = shape.inner.toPath()
    val frame = Path().apply { addPath(outer); addPath(inner); fillType = PathFillType.EvenOdd }
    // A dashed line runs in the middle of where the solid one would be.
    val middle = shape.outer.zip(shape.inner) { a, b -> Corner((a.x + b.x) / 2f, (a.y + b.y) / 2f) }.toPath()
    val dash = Stroke(box.lineWidth.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
    val shadow = box.shadow.toPx()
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
        if (box.clip) clipPath(inner) { this@onDrawWithContent.drawContent() } else drawContent()
    }
}

private fun List<Corner>.toPath() = Path().apply {
    forEachIndexed { i, corner -> if (i == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y) }
    close()
}
