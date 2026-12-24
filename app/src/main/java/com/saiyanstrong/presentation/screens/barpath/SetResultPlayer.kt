package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.REASON_PHONE_MOVED
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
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
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.PowerAmber
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Color
import androidx.media3.exoplayer.SeekParameters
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
 * The analysed video with the bar path drawn in the CURRENT frame's coordinates (reference points
 * through that frame's inverse homography — see [overlaySegments]): concentric in the theme's
 * primary colour (3 dp), eccentric in the secondary (2 dp), a small dot on the bar, and the live
 * readout box when [showReadout], at the top on the side given by [readoutOnLeft]. [label] and the box stay
 * inside the picture, clear of the close button in the corner of the screen.
 */
@OptIn(UnstableApi::class)
@Composable
fun ResultVideoSurface(
    playback: ResultPlayback,
    videoWidthPx: Int,
    videoHeightPx: Int,
    samples: List<BarPathSample>,
    reps: List<RepMetrics>,
    /** RED hides speed/height in the readout; AMBER marks it "est.". */
    level: ConfidenceLevel,
    showReadout: Boolean,
    readoutOnLeft: Boolean = true,
    /** Lift coloured by bar speed (red = slow → green = fast), lowering thin grey. Off on RED (speed unknown). */
    colorBySpeed: Boolean = false,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit = {},
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val playbackMs = playback.positionMs
    BoxWithConstraints(modifier.background(MatteBlack)) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = playback.player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Canvas(Modifier.fillMaxSize()) {
            val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
            val sx = rect.width / videoWidthPx
            val sy = rect.height / videoHeightPx
            clipRect(rect.left, rect.top, rect.left + rect.width, rect.top + rect.height) {
                val segments = overlaySegments(samples, reps, playbackMs, videoWidthPx, videoHeightPx)
                val bySpeed = colorBySpeed && level != ConfidenceLevel.RED
                segments.forEach { seg ->
                    val concentric = seg.phase == PathPhase.CONCENTRIC
                    val color = when {
                        !bySpeed -> if (concentric) primary else secondary
                        concentric -> Color(speedColorArgb(seg.speedMs, seg.repPeakMs))
                        else -> Color.Gray
                    }
                    val width = when {
                        concentric -> 3.dp.toPx()
                        bySpeed -> 1.5.dp.toPx()
                        else -> 2.dp.toPx()
                    }
                    drawLine(
                        color = color,
                        start = Offset(rect.left + seg.x0.toFloat() * sx, rect.top + seg.y0.toFloat() * sy),
                        end = Offset(rect.left + seg.x1.toFloat() * sx, rect.top + seg.y1.toFloat() * sy),
                        strokeWidth = width,
                        cap = StrokeCap.Round
                    )
                }
                segments.lastOrNull()?.let { last ->
                    val dot = Offset(rect.left + last.x1.toFloat() * sx, rect.top + last.y1.toFloat() * sy)
                    drawCircle(TextHigh, radius = 5.dp.toPx(), center = dot)
                    drawCircle(primary, radius = 3.5.dp.toPx(), center = dot)
                }
            }
        }
        val place = pictureOverlayPlace(computeFittedVideoRect(maxWidth.value, maxHeight.value, videoWidthPx, videoHeightPx))
        Column(
            Modifier.padding(start = place.left.dp, top = place.top.dp).width(place.width.dp),
            verticalArrangement = Arrangement.spacedBy(OVERLAY_INSET_DP.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = place.labelIndent.dp).heightIn(min = place.labelMinHeight.dp),
                verticalAlignment = Alignment.CenterVertically
            ) { label() }
            if (showReadout) {
                LiveReadoutBox(readoutAt(playbackMs, reps), level, Modifier.align(if (readoutOnLeft) Alignment.Start else Alignment.End))
            }
        }
    }
}

/** The height / velocity charts for the details sheet (or the reason they're hidden). */
@Composable
fun ResultCharts(reps: List<RepMetrics>, currentMs: Long, level: ConfidenceLevel, modifier: Modifier = Modifier) {
    if (level == ConfidenceLevel.RED) {
        Text("Height and speed charts hidden — $REASON_PHONE_MOVED.", color = DangerRed.copy(alpha = 0.85f), fontSize = 13.sp, modifier = modifier)
    } else {
        HeightVelocityCharts(reps = reps, currentMs = currentMs, estimated = level == ConfidenceLevel.AMBER, modifier = modifier)
    }
}

@Composable
private fun LiveReadoutBox(readout: LiveReadout, level: ConfidenceLevel, modifier: Modifier = Modifier) {
    Column(
        modifier.background(MatteBlack.copy(alpha = 0.75f), RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        if (level == ConfidenceLevel.RED) {
            ReadoutLine("Path only", "")
            return@Column
        }
        ReadoutLine("Speed", readout.speedMs?.let { "${formatSpeed(it)} m/s" } ?: "—")
        ReadoutLine("Height", readout.heightCm?.let { "%.0f cm".format(it) } ?: "—")
        readout.finished?.let { rep ->
            ReadoutLine("Average", "${formatSpeed(rep.meanConcentricVelocityMs)} m/s")
            ReadoutLine("Peak (approx.)", "${formatSpeed(rep.peakVelocity.velocityMs)} m/s")
            ReadoutLine("ROM", "%.0f cm".format(rep.romCm))
        }
        if (level == ConfidenceLevel.AMBER) {
            Text("est.", color = PowerAmber, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ReadoutLine(label: String, value: String) {
    Text(
        "$label  $value", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold
    )
}
