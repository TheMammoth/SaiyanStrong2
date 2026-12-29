package com.zudon.app.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.zudon.app.domain.model.TurnedLift
import com.zudon.app.domain.util.MotionSizes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * One picture with all frames of a movement, [columns] squares of [side] px in a row. Its three channels say what is where
 * (red = the man, blue = the machine), and [toneFilter] gives them their colours.
 */
class FrameSheet(val picture: ImageBitmap, val columns: Int, val side: Int)

/** One of the two presses of Body mechanics with its picture. */
class TurnedScene(val lift: TurnedLift, val sheet: FrameSheet)

/** Reads a WebP [file]; not on the main thread. Null = broken, too small for [frames], or no memory left. */
fun readFrameSheet(file: ByteArray, columns: Int, side: Int, frames: Int): FrameSheet? {
    if (columns <= 0 || side <= 0 || frames <= 0) return null
    // Only three channels: half the memory.
    val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
    val picture = runCatching { BitmapFactory.decodeByteArray(file, 0, file.size, options) }.getOrNull() ?: return null
    val rows = (frames + columns - 1) / columns
    if (picture.width < columns * side || picture.height < rows * side) return null
    picture.prepareToDraw()
    return FrameSheet(picture.asImageBitmap(), columns, side)
}

/** One frame at the top left, as big as in the picture. */
internal fun DrawScope.drawFrame(sheet: FrameSheet, frame: Int, filter: ColorFilter) {
    val side = IntSize(sheet.side, sheet.side)
    drawImage(
        sheet.picture, srcOffset = IntOffset(frame % sheet.columns * sheet.side, frame / sheet.columns * sheet.side), srcSize = side,
        dstOffset = IntOffset.Zero, dstSize = side, colorFilter = filter, filterQuality = FilterQuality.Low
    )
}

/** The frame moved by [width] to all sides: the edge around what is drawn on top of it. */
internal fun DrawScope.drawFrameEdge(sheet: FrameSheet, frame: Int, filter: ColorFilter, width: Float) =
    repeat(MotionSizes.EDGE_COPIES) { index ->
        val angle = index * 2 * PI.toFloat() / MotionSizes.EDGE_COPIES
        translate(cos(angle) * width, sin(angle) * width) { drawFrame(sheet, frame, filter) }
    }

/** Paints everything in [color]; how much of it comes from the three channels of the picture, minus = takes away. */
internal fun toneFilter(color: Color, red: Float, green: Float, blue: Float): ColorFilter {
    val full = 255 / MotionSizes.FULL_TONE
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, color.red * 255,
                0f, 0f, 0f, 0f, color.green * 255,
                0f, 0f, 0f, 0f, color.blue * 255,
                red * full, green * full, blue * full, 0f, 0f
            )
        )
    )
}
