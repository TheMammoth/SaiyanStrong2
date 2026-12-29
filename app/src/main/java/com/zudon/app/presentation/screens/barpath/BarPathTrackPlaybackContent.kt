package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/**
 * The frame scrubber: the video plays and loops; the user pauses near the start and taps the plate, anywhere on
 * it ([onSegmentTap], tap already in video-pixel space). The app finds the plate and its centre. Reuses
 * [screenToVideoPx] (RESIZE_MODE_FIT letterbox) for the tap mapping.
 */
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
    val clip = rememberLoopingClip(videoPath, rangeStartMs, rangeEndMs)
    val exoPlayer = clip.player
    var boxSize by remember { mutableStateOf(Size.Zero) }

    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader("Tap the plate", onBack = onBack?.let { { exoPlayer.pause(); it() } }) {
            if (onNewVideo != null) NewVideoButton({ exoPlayer.pause(); onNewVideo() }, Modifier.padding(end = 12.dp))
        }
        VideoStepLayout(
            top = { Text("Pause near the start, then tap the plate, anywhere on it", style = ZudonType.Body, color = colors.ink) },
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
                    LoopingClipPicture(clip)
                    if (isFindingPlate) Column(
                        Modifier.align(Alignment.Center).background(colors.paper).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = colors.ink)
                        Text("Finding the plate…", style = ZudonType.Body, color = colors.ink)
                    }
                    else errorMessage?.let { WarningBox(it, "tap message", Modifier.align(Alignment.BottomCenter).padding(8.dp)) }
                }
            },
            middle = { LoopingClipControls(clip) }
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
