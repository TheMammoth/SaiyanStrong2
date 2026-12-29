package com.zudon.app.presentation.screens.barpath

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.presentation.theme.ZudonType

/** Where [point] of the video is on a picture that fills [rect]. */
internal fun BodyPoint.onScreen(rect: FittedRect, videoWidthPx: Int, videoHeightPx: Int) = Offset(
    rect.left + xPx.toFloat() * rect.width / videoWidthPx, rect.top + yPx.toFloat() * rect.height / videoHeightPx
)

/** The other way round; a spot beside the picture gives a point outside of it. */
internal fun Offset.inVideo(rect: FittedRect, videoWidthPx: Int, videoHeightPx: Int) = BodyPoint(
    ((x - rect.left) * videoWidthPx / rect.width).toDouble(), ((y - rect.top) * videoHeightPx / rect.height).toDouble()
)

/** The arm as a line, the belt as a ring of the size that is followed ([patternPx] video px to each side), and the numbers of the taps. */
internal fun DrawScope.drawBodyPoints(
    points: List<BodyPoint>, patternPx: Double, rect: FittedRect, videoWidthPx: Int, videoHeightPx: Int, measurer: TextMeasurer
) {
    val spots = points.map { it.onScreen(rect, videoWidthPx, videoHeightPx) }
    if (spots.size > BodyScale.SHOULDER) {
        drawLine(VideoColors.Light, spots[BodyScale.HAND], spots[BodyScale.SHOULDER], 7.dp.toPx())
        drawLine(VideoColors.Red, spots[BodyScale.HAND], spots[BodyScale.SHOULDER], 4.dp.toPx())
    }
    spots.getOrNull(BodyScale.OTHER_HAND)?.let { drawGripLine(spots[BodyScale.HAND], it) }
    val ring = patternPx.toFloat() * rect.width / videoWidthPx
    spots.forEachIndexed { index, spot ->
        if (index == BodyScale.BELT) drawBeltRing(spot, ring)
        else {
            drawCircle(VideoColors.Light, 9.5.dp.toPx(), spot)
            drawCircle(VideoColors.Red, 6.5.dp.toPx(), spot)
        }
        drawTapNumber(index + 1, spot, if (index == BodyScale.BELT) ring else 9.5.dp.toPx(), measurer)
    }
}

/** The spot on the belt that is followed. */
internal fun DrawScope.drawBeltRing(centre: Offset, radius: Float) {
    drawCircle(VideoColors.Light, radius, centre, style = Stroke(7.dp.toPx()))
    drawCircle(VideoColors.Red, radius, centre, style = Stroke(4.dp.toPx()))
    drawCircle(VideoColors.Light, 5.dp.toPx(), centre)
    drawCircle(VideoColors.Red, 3.dp.toPx(), centre)
}

/** The grip width, above the hands. */
private fun DrawScope.drawGripLine(hand: Offset, otherHand: Offset) {
    val y = (minOf(hand.y, otherHand.y) - 22.dp.toPx()).coerceAtLeast(10.dp.toPx())
    val end = 8.dp.toPx()
    listOf(VideoColors.Light to 7.dp.toPx(), VideoColors.Red to 4.dp.toPx()).forEach { (color, width) ->
        drawLine(color, Offset(hand.x, y), Offset(otherHand.x, y), width)
        listOf(hand.x, otherHand.x).forEach { drawLine(color, Offset(it, y - end), Offset(it, y + end), width) }
    }
}

/** On the left of its point, or on the right when there's no room. */
private fun DrawScope.drawTapNumber(number: Int, spot: Offset, pointRadius: Float, measurer: TextMeasurer) {
    val text = measurer.measure(number.toString(), ZudonType.Title.copy(fontSize = 15.sp, lineHeight = 18.sp, color = VideoColors.Light))
    val side = maxOf(text.size.width, text.size.height) + 6.dp.toPx()
    val gap = pointRadius + 8.dp.toPx()
    val left = if (spot.x - gap - side >= 0) spot.x - gap - side else spot.x + gap
    val top = (spot.y - side / 2).coerceIn(0f, (size.height - side).coerceAtLeast(0f))
    drawRect(VideoColors.Dark, Offset(left, top), Size(side, side))
    drawText(text, topLeft = Offset(left + (side - text.size.width) / 2, top + (side - text.size.height) / 2))
}

/** The spot under the finger ([at], on the screen), larger, in a corner at the top on the other side of the finger. */
internal fun DrawScope.drawTapMagnifier(image: ImageBitmap, rect: FittedRect, at: Offset) {
    val radius = minOf(size.width, size.height) * 0.2f
    val gap = 8.dp.toPx()
    val centre = Offset(if (at.x > size.width / 2) radius + gap else size.width - radius - gap, radius + gap)
    val circle = Path().apply { addOval(Rect(centre, radius)) }
    clipPath(circle) {
        drawRect(VideoColors.Dark, centre - Offset(radius, radius), Size(2 * radius, 2 * radius))
        drawPicture(
            image, FittedRect(
                centre.x - (at.x - rect.left) * TAP_ZOOM, centre.y - (at.y - rect.top) * TAP_ZOOM, rect.width * TAP_ZOOM, rect.height * TAP_ZOOM
            )
        )
    }
    drawCircle(VideoColors.Light, radius, centre, style = Stroke(3.dp.toPx()))
    drawCircle(VideoColors.Light, 6.dp.toPx(), centre)
    drawCircle(VideoColors.Red, 4.dp.toPx(), centre)
}

private const val TAP_ZOOM = 2.5f
