package com.zudon.app.presentation.screens.barpath

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.media3.exoplayer.SeekParameters
import com.zudon.app.presentation.theme.LocalManga
import java.io.File

/**
 * Owns the result video's ExoPlayer: position (original-video ms), loop inside the trim range,
 * speed, frame steps and "play only this range" (one rep). Shared by the video surface and the
 * details sheet's charts (playback cursor).
 */
@Stable
class ResultPlayback internal constructor(
    val player: ExoPlayer,
    private val timeOffsetMs: Long,
    private val trimStartMs: Long,
    private val trimEndMs: Long,
) {
    /** Current position, original-video ms. */
    var positionMs by mutableLongStateOf(0L)
        internal set
    var playing by mutableStateOf(true)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    /** End (original ms) of a "play this rep" range; reaching it pauses. */
    private var rangeEndMs: Long? = null
    /** Where the scrub bar was moved to; sent to the player once it's done with the seek before. */
    private var pendingSeekMs: Long? = null

    /** The "Save video" page: only this part plays, over and over, at normal speed. */
    private var loop: LongRange? = null

    /** The part that plays (original ms): the trimmed part, or the whole video. */
    val rangeMs: LongRange
        get() {
            val end = if (trimEndMs > 0) trimEndMs else player.duration.coerceAtLeast(0L) + timeOffsetMs
            return trimStartMs..maxOf(end, trimStartMs)
        }

    fun togglePlay() {
        rangeEndMs = null
        if (player.isPlaying) player.pause() else player.play()
        playing = player.playWhenReady
    }

    fun cycleSpeed() {
        speed = nextPlaybackSpeed(speed)
        player.setPlaybackSpeed(speed)
    }

    /** Plays only [range] (original ms), over and over, at 1×; null = back to the whole part and the chosen speed. */
    fun loopOver(range: LongRange?) {
        loop = range
        player.setPlaybackSpeed(if (range == null) speed else 1f)
        if (range == null) return
        rangeEndMs = null
        pendingSeekMs = null
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo((range.first - timeOffsetMs).coerceAtLeast(0L))
        player.play()
        playing = true
    }

    /** Lets go of the video decoder while the video is being made, and takes it back after. */
    fun hold(on: Boolean) {
        if (on) player.stop() else if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }

    /** Pauses and goes to [ms] (original ms), staying inside the part that plays. */
    fun scrubTo(ms: Long) {
        rangeEndMs = null
        player.pause()
        playing = false
        val target = ms.coerceIn(rangeMs)
        pendingSeekMs = target
        positionMs = target
    }

    /** Puts a new player back where the old one was (the phone was turned). */
    internal fun restore(ms: Long, wasPlaying: Boolean, oldSpeed: Float) {
        speed = oldSpeed
        player.setPlaybackSpeed(oldSpeed)
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo((ms - timeOffsetMs).coerceAtLeast(0L))
        player.playWhenReady = wasPlaying
        playing = wasPlaying
        positionMs = ms
    }

    /** Pauses and moves [frames] frames (negative = back), staying inside the trim range. */
    fun step(frames: Int, frameMs: Long) {
        rangeEndMs = null
        pendingSeekMs = null
        player.pause()
        playing = false
        val end = if (trimEndMs > 0) trimEndMs else Long.MAX_VALUE
        val target = (positionMs + frames * frameMs).coerceIn(trimStartMs, end)
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo((target - timeOffsetMs).coerceAtLeast(0L))
        positionMs = target
    }

    /** Seeks to [range].first and plays until [range].last, then pauses. */
    fun playRange(range: LongRange) {
        pendingSeekMs = null
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo((range.first - timeOffsetMs).coerceAtLeast(0L))
        rangeEndMs = range.last
        player.play()
        playing = true
    }

    /** Called every frame: loop inside the trim range, stop at the end of a rep range. */
    internal fun tick() {
        pendingSeekMs?.let { target ->
            // One seek at a time, or the picture would only move after the finger stops.
            if (player.playbackState == Player.STATE_BUFFERING) return
            pendingSeekMs = null
            player.setSeekParameters(SeekParameters.EXACT)
            player.seekTo((target - timeOffsetMs).coerceAtLeast(0L))
            return
        }
        val pos = player.currentPosition + timeOffsetMs
        val stop = rangeEndMs
        val looped = loop
        if (looped != null) {
            if (player.playbackState == Player.STATE_READY && (pos >= looped.last || pos < looped.first - 150)) {
                player.seekTo((looped.first - timeOffsetMs).coerceAtLeast(0L))
            }
            positionMs = player.currentPosition + timeOffsetMs
            return
        }
        if (stop != null && pos >= stop) {
            player.pause()
            playing = false
            rangeEndMs = null
        } else if (stop == null && playing && trimEndMs > 0 && (pos >= trimEndMs || pos < trimStartMs - 150)) {
            player.seekTo((trimStartMs - timeOffsetMs).coerceAtLeast(0L))
        }
        positionMs = player.currentPosition + timeOffsetMs
    }
}

