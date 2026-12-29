package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.util.barpath.LiveTrackEvent
import com.zudon.app.util.barpath.PlateOutline
import kotlin.math.roundToInt

/** "123 / 450 frames" — or just the count while the total is unknown (container without a frame
 * count). The processed count can pass a container's estimate; the total then follows it. */
internal fun framesLabel(processed: Int, total: Int): String =
    if (total > 0) "$processed / $total frames" else "$processed frames"

/**
 * Frames-per-second as a moving average over the last [windowMs] of progress samples, and the ETA
 * that gives for the frames left. Pure (times are passed in) — unit-tested.
 */
internal class AnalysisEta(private val windowMs: Long = 3_000L) {
    private val samples = ArrayDeque<Pair<Long, Int>>() // (time ms, frames processed)

    fun record(nowMs: Long, framesProcessed: Int) {
        if (samples.isNotEmpty() && framesProcessed < samples.last().second) samples.clear() // restarted
        samples.addLast(nowMs to framesProcessed)
        while (samples.size > 2 && nowMs - samples.first().first > windowMs) samples.removeFirst()
    }

    /** Frames per second over the window; null until there's at least half a second of data. */
    fun framesPerSecond(): Double? {
        if (samples.size < 2) return null
        val (t0, f0) = samples.first()
        val (t1, f1) = samples.last()
        val dt = t1 - t0
        if (dt < 500 || f1 <= f0) return null
        return (f1 - f0) * 1000.0 / dt
    }

    /** Seconds left for [framesTotal]; null while unknown. */
    fun secondsLeft(framesProcessed: Int, framesTotal: Int): Int? {
        val fps = framesPerSecond() ?: return null
        if (framesTotal <= 0) return null
        return ((framesTotal - framesProcessed).coerceAtLeast(0) / fps).roundToInt()
    }
}

/** "about 12 s left" / "about 1 min 5 s left". */
internal fun etaLabel(seconds: Int): String =
    if (seconds < 60) "about $seconds s left" else "about ${seconds / 60} min ${seconds % 60} s left"

/**
 * PROCESSING — the live analysis view: the reference frame (where the plate was tapped) dimmed with the
 * followed plate's outline, the bar path drawn on it live (camera-compensated, so it lines up when the phone moved), a magnifier of
 * the CURRENT frame on the tracked point, a big percentage, the status line, an ETA and Stop. When the
 * plate is lost, the ring turns red and the user re-taps the plate on the paused frame.
 */
