package com.saiyanstrong.presentation.screens.barpath

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import java.io.File
import java.util.Locale

/** "4.2 s of 17.0 s" — the selected length out of the whole video. */
internal fun trimLengthLabel(startMs: Long, endMs: Long, durationMs: Long): String =
    String.format(Locale.US, "%.1f s of %.1f s", (endMs - startMs).coerceAtLeast(0L) / 1000.0, durationMs / 1000.0)

/**
 * TRIM: pick the part of the video to analyse. The preview loops inside the range; dragging a handle
 * pauses and shows that frame. AUTO suggests a range from a quick motion pass; NEXT goes on to the
 * plate tap (only frames inside the range from here on).
 */
@OptIn(UnstableApi::class)
@Composable
fun TrimStep(
    videoPath: String,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    thumbnails: List<Bitmap?>,
    isAutoTrimming: Boolean,
    autoTrimProgress: Float,
    message: String?,
    onRangeChanged: (startMs: Long, endMs: Long) -> Unit,
    onAuto: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    /** Null = no such button. */
    onNewVideo: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val exoPlayer = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_OFF
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }

    // Loop playback inside the selected range.
    val rangeStart by rememberUpdatedState(startMs)
    val rangeEnd by rememberUpdatedState(endMs)
    LaunchedEffect(exoPlayer) {
        while (true) {
            val pos = exoPlayer.currentPosition
            if (exoPlayer.isPlaying && (pos >= rangeEnd || pos < rangeStart - SEEK_TOLERANCE_MS)) exoPlayer.seekTo(rangeStart)
            if (exoPlayer.playbackState == Player.STATE_ENDED) { exoPlayer.seekTo(rangeStart); exoPlayer.play() }
            kotlinx.coroutines.delay(30)
        }
    }

    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader("Trim to the lift", onBack = onBack) {
            if (onNewVideo != null) NewVideoButton(onNewVideo, Modifier.padding(end = 12.dp))
        }
        VideoStepLayout(
            top = { Text("Keep only the set. A shorter clip is analysed faster.", style = SaiyanType.Body, color = colors.ink) },
            picture = { modifier ->
                Box(modifier.pictureFrame().background(Color.Black)) {
                    AndroidView(
                        factory = {
                            PlayerView(it).apply {
                                player = exoPlayer
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            },
            middle = {
                TrimStrip(
                    thumbnails, startMs, endMs, durationMs,
                    onMove = { handle, toMs ->
                        val (newStart, newEnd) = movedTrim(handle, toMs, startMs, endMs, durationMs)
                        exoPlayer.pause()
                        // Show the frame at the handle that moves.
                        exoPlayer.seekTo(if (handle == TrimHandle.START) newStart else newEnd)
                        onRangeChanged(newStart, newEnd)
                    },
                    onMoveEnd = { exoPlayer.seekTo(rangeStart); exoPlayer.play() },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    trimLengthLabel(startMs, endMs, durationMs), style = SaiyanType.MovingNumber, color = colors.ink,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
                if (isAutoTrimming) {
                    ProgressBar(autoTrimProgress, Modifier.fillMaxWidth())
                    Text("Scanning for the lift…", style = SaiyanType.Body, color = colors.ink)
                }
                message?.let { WarningBox(it, "trim message") }
            },
            main = {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Auto trim", onAuto, Modifier.weight(1f).fillMaxHeight(), enabled = !isAutoTrimming)
                    MangaButton("Next", onNext, Modifier.weight(1f).fillMaxHeight())
                }
            }
        )
    }
}

private const val SEEK_TOLERANCE_MS = 150L