private class PlaybackPlace(var positionMs: Long? = null, var playing: Boolean = true, var speed: Float = 1f)

private val PlaybackPlaceSaver = listSaver<PlaybackPlace, Any>(
    save = { place -> place.positionMs?.let { listOf(it, place.playing, place.speed) } ?: emptyList() },
    restore = { if (it.isEmpty()) PlaybackPlace() else PlaybackPlace(it[0] as Long, it[1] as Boolean, it[2] as Float) }
)

/** The result video's player, released with the composition. */
@OptIn(UnstableApi::class)
@Composable
fun rememberResultPlayback(videoPath: String, trimStartMs: Long, trimEndMs: Long, timeOffsetMs: Long): ResultPlayback {
    val context = LocalContext.current
    // Position, playing and speed, so turning the phone doesn't start the video again. Not Compose state: written every frame.
    val place = rememberSaveable(videoPath, trimStartMs, trimEndMs, saver = PlaybackPlaceSaver) { PlaybackPlace() }
    val playback = remember(videoPath) {
        val player = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
            if (trimStartMs - timeOffsetMs > 0) seekTo(trimStartMs - timeOffsetMs)
        }
        ResultPlayback(player, timeOffsetMs, trimStartMs, trimEndMs).apply {
            place.positionMs?.let { restore(it, place.playing, place.speed) }
        }
    }
    DisposableEffect(playback) { onDispose { playback.player.release() } }
    LaunchedEffect(playback) {
        while (true) {
            playback.tick()
            place.positionMs = playback.positionMs
            place.playing = playback.playing
            place.speed = playback.speed
            kotlinx.coroutines.delay(16)
        }
    }
    return playback
}

/**
 * The analysed video with everything [painter] draws on the frame being shown: the bar path in that frame's
 * coordinates (see [overlaySegments]), the label and the numbers box. [hasCloseButton] keeps the label clear of
 * the button in the corner of the screen and the text at a readable size; without it the picture is exactly
 * what the exported video looks like. The numbers can be dragged with [onMoveNumbers] (null in it = the
 * automatic place); [showsMoveHint] says so next to them, for a few seconds or until the first drag.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun ResultVideoSurface(
    playback: ResultPlayback,
    painter: OverlayPainter,
    hasCloseButton: Boolean,
    modifier: Modifier = Modifier,
    onMoveNumbers: ((NumbersPlace?) -> Unit)? = null,
    showsMoveHint: Boolean = false,
    onMoveHintSeen: () -> Unit = {},
) {
    val scene = painter.scene
    val density = LocalDensity.current
    val minTextPx = if (hasCloseButton) with(density) { MIN_TEXT_SP.sp.toPx() } else 0f
    val closeCornerPx = if (hasCloseButton) with(density) { CLOSE_CORNER_DP.dp.toPx() } else 0f
    var surface by remember { mutableStateOf(IntSize.Zero) }
    val moved = remember { NumbersDrag() }
    // The new place has arrived in the painter.
    LaunchedEffect(painter) { if (!moved.isDragging) moved.place = null }
    val findLayout = {
        val picture = computeFittedVideoRect(surface.width.toFloat(), surface.height.toFloat(), scene.videoWidthPx, scene.videoHeightPx)
        painter.numbersLayout(picture, minTextPx, closeCornerPx)
    }
    val latestLayout by rememberUpdatedState(findLayout)
    val latestScene by rememberUpdatedState(scene)
    val latestOnMove by rememberUpdatedState(onMoveNumbers)
    val latestOnStart by rememberUpdatedState { if (showsMoveHint) onMoveHintSeen() }
    val canMove = onMoveNumbers != null
    val placeNow = { moved.place ?: latestScene.numbersPlace }
    Box(modifier.background(LocalManga.current.paper)) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    setKeepContentOnPlayerReset(true) // the preview keeps its picture while the video is made
                    player = playback.player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize()
        )
        Canvas(
            Modifier.fillMaxSize().onSizeChanged { surface = it }
                .semantics { scene.label?.let { contentDescription = it } }
                .pointerInput(canMove) {
                    if (canMove) moveNumbers(moved, { latestLayout() }, placeNow, { latestOnStart() }, { latestOnMove?.invoke(it) })
                }
        ) {
            val picture = computeFittedVideoRect(size.width, size.height, scene.videoWidthPx, scene.videoHeightPx)
            painter.draw(
                drawContext.canvas.nativeCanvas, picture, playback.positionMs,
                minTextPx = minTextPx, closeCornerPx = closeCornerPx,
                numbersPlace = moved.place ?: scene.numbersPlace, isDragged = moved.isDragging
            )
        }
        val layout = if (onMoveNumbers != null) findLayout() else null
        if (layout != null && onMoveNumbers != null) {
            NumbersHandle(layout, placeNow, onMoveNumbers)
            if (showsMoveHint && !moved.isDragging) {
                MoveHint(layout, placeNow, surface)
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(MOVE_HINT_MS)
                    onMoveHintSeen()
                }
            }
        }
    }
}

/** Text over the video is never smaller than this on the result screen. */
private const val MIN_TEXT_SP = 12f
