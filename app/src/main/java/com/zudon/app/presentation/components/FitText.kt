package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp

private const val MIN_SIZE_SP = 14f

/**
 * Text that gets smaller in 1 sp steps until it fits its width. With one line (numbers) nothing is ever cut off
 * with "…"; with more lines (titles) words are never broken, and "…" only comes when 14 sp is still too big.
 */
@Composable
fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, maxLines: Int = 1, centered: Boolean = false) =
    FitText(remember(text) { AnnotatedString(text) }, style, color, modifier, maxLines, centered)

/** The same for a text with a sign in another font. */
@Composable
fun FitText(text: AnnotatedString, style: TextStyle, color: Color, modifier: Modifier = Modifier, maxLines: Int = 1, centered: Boolean = false) {
    val measurer = rememberTextMeasurer()
    var drawn by remember { mutableStateOf<TextLayoutResult?>(null) }
    val policy = remember(text, style, maxLines, measurer) {
        FitTextPolicy(text, style, maxLines, measurer) { drawn = it }
    }
    Layout(
        content = { Spacer(Modifier) },
        modifier = modifier
            .semantics { this.text = text }
            .drawBehind {
                drawn?.let {
                    val x = if (centered) (size.width - it.size.width) / 2f else 0f
                    drawText(it, color = color, topLeft = Offset(x, (size.height - it.size.height) / 2f))
                }
            },
        measurePolicy = policy
    )
}

private class FitTextPolicy(
    private val text: AnnotatedString,
    private val style: TextStyle,
    private val maxLines: Int,
    private val measurer: TextMeasurer,
    private val onLaidOut: (TextLayoutResult) -> Unit,
) : MeasurePolicy {

    private fun layOut(sizeSp: Float, maxWidth: Int) = measurer.measure(
        text,
        style.copy(fontSize = sizeSp.sp, lineHeight = (style.lineHeight.value * sizeSp / style.fontSize.value).sp),
        overflow = if (maxLines == 1) TextOverflow.Visible else TextOverflow.Ellipsis,
        softWrap = maxLines > 1, maxLines = maxLines, constraints = Constraints(maxWidth = maxWidth)
    )

    private fun fits(result: TextLayoutResult, sizeSp: Float, maxWidth: Int): Boolean {
        if (maxLines == 1) return result.multiParagraph.intrinsics.maxIntrinsicWidth <= maxWidth
        if (result.hasVisualOverflow) return false
        val wordStyle = style.copy(fontSize = sizeSp.sp)
        return text.text.split(' ').all { measurer.measure(it, wordStyle, softWrap = false, maxLines = 1).size.width <= maxWidth }
    }

    private fun fit(maxWidth: Int): TextLayoutResult {
        var sizeSp = style.fontSize.value
        while (true) {
            val result = layOut(sizeSp, maxWidth)
            if (sizeSp <= MIN_SIZE_SP || maxWidth == Constraints.Infinity || fits(result, sizeSp, maxWidth)) return result
            sizeSp = (sizeSp - 1f).coerceAtLeast(MIN_SIZE_SP)
        }
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val result = fit(constraints.maxWidth)
        onLaidOut(result)
        return layout(constraints.constrainWidth(result.size.width), constraints.constrainHeight(result.size.height)) {}
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = 0
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        fit(Constraints.Infinity).size.width
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = fit(width).size.height
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = fit(width).size.height
}

private fun Constraints.constrainWidth(width: Int) = width.coerceIn(minWidth, maxWidth)
private fun Constraints.constrainHeight(height: Int) = height.coerceIn(minHeight, maxHeight)
