package com.saiyanstrong.presentation.screens.barpath

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import java.io.File

/**
 * The frame scrubber: the video plays and loops; the user scrubs/pauses on a frame where the bar is
 * still on the floor and taps the plate hub ([onSegmentTap], tap already in video-pixel space). The
 * plate circle is then confirmed on the next screen — nothing is tracked here. Reuses
 * [screenToVideoPx] (RESIZE_MODE_FIT letterbox) for the tap mapping.
 */
@OptIn(UnstableApi::class)
@Composable
fun BarPathTrackPlaybackContent(
    videoPath: String,
    videoWidthPx: Int,
    videoHeightPx: Int,
    errorMessage: String?,
    onSegmentTap: (videoX: Float, videoY: Float, atMs: Long) -> Unit,
    /** The trim range (ms): playback and scrubbing stay inside it. End 0 = to the end. */
    rangeStartMs: Long = 0L,
    rangeEndMs: Long = 0L,
    /** Back to the trim step (null = no back button). */
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ALL // loop for review
            volume = 0f
            playWhenReady = true
            prepare()
            if (rangeStartMs > 0) seekTo(rangeStartMs)
        }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }

    var playbackMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(exoPlayer) {
        while (true) {
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            val end = if (rangeEndMs > 0) rangeEndMs else durationMs
            // Loop inside the trim range.
            if (end > 0 && (exoPlayer.currentPosition >= end || exoPlayer.currentPosition < rangeStartMs - 150)) {
                exoPlayer.seekTo(rangeStartMs)
            }
            playbackMs = exoPlayer.currentPosition
            isPlaying = exoPlayer.isPlaying
            kotlinx.coroutines.delay(16)
        }
    }
    val rangeEnd = if (rangeEndMs > 0) rangeEndMs else durationMs
    val rangeSpan = (rangeEnd - rangeStartMs).coerceAtLeast(0L)

    var boxSize by remember { mutableStateOf(Size.Zero) }

    Column(Modifier.fillMaxSize().background(MatteBlack)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                TextButton(onClick = { exoPlayer.pause(); onBack() }) {
                    Text("◀ TRIM", color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
            Text(
                "Pause where the bar is still on the floor, then tap the plate hub",
                color = PowerAmber, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { boxSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(videoWidthPx, videoHeightPx) {
                    detectTapGestures { offset ->
                        val videoPx = screenToVideoPx(
                            offset.x, offset.y, boxSize.width, boxSize.height, videoWidthPx, videoHeightPx
                        ) ?: return@detectTapGestures
                        exoPlayer.pause()
                        onSegmentTap(videoPx.first, videoPx.second, exoPlayer.currentPosition)
                    }
                }
        ) {
            AndroidView(
                // RESIZE_MODE_FIT = aspect-preserving letterbox, matching screenToVideoPx.
                factory = {
                    PlayerView(it).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            errorMessage?.let {
                Text(
                    it, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Transport: play/pause + scrub.
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            }) {
                Text(if (isPlaying) "❚❚" else "▶", color = NeonGreen, fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
            Slider(
                value = if (rangeSpan > 0L) ((playbackMs - rangeStartMs).toFloat() / rangeSpan).coerceIn(0f, 1f) else 0f,
                onValueChange = { fraction ->
                    if (rangeSpan > 0L) {
                        exoPlayer.pause()
                        val target = rangeStartMs + (fraction * rangeSpan).toLong()
                        exoPlayer.seekTo(target)
                        playbackMs = target
                    }
                },
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
        }
    }
}

/**
 * Which tracked sample corresponds to a given playback time: the latest sample at or before
 * [playbackMs]. -1 for an empty list; clamped to 0 before the first sample. Pure/unit-tested.
 */
internal fun currentSampleIndex(samples: List<BarPathSample>, playbackMs: Long): Int {
    if (samples.isEmpty()) return -1
    return samples.indexOfLast { it.timestampMs <= playbackMs }.coerceAtLeast(0)
}

/**
 * Moving-average smoothing of the tracked positions for a clean DRAWN trail (raw per-frame points
 * are inherently jittery). Index-aligned to [samples]; display only — the analysis smooths the raw
 * samples separately (Savitzky-Golay). A short series is returned unchanged. Pure/unit-tested.
 */
internal fun smoothedPathPoints(samples: List<BarPathSample>, window: Int = 9): List<Pair<Double, Double>> {
    if (samples.size < 3 || window <= 1) return samples.map { it.xPx to it.yPx }
    val half = window / 2
    return samples.indices.map { i ->
        var sx = 0.0; var sy = 0.0; var n = 0
        for (j in (i - half)..(i + half)) {
            if (j in samples.indices) { sx += samples[j].xPx; sy += samples[j].yPx; n++ }
        }
        (sx / n) to (sy / n)
    }
}

/** Source crop for the placement magnifier loupe, in bitmap pixels (integer offset + size). */
internal data class LoupeSrc(val x: Int, val y: Int, val size: Int)

/**
 * The square region of the paused frame to magnify in the loupe: a [loupePx]/[zoom]-sized window
 * centred on the box centre ([centerX], [centerY] in bitmap px), shifted (not shrunk) to stay
 * inside the [bitmapW]×[bitmapH] bitmap so it never reads out of bounds near an edge. Null for a
 * degenerate bitmap. Pure/unit-tested; the Compose drawImage src→dst is the shell.
 */
internal fun loupeSource(
    centerX: Double,
    centerY: Double,
    bitmapW: Int,
    bitmapH: Int,
    loupePx: Int,
    zoom: Float
): LoupeSrc? {
    if (bitmapW <= 0 || bitmapH <= 0 || loupePx <= 0 || zoom <= 0f) return null
    val src = (loupePx / zoom).toInt().coerceIn(1, minOf(bitmapW, bitmapH))
    val half = src / 2.0
    val x = (centerX - half).toInt().coerceIn(0, bitmapW - src)
    val y = (centerY - half).toInt().coerceIn(0, bitmapH - src)
    return LoupeSrc(x, y, src)
}

/**
 * Maps a tap in the player-view's pixel space to the underlying video's pixel space — the inverse
 * of [computeFittedVideoRect]'s letterbox layout. Returns null for a tap in the letterbox/pillarbox
 * margin (outside the actual video image), so a stray tap there doesn't sample a bogus point. Pure/
 * unit-tested. (videoX, videoY) in full-resolution video pixels.
 */
internal fun screenToVideoPx(
    tapX: Float,
    tapY: Float,
    containerW: Float,
    containerH: Float,
    videoWidthPx: Int,
    videoHeightPx: Int
): Pair<Float, Float>? {
    if (videoWidthPx <= 0 || videoHeightPx <= 0 || containerW <= 0f || containerH <= 0f) return null
    val rect = computeFittedVideoRect(containerW, containerH, videoWidthPx, videoHeightPx)
    if (tapX < rect.left || tapX > rect.left + rect.width || tapY < rect.top || tapY > rect.top + rect.height) {
        return null
    }
    val vx = (tapX - rect.left) / rect.width * videoWidthPx
    val vy = (tapY - rect.top) / rect.height * videoHeightPx
    return vx to vy
}
