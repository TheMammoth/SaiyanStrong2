package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.REASON_PHONE_MOVED
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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

    fun togglePlay() {
        rangeEndMs = null
        if (player.isPlaying) player.pause() else player.play()
        playing = player.playWhenReady
    }

    fun cycleSpeed() {
        speed = nextPlaybackSpeed(speed)
        player.setPlaybackSpeed(speed)
    }

    /** Pauses and moves [frames] frames (negative = back), staying inside the trim range. */
    fun step(frames: Int, frameMs: Long) {
        rangeEndMs = null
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
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo((range.first - timeOffsetMs).coerceAtLeast(0L))
        rangeEndMs = range.last
        player.play()
        playing = true
    }

    /** Called every frame: loop inside the trim range, stop at the end of a rep range. */
    internal fun tick() {
        val pos = player.currentPosition + timeOffsetMs
        val stop = rangeEndMs
        if (stop != null && pos >= stop) {
            player.pause()
            playing = false
            rangeEndMs = null
        } else if (stop == null && trimEndMs > 0 && (pos >= trimEndMs || pos < trimStartMs - 150)) {
            player.seekTo((trimStartMs - timeOffsetMs).coerceAtLeast(0L))
        }
        positionMs = player.currentPosition + timeOffsetMs
    }
}

/** The result video's player, released with the composition. */
@OptIn(UnstableApi::class)
@Composable
fun rememberResultPlayback(videoPath: String, trimStartMs: Long, trimEndMs: Long, timeOffsetMs: Long): ResultPlayback {
    val context = LocalContext.current
    val playback = remember(videoPath) {
        val player = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
            if (trimStartMs - timeOffsetMs > 0) seekTo(trimStartMs - timeOffsetMs)
        }
        ResultPlayback(player, timeOffsetMs, trimStartMs, trimEndMs)
    }
    DisposableEffect(playback) { onDispose { playback.player.release() } }
    LaunchedEffect(playback) {
        while (true) {
            playback.tick()
            kotlinx.coroutines.delay(16)
        }
    }
    return playback
}

/**
 * The analysed video with the bar path drawn in the CURRENT frame's coordinates (reference points
 * through that frame's inverse homography — see [overlaySegments]): concentric in the theme's
 * primary colour (3 dp), eccentric in the secondary (2 dp), a small dot on the bar, and the live
 * readout box (top-end) when [showReadout].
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
    /** Lift coloured by bar speed (red = slow → green = fast), lowering thin grey. Off on RED (speed unknown). */
    colorBySpeed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val playbackMs = playback.positionMs
    Box(modifier.background(MatteBlack)) {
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
        if (showReadout) {
            LiveReadoutBox(readoutAt(playbackMs, reps), level, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp, top = 56.dp))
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
