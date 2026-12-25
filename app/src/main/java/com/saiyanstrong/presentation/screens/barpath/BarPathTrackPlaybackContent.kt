package com.saiyanstrong.presentation.screens.barpath

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import java.io.File

/**
 * The frame scrubber: the video plays and loops; the user pauses near the start and taps the plate, anywhere on
 * it ([onSegmentTap], tap already in video-pixel space). The app finds the plate and its centre. Reuses
 * [screenToVideoPx] (RESIZE_MODE_FIT letterbox) for the tap mapping.
 */
@OptIn(UnstableApi::class)
@Composable
fun BarPathTrackPlaybackContent(
    videoPath: String,
    videoWidthPx: Int,
    videoHeightPx: Int,
    errorMessage: String?,
    /** The plate at the tap is being looked for. */
    isFindingPlate: Boolean,
    onSegmentTap: (videoX: Float, videoY: Float, atMs: Long) -> Unit,
    /** The trim range (ms): playback and scrubbing stay inside it. End 0 = to the end. */
    rangeStartMs: Long = 0L,
    rangeEndMs: Long = 0L,
    /** Back to the trim step (null = no back button). */
    onBack: (() -> Unit)? = null,
    /** Null = no such button. */
    onNewVideo: (() -> Unit)? = null,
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

    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader("Tap the plate", onBack = onBack?.let { { exoPlayer.pause(); it() } }) {
            if (onNewVideo != null) NewVideoButton({ exoPlayer.pause(); onNewVideo() }, Modifier.padding(end = 12.dp))
        }
        VideoStepLayout(
            top = { Text("Pause near the start, then tap the plate, anywhere on it", style = SaiyanType.Body, color = colors.ink) },
            picture = { modifier ->
                Box(
                    modifier.pictureFrame()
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
                    if (isFindingPlate) Column(
                        Modifier.align(Alignment.Center).background(colors.paper).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = colors.ink)
                        Text("Finding the plate…", style = SaiyanType.Body, color = colors.ink)
                    }
                    else errorMessage?.let { WarningBox(it, "tap message", Modifier.align(Alignment.BottomCenter).padding(8.dp)) }
                }
            },
            middle = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MangaIconButton(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (isPlaying) "Pause" else "Play",
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }, seed = "play"
                    )
                    ScrubLine(
                        fraction = { if (rangeSpan > 0L) (playbackMs - rangeStartMs).toFloat() / rangeSpan else 0f },
                        onScrub = { fraction ->
                            if (rangeSpan > 0L) {
                                exoPlayer.pause()
                                val target = rangeStartMs + (fraction * rangeSpan).toLong()
                                exoPlayer.seekTo(target)
                                playbackMs = target
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        )
    }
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
