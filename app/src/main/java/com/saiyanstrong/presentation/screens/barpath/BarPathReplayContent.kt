package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.VideoColors
import com.saiyanstrong.presentation.components.ScreenHeader
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.TrackedFrame
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import java.io.File
import kotlin.math.abs

/**
 * Plays the video with the path of one rep over it: the whole path in grey, coloured by speed up to now. The position is
 * only read while drawing (and in the line with the speed), so a playing video doesn't build the screen again.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun BarPathReplayContent(
    videoPath: String,
    rep: RepResult,
    /** "Replay", or with the rep when the set has more. */
    title: String,
    level: ConfidenceLevel,
    videoWidthPx: Int,
    videoHeightPx: Int,
    /** Original-video time of the file's t = 0: a saved clip starts at the trim, the path counts from the start of the original. */
    timeOffsetMs: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ALL // loop for coaching review
            volume = 0f                          // powerlifting recordings have no useful audio
            playWhenReady = false                // paused on load; user scrubs first
            prepare()
        }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }

    var playbackMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    // 60fps overlay refresh — enough for the overlay, cheaper than per-video-frame precision.
    LaunchedEffect(exoPlayer) {
        while (true) {
            playbackMs = exoPlayer.currentPosition
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            isPlaying = exoPlayer.isPlaying
            kotlinx.coroutines.delay(16)
        }
    }

    val frames = rep.trackedFrames
    val currentIndex = { replayFrameIndex(frames, playbackMs, timeOffsetMs) }
    Column(Modifier.fillMaxSize().background(LocalManga.current.paper)) {
        ScreenHeader(title = title, onBack = onBack)
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).pictureFrame()) {
            AndroidView(
                factory = { PlayerView(it).apply { player = exoPlayer; useController = false } },
                modifier = Modifier.fillMaxSize()
            )
            if (frames.size >= 2 && videoWidthPx > 0 && videoHeightPx > 0) {
                PathOverlay(frames, rep.analysis.metrics, currentIndex, videoWidthPx, videoHeightPx, showsSpeed = level != ConfidenceLevel.RED, Modifier.fillMaxSize())
                ReplayNumbers(rep.analysis, level, { frames[currentIndex()].velocityMps }, Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
        PlaybackRow(
            playing = isPlaying, onTogglePlay = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
            fraction = { if (durationMs > 0L) playbackMs.toFloat() / durationMs else 0f },
            onScrub = { fraction ->
                if (durationMs > 0L) {
                    val target = (fraction * durationMs).toLong()
                    exoPlayer.seekTo(target)
                    playbackMs = target
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

/** The last frame of the path that was reached when the player is at [playerMs]; the first one before that. */
internal fun replayFrameIndex(frames: List<TrackedFrame>, playerMs: Long, timeOffsetMs: Long): Int =
    frames.indexOfLast { it.timestampMs <= playerMs + timeOffsetMs }.coerceAtLeast(0)

/** The path overlay: static ghost + annotations are cached (rebuilt only on frames/size change);
 * the velocity-coloured progress path and cursor redraw every frame. */
@Composable
private fun PathOverlay(
    frames: List<TrackedFrame>,
    /** Has the sticking point. */
    metrics: RepMetrics?,
    /** Read while drawing. */
    currentIndex: () -> Int,
    videoWidthPx: Int,
    videoHeightPx: Int,
    /** False = path only: no speed next to "Peak". */
    showsSpeed: Boolean,
    modifier: Modifier = Modifier
) {
    val labelSizePx = with(LocalDensity.current) { 14.sp.toPx() }
    val labelPaint = remember(labelSizePx) {
        android.graphics.Paint().apply {
            color = VideoColors.Light.toArgb()
            textSize = labelSizePx
            isAntiAlias = true
            setShadowLayer(labelSizePx / 4, 0f, 0f, VideoColors.Dark.toArgb())
        }
    }
    val peakIndex = remember(frames) { frames.indices.maxByOrNull { frames[it].velocityMps } ?: 0 }
    val stickingIndex = remember(frames, metrics) { stickingFrameIndex(frames, metrics) }
    val startIndex = remember(frames) { frames.indexOfFirst { it.velocityMps > 0.1 }.coerceAtLeast(0) }
    val endIndex = remember(frames) { frames.indexOfLast { it.velocityMps > 0.1 }.let { if (it < 0) frames.lastIndex else it } }
    // Smoothed positions for the DRAWN path (raw tracked positions are jittery). Index-aligned to
    // `frames`; display only — velocity (peak/sticking/colour) still comes from the SG-smoothed
    // analysis numbers, unchanged.
    val pts = remember(frames) { smoothedFramePoints(frames) }

    Box(
        modifier
            // LAYER 1 (ghost) + LAYER 3 (annotations): static, cached.
            .drawWithCache {
                val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
                fun px(i: Int) = Offset(
                    rect.left + (pts[i].first.toFloat() / videoWidthPx) * rect.width,
                    rect.top + (pts[i].second.toFloat() / videoHeightPx) * rect.height
                )
                val ghost = Path().apply {
                    pts.indices.forEach { i ->
                        val p = px(i)
                        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                onDrawBehind {
                    drawPath(ghost, VideoColors.Muted, style = Stroke(width = 2.dp.toPx()))
                    // Peak (green) + sticking point (red) markers with labels.
                    val peak = px(peakIndex); val sticking = stickingIndex?.let(::px)
                    drawCircle(VideoColors.Gold, radius = 12.dp.toPx() / 2, center = peak)
                    if (sticking != null) drawCircle(VideoColors.Red, radius = 12.dp.toPx() / 2, center = sticking)
                    val startP = px(startIndex); val endP = px(endIndex)
                    drawTriangle(startP, 8.dp.toPx(), up = true, color = VideoColors.Light)
                    drawTriangle(endP, 8.dp.toPx(), up = false, color = VideoColors.Light)
                    drawContext.canvas.nativeCanvas.apply {
                        // Next to its point, but never past the edge of the picture.
                        fun label(text: String, at: Offset, y: Float) =
                            drawText(text, (at.x + 10.dp.toPx()).coerceAtMost(size.width - labelPaint.measureText(text) - 4.dp.toPx()), y, labelPaint)
                        label(if (showsSpeed) "Peak ≈ ${formatSpeed(frames[peakIndex].velocityMps)} m/s" else "Peak", peak, peak.y - 8.dp.toPx())
                        if (sticking != null) label("Sticking Point", sticking, sticking.y + 8.dp.toPx() + labelSizePx)
                    }
                }
            }
    )

    // LAYER 2 (velocity-coloured progress) + LAYER 4 (cursor): dynamic, redraw every frame.
    val peakMps = remember(frames) { frames.maxOfOrNull { abs(it.velocityMps) } ?: 0.0 }
    Canvas(modifier.graphicsLayer()) {
        val now = currentIndex()
        val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
        fun px(i: Int) = Offset(
            rect.left + (pts[i].first.toFloat() / videoWidthPx) * rect.width,
            rect.top + (pts[i].second.toFloat() / videoHeightPx) * rect.height
        )
        for (i in 1..now) {
            drawLine(
                color = Color(speedColorArgb(frames[i].velocityMps, peakMps)),
                start = px(i - 1), end = px(i),
                strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round
            )
        }
        if (now in pts.indices) {
            val c = px(now)
            drawCircle(VideoColors.Light, radius = 10.dp.toPx() / 2, center = c)
            drawCircle(
                Color(speedColorArgb(frames[now].velocityMps, peakMps)),
                radius = 10.dp.toPx() / 2, center = c, style = Stroke(width = 3.dp.toPx())
            )
        }
    }
}

/**
 * Moving-average smoothing of tracked positions for a clean DRAWN replay path — raw per-frame
 * tracker positions are jittery. Index-aligned to [frames]; display only (the analysis smooths the
 * raw samples separately for the velocity numbers). A short series is returned unchanged. Pure.
 */
internal fun smoothedFramePoints(frames: List<TrackedFrame>, window: Int = 9): List<Pair<Double, Double>> {
    if (frames.size < 3 || window <= 1) return frames.map { it.xPx to it.yPx }
    val half = window / 2
    return frames.indices.map { i ->
        var sx = 0.0; var sy = 0.0; var n = 0
        for (j in (i - half)..(i + half)) {
            if (j in frames.indices) { sx += frames[j].xPx; sy += frames[j].yPx; n++ }
        }
        (sx / n) to (sy / n)
    }
}

/** The numbers of the rep, and the [speedMs] of this moment. */
@Composable
private fun ReplayNumbers(analysis: BarPathAnalysis, level: ConfidenceLevel, speedMs: () -> Double, modifier: Modifier = Modifier) {
    fun shown(value: String) = when (level) {
        ConfidenceLevel.RED -> "—"
        ConfidenceLevel.AMBER -> "$value est."
        ConfidenceLevel.GREEN -> value
    }
    Column(
        modifier.background(VideoColors.Dark.copy(alpha = 0.7f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        NumberLine("Average") { shown("${formatSpeed(analysis.meanConcentricVelocityMs)} m/s") }
        NumberLine("Peak (approx.)") { shown("${formatSpeed(analysis.peakVelocityMs)} m/s") }
        NumberLine("ROM") { shown("${formatHeightCm(analysis.rangeOfMotionCm)} cm") }
        NumberLine("Speed") { shown("${formatSpeed(speedMs())} m/s") }
    }
}

/** [value] is read in here, so a running number only builds its own line again. */
@Composable
private fun NumberLine(label: String, value: () -> String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = SaiyanType.Small, color = VideoColors.Light)
        Text(value(), style = SaiyanType.Small.copy(fontWeight = FontWeight.Bold), color = VideoColors.Light)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTriangle(
    center: Offset, size: Float, up: Boolean, color: Color
) {
    val half = size / 2
    val tip = if (up) center.y - half else center.y + half
    val base = if (up) center.y + half else center.y - half
    val path = Path().apply {
        moveTo(center.x, tip)
        lineTo(center.x - half, base)
        lineTo(center.x + half, base)
        close()
    }
    drawPath(path, color)
}

// ── Pure, unit-testable helpers ──────────────────────────────────────────────────────────────

internal data class FittedRect(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * The letterboxed rect a [videoWidthPx]×[videoHeightPx] video occupies inside a
 * [containerW]×[containerH] view when scaled to fit (aspect-preserving, centered) — how
 * PlayerView's default RESIZE_MODE_FIT lays the video out. Centroid coords map into this rect.
 */
internal fun computeFittedVideoRect(containerW: Float, containerH: Float, videoWidthPx: Int, videoHeightPx: Int): FittedRect {
    if (videoWidthPx <= 0 || videoHeightPx <= 0 || containerW <= 0f || containerH <= 0f) {
        return FittedRect(0f, 0f, containerW, containerH)
    }
    val videoAspect = videoWidthPx.toFloat() / videoHeightPx
    val containerAspect = containerW / containerH
    return if (videoAspect > containerAspect) {
        // Video relatively wider → full width, letterbox top/bottom.
        val h = containerW / videoAspect
        FittedRect(0f, (containerH - h) / 2f, containerW, h)
    } else {
        // Video relatively taller → full height, pillarbox left/right.
        val w = containerH * videoAspect
        FittedRect((containerW - w) / 2f, 0f, w, containerH)
    }
}