@Composable
fun AnalysisProgressStep(
    referenceFrame: Bitmap?,
    videoWidthPx: Int,
    videoHeightPx: Int,
    /** The plate that is followed, on the reference frame (video px). */
    outline: PlateOutline?,
    /** A body lift: the taps, and the belt is what's followed. */
    body: BodyTaps?,
    /** For the size of the ring around the belt. */
    armCm: Double?,
    /** Something was wrong with the last tap on the lost frame. */
    retapMessage: String?,
    livePath: List<LivePathPoint>,
    currentPoint: LivePathPoint?,
    magnifier: LiveTrackEvent.Magnifier?,
    currentlyLost: Boolean,
    lostFrame: Bitmap?,
    framesProcessed: Int,
    framesTotal: Int,
    analysisPhase: AnalysisPhase?,
    /** All frames are done; the size of the plate is being worked out. */
    isCheckingPlate: Boolean,
    onRetap: (videoX: Float, videoY: Float) -> Unit,
    onCancel: () -> Unit,
) {
    // Keep the screen awake during the analysis.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val eta = remember { AnalysisEta() }
    var secondsLeft by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(framesProcessed, framesTotal) {
        eta.record(System.currentTimeMillis(), framesProcessed)
        secondsLeft = eta.secondsLeft(framesProcessed, framesTotal)
    }
    val words = if (body != null) FollowWords.BELT else FollowWords.PLATE
    var showRetap by remember { mutableStateOf(false) }
    if (lostFrame == null) showRetap = false

    if (showRetap && lostFrame != null) {
        RetapView(words.tapAgain, retapMessage, lostFrame, videoWidthPx, videoHeightPx, onRetap = onRetap, onCancel = onCancel)
        return
    }

    val percent = when {
        analysisPhase != null -> 100
        framesTotal > 0 -> (100f * framesProcessed / framesTotal).roundToInt().coerceIn(0, 99)
        else -> 0
    }
    val status = when {
        analysisPhase == AnalysisPhase.CALCULATING -> "Calculating…"
        analysisPhase == AnalysisPhase.FINDING_REPS -> "Finding reps…"
        livePath.isEmpty() -> words.finding
        isCheckingPlate -> "Checking the plate and its size…"
        else -> words.following
    }
    val ringColor = if (currentlyLost || lostFrame != null) VideoColors.Red else VideoColors.Light
    val referenceImage = remember(referenceFrame) { referenceFrame?.asImageBitmap() }
    val magnifierImage = remember(magnifier) { magnifier?.crop?.asImageBitmap() }

    val colors = LocalManga.current
    VideoStepLayout(
        top = {},
        picture = { modifier ->
            Box(modifier.pictureFrame()) {
                Canvas(Modifier.fillMaxSize()) {
                    if (videoWidthPx <= 0 || videoHeightPx <= 0) return@Canvas
                    val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
                    referenceImage?.let {
                        drawImage(
                            it, dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
                            dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()), alpha = REFERENCE_ALPHA
                        )
                    }
                    val sx = rect.width / videoWidthPx
                    val sy = rect.height / videoHeightPx
                    fun toScreen(p: LivePathPoint) = Offset(rect.left + p.xPx.toFloat() * sx, rect.top + p.yPx.toFloat() * sy)
                    if (livePath.size >= 2) {
                        val path = Path().apply {
                            moveTo(toScreen(livePath[0]).x, toScreen(livePath[0]).y)
                            for (i in 1 until livePath.size) toScreen(livePath[i]).let { lineTo(it.x, it.y) }
                        }
                        drawPath(path, VideoColors.Light, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    }
                    outline?.let { drawPlateOutline(it, rect, videoWidthPx, videoHeightPx, VideoColors.Light) }
                    body?.points?.getOrNull(BodyScale.BELT)?.let {
                        drawBeltRing(it.onScreen(rect, videoWidthPx, videoHeightPx), patternPx(body.points, armCm).toFloat() * sx)
                    }
                    currentPoint?.let { point ->
                        drawMagnifier(toScreen(point), minOf(size.width, size.height) * MAGNIFIER_FRACTION, magnifierImage, magnifier, ringColor)
                    }
                }
                if (lostFrame != null) Column(
                    Modifier.align(Alignment.TopCenter).background(colors.paper).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WarningBox(words.lost, "lost plate")
                    MangaButton("Tap again", { showRetap = true }, Modifier.fillMaxWidth())
                }
            }
        },
        middle = {
            MangaPanel("analysing", Modifier.fillMaxWidth()) {
                FitText("$percent%", ZudonType.BigNumber, colors.ink)
                Text(status, style = ZudonType.Heading, color = colors.ink)
                val detail = buildString {
                    append(framesLabel(framesProcessed, framesTotal))
                    if (analysisPhase == null && lostFrame == null) secondsLeft?.let { append(" · ").append(etaLabel(it)) }
                }
                Text(detail, style = ZudonType.Body, color = colors.muted)
                ProgressBar(percent / 100f, Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            Text(PRIVACY_NOTE, style = ZudonType.Small, color = colors.muted)
        },
        main = { SecondaryButton("Stop", onCancel, Modifier.fillMaxWidth()) }
    )
}

/** Shown on the check and analysis screens. */
internal const val PRIVACY_NOTE = "Analysis runs on your phone. Your videos stay on your phone."


/** Circular magnifier at [center]: the current-frame crop filling the circle, a dot on the point, a ring. */
private fun DrawScope.drawMagnifier(
    center: Offset,
    diameter: Float,
    image: ImageBitmap?,
    magnifier: LiveTrackEvent.Magnifier?,
    ringColor: Color,
) {
    val radius = diameter / 2f
    // Keep the whole circle on screen.
    val c = Offset(
        center.x.coerceIn(radius, (size.width - radius).coerceAtLeast(radius)),
        center.y.coerceIn(radius, (size.height - radius).coerceAtLeast(radius))
    )
    val topLeft = Offset(c.x - radius, c.y - radius)
    val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(topLeft, Size(diameter, diameter))) }
    clipPath(circle) {
        drawRect(Color.Black, topLeft, Size(diameter, diameter))
        if (image != null) {
            drawImage(
                image, dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                dstSize = IntSize(diameter.roundToInt(), diameter.roundToInt())
            )
        }
    }
    val dot = if (magnifier != null) Offset(topLeft.x + magnifier.pointFx * diameter, topLeft.y + magnifier.pointFy * diameter) else c
    drawCircle(VideoColors.Dark, radius = 6.dp.toPx(), center = dot)
    drawCircle(VideoColors.Light, radius = 4.dp.toPx(), center = dot)
    drawCircle(ringColor, radius = radius, center = c, style = Stroke(width = 3.dp.toPx()))
}

/** The paused frame where the plate or the belt was lost, full size: a tap on it continues from there. */
@Composable
private fun RetapView(
    text: String,
    message: String?,
    frame: Bitmap,
    videoWidthPx: Int,
    videoHeightPx: Int,
    onRetap: (videoX: Float, videoY: Float) -> Unit,
    onCancel: () -> Unit,
) {
    val image = remember(frame) { frame.asImageBitmap() }
    var boxSize by remember { mutableStateOf(Size.Zero) }
    val colors = LocalManga.current
    VideoStepLayout(
        top = { Text(text, style = ZudonType.Heading, color = colors.ink) },
        picture = { modifier ->
            Canvas(
                modifier.pictureFrame()
                    .onSizeChanged { boxSize = Size(it.width.toFloat(), it.height.toFloat()) }
                    .pointerInput(videoWidthPx, videoHeightPx) {
                        detectTapGestures { offset ->
                            val videoPx = screenToVideoPx(
                                offset.x, offset.y, boxSize.width, boxSize.height, videoWidthPx, videoHeightPx
                            ) ?: return@detectTapGestures
                            onRetap(videoPx.first, videoPx.second)
                        }
                    }
            ) {
                if (videoWidthPx <= 0 || videoHeightPx <= 0) return@Canvas
                drawPicture(image, computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx))
            }
        },
        middle = { message?.let { WarningBox(it, "tap again") } },
        main = { SecondaryButton("Stop", onCancel, Modifier.fillMaxWidth()) }
    )
}

/** Diameter, as a part of the picture's shortest side. */
private const val MAGNIFIER_FRACTION = 0.4f
private const val REFERENCE_ALPHA = 0.35f
