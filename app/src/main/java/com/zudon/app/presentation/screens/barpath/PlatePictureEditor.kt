package com.zudon.app.presentation.screens.barpath

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.util.barpath.PlateOutline
import kotlin.math.roundToInt

/**
 * One picture of the check screen, large: a tap on the plate has the app look again, a drag on the line or its
 * dots sets it by hand.
 */
@Composable
internal fun PlatePictureEditor(
    picture: PlatePicture,
    /** The app isn't sure about the size on this picture. */
    isAsked: Boolean,
    videoWidthPx: Int,
    videoHeightPx: Int,
    /** The app is looking for the plate again. */
    isChecking: Boolean,
    message: String?,
    canRemoveTap: Boolean,
    onTap: (Float, Float) -> Unit,
    onRemoveTap: () -> Unit,
    onUseLine: (PlateSelectionUi) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val colors = LocalManga.current
    val image = remember(picture.image) { picture.image.asImageBitmap() }
    /** The line while it's dragged; null = where the app has it. */
    var dragged by remember(picture) { mutableStateOf<PlateSelectionUi?>(null) }
    val line = dragged ?: picture.line.toSelection()
    val latestLine by rememberUpdatedState(line)
    val latestOnTap by rememberUpdatedState(onTap)
    val busy by rememberUpdatedState(isChecking)

    VideoStepLayout(
        top = {
            Text(
                if (isAsked) DRAG_THE_LINE else "Tap the biggest plate, or drag the line onto its outside edge.",
                style = ZudonType.Body, color = colors.ink
            )
        },
        picture = { modifier ->
            Box(modifier.pictureFrame()) {
                Canvas(
                    Modifier.fillMaxSize().clipToBounds()
                        .semantics { contentDescription = "${picture.label}: the plate with the line around it" }
                        .pointerInput(picture.atMs, videoWidthPx, videoHeightPx) {
                            detectTapGestures { tap ->
                                if (busy) return@detectTapGestures
                                screenToVideoPx(tap.x, tap.y, size.width.toFloat(), size.height.toFloat(), videoWidthPx, videoHeightPx)
                                    ?.let { (x, y) -> latestOnTap(x, y) }
                            }
                        }
                        .pointerInput(picture, videoWidthPx, videoHeightPx) {
                            val rect = computeFittedVideoRect(size.width.toFloat(), size.height.toFloat(), videoWidthPx, videoHeightPx)
                            val toVideo = videoWidthPx / rect.width
                            var grab: OutlineGrab? = null
                            detectDragGestures(
                                onDragStart = { at ->
                                    grab = if (busy) null else outlineGrabAt(
                                        latestLine, (at.x - rect.left) * toVideo, (at.y - rect.top) * toVideo, HANDLE_REACH_DP.dp.toPx() * toVideo
                                    )
                                },
                                onDragEnd = { grab = null },
                                onDragCancel = { grab = null },
                                onDrag = { change, delta ->
                                    grab?.let {
                                        change.consume()
                                        dragged = dragOutline(
                                            latestLine, it, (change.position.x - rect.left) * toVideo, (change.position.y - rect.top) * toVideo,
                                            delta.x * toVideo, delta.y * toVideo
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
                    drawPicture(image, rect)
                    drawPlateOutline(
                        line.toOutline(), rect, videoWidthPx, videoHeightPx, colors.redText, handles = true,
                        // Once dragged it's a plain oval.
                        straight = picture.stack?.takeIf { dragged == null }?.length ?: 0.0
                    )
                }
                if (isChecking) Column(
                    Modifier.align(Alignment.Center).background(colors.paper).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(color = colors.ink)
                    Text("Checking the size…", style = ZudonType.Body, color = colors.ink)
                }
            }
        },
        middle = {
            message?.let { WarningBox(it, "plate error") }
            if (canRemoveTap && dragged == null) SecondaryButton("Remove this tap", onRemoveTap, Modifier.fillMaxWidth(), enabled = !isChecking)
        },
        main = {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val byHand = dragged
                if (byHand == null) {
                    SecondaryButton("Back to the pictures", onClose, Modifier.weight(1f).fillMaxHeight())
                } else {
                    SecondaryButton("Undo", { dragged = null }, Modifier.weight(1f).fillMaxHeight(), enabled = !isChecking)
                    MangaButton("Use this line", { onUseLine(byHand) }, Modifier.weight(1f).fillMaxHeight(), enabled = !isChecking)
                }
            }
        }
    )
}

/** The whole picture in [rect]. */
internal fun DrawScope.drawPicture(image: ImageBitmap, rect: FittedRect) = drawImage(
    image, dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
    dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt())
)

/**
 * The [line] around the plate and the dot in its centre, on a video that fills [rect]. The dark edge makes it visible on any plate.
 * [straight] = the length of the straight parts of a stack (video px), inside [outline].
 */
internal fun DrawScope.drawPlateOutline(
    outline: PlateOutline, rect: FittedRect, videoWidthPx: Int, videoHeightPx: Int, line: Color, handles: Boolean = false, straight: Double = 0.0
) {
    if (videoWidthPx <= 0 || videoHeightPx <= 0) return
    val scaleX = rect.width / videoWidthPx
    val scaleY = rect.height / videoHeightPx
    val centre = Offset(rect.left + outline.x.toFloat() * scaleX, rect.top + outline.y.toFloat() * scaleY)
    val alongX = outline.a.toFloat() * scaleX
    val alongY = outline.b.toFloat() * scaleY
    rotate(Math.toDegrees(outline.rotation).toFloat(), pivot = centre) {
        val topLeft = Offset(centre.x - alongX, centre.y - alongY)
        val size = Size(2 * alongX, 2 * alongY)
        val stack = if (straight > 0.0) stackPath(topLeft, size, straight.toFloat() * scaleX) else null
        for ((color, width) in listOf(VideoColors.Dark to 6.dp, line to 3.dp)) {
            val stroke = Stroke(width = width.toPx())
            if (stack == null) drawOval(color, topLeft, size, style = stroke) else drawPath(stack, color, style = stroke)
        }
        if (handles) {
            listOf(Offset(alongX, 0f), Offset(-alongX, 0f), Offset(0f, alongY), Offset(0f, -alongY)).forEach {
                drawDot(centre + it, 8.dp.toPx())
            }
        }
    }
    drawDot(centre, 4.dp.toPx())
}

/** Half an oval at each end of the box, joined by lines of [straight] px. */
private fun stackPath(topLeft: Offset, size: Size, straight: Float) = Path().apply {
    val oval = Size(size.width - straight, size.height)
    arcTo(Rect(topLeft + Offset(straight, 0f), oval), startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = true)
    arcTo(Rect(topLeft, oval), startAngleDegrees = 90f, sweepAngleDegrees = 180f, forceMoveTo = false)
    close()
}

/** White with a dark edge. */
private fun DrawScope.drawDot(centre: Offset, radius: Float) {
    drawCircle(VideoColors.Dark, radius + 2.dp.toPx(), centre)
    drawCircle(VideoColors.Light, radius, centre)
}

/** How close to a dot a drag must start to move it. */
private const val HANDLE_REACH_DP = 28
