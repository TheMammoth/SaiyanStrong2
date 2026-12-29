package com.zudon.app.presentation.screens.barpath

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zudon.app.presentation.components.MangaIconButton
import kotlinx.coroutines.delay
import java.io.File

/** The trimmed part of a video, playing in a loop without sound: what the user pauses to pick a picture. */
@Stable
internal class LoopingClip(val player: ExoPlayer, private val rangeStartMs: Long, private val rangeEndMs: Long) {
    private var playbackMs by mutableLongStateOf(0L)
    private var durationMs by mutableLongStateOf(0L)
    var isPlaying by mutableStateOf(false)
        private set

    private val rangeSpan: Long get() = ((if (rangeEndMs > 0) rangeEndMs else durationMs) - rangeStartMs).coerceAtLeast(0L)

    val fraction: Float get() = rangeSpan.let { if (it > 0L) (playbackMs - rangeStartMs).toFloat() / it else 0f }

    fun scrubTo(fraction: Float) {
        val span = rangeSpan
        if (span <= 0L) return
        player.pause()
        val target = rangeStartMs + (fraction * span).toLong()
        player.seekTo(target)
        playbackMs = target
    }

    suspend fun follow() {
        while (true) {
            durationMs = player.duration.coerceAtLeast(0L)
            val end = if (rangeEndMs > 0) rangeEndMs else durationMs
            // Loop inside the trim range.
            if (end > 0 && (player.currentPosition >= end || player.currentPosition < rangeStartMs - 150)) {
                player.seekTo(rangeStartMs)
            }
            playbackMs = player.currentPosition
            isPlaying = player.isPlaying
            delay(16)
        }
    }
}

/** [rangeStartMs] to [rangeEndMs] = the trim range: playback and scrubbing stay inside it. End 0 = to the end. */
@Composable
internal fun rememberLoopingClip(videoPath: String, rangeStartMs: Long, rangeEndMs: Long): LoopingClip {
    val context = LocalContext.current
    val clip = remember {
        val player = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ALL // loop for review
            volume = 0f
            playWhenReady = true
            prepare()
            if (rangeStartMs > 0) seekTo(rangeStartMs)
        }
        LoopingClip(player, rangeStartMs, rangeEndMs)
    }
    DisposableEffect(clip) { onDispose { clip.player.release() } }
    LaunchedEffect(clip) { clip.follow() }
    return clip
}

/** The whole picture, never cut off, so it matches [screenToVideoPx]. */
@OptIn(UnstableApi::class)
@Composable
internal fun LoopingClipPicture(clip: LoopingClip) = AndroidView(
    // RESIZE_MODE_FIT = aspect-preserving letterbox, matching screenToVideoPx.
    factory = {
        PlayerView(it).apply {
            player = clip.player
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    },
    modifier = Modifier.fillMaxSize()
)

/** Play or pause, and the line. */
@Composable
internal fun LoopingClipControls(clip: LoopingClip) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        MangaIconButton(
            if (clip.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (clip.isPlaying) "Pause" else "Play",
            onClick = { if (clip.player.isPlaying) clip.player.pause() else clip.player.play() }, seed = "play"
        )
        ScrubLine(fraction = { clip.fraction }, onScrub = clip::scrubTo, modifier = Modifier.weight(1f))
    }
