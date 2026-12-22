package com.saiyanstrong.presentation.screens.barpath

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
import java.io.File

/**
 * RESULTS: the analysed video with the bar path drawn in the CURRENT frame's coordinates (reference
 * points through that frame's inverse homography — see [overlaySegments]), concentric in the theme's
 * primary colour (6 px), eccentric in the secondary (4 px), and a live readout box. Under it the
 * stacked height / velocity charts share the time axis and follow playback.
 */
@OptIn(UnstableApi::class)
@Composable
fun SetResultPlayer(
    videoPath: String,
    videoWidthPx: Int,
    videoHeightPx: Int,
    samples: List<BarPathSample>,
    reps: List<RepMetrics>,
    /** The trim range (ms): playback loops inside it. End 0 = to the end. */
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    /** RED hides speed/height (readout + charts); AMBER marks them "est.". */
    level: ConfidenceLevel = ConfidenceLevel.GREEN,
    /** Original-video time of this file's t = 0 (a saved clip keeps only the trimmed part). The
     * samples, reps and trim range stay in original-video time. */
    timeOffsetMs: Long = 0L,
) {
    val context = LocalContext.current
    val exoPlayer = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
            if (trimStartMs - timeOffsetMs > 0) seekTo(trimStartMs - timeOffsetMs)
        }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }

    var playbackMs by remember { mutableStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(exoPlayer) {
        while (true) {
            val pos = exoPlayer.currentPosition + timeOffsetMs
            if (trimEndMs > 0 && (pos >= trimEndMs || pos < trimStartMs - 150)) {
                exoPlayer.seekTo((trimStartMs - timeOffsetMs).coerceAtLeast(0L))
            }
            playbackMs = exoPlayer.currentPosition + timeOffsetMs
            kotlinx.coroutines.delay(16)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val aspect = if (videoWidthPx > 0 && videoHeightPx > 0) videoWidthPx.toFloat() / videoHeightPx else 9f / 16f

    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().heightIn(max = 460.dp).aspectRatio(aspect, matchHeightConstraintsFirst = true)
                .align(Alignment.CenterHorizontally).background(MatteBlack)
        ) {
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
            Canvas(Modifier.fillMaxSize()) {
                val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
                val sx = rect.width / videoWidthPx
                val sy = rect.height / videoHeightPx
                clipRect(rect.left, rect.top, rect.left + rect.width, rect.top + rect.height) {
                overlaySegments(samples, reps, playbackMs, videoWidthPx, videoHeightPx).forEach { seg ->
                    val concentric = seg.phase == PathPhase.CONCENTRIC
                    drawLine(
                        color = if (concentric) primary else secondary,
                        start = Offset(rect.left + seg.x0.toFloat() * sx, rect.top + seg.y0.toFloat() * sy),
                        end = Offset(rect.left + seg.x1.toFloat() * sx, rect.top + seg.y1.toFloat() * sy),
                        strokeWidth = if (concentric) 6f else 4f,
                        cap = StrokeCap.Round
                    )
                }
                }
            }
            LiveReadoutBox(readoutAt(playbackMs, reps), level, Modifier.align(Alignment.TopEnd).padding(8.dp))
            TextButton(
                onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play(); playing = exoPlayer.playWhenReady },
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Text(if (playing) "❚❚ PAUSE" else "▶ PLAY", color = primary, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        }
        if (level == ConfidenceLevel.RED) {
            Text(
                "Height and speed charts hidden — $REASON_PHONE_MOVED.", color = DangerRed.copy(alpha = 0.85f),
                fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp)
            )
        } else {
            HeightVelocityCharts(
                reps = reps, currentMs = playbackMs, estimated = level == ConfidenceLevel.AMBER,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
        }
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
            ReadoutLine("Peak", "${formatSpeed(rep.peakVelocity.velocityMs)} m/s")
            ReadoutLine("ROM", "%.0f cm".format(rep.romCm))
        }
        if (level == ConfidenceLevel.AMBER) {
            Text("est.", color = PowerAmber, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ReadoutLine(label: String, value: String) {
    Text(
        "$label  $value", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp,
        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold
    )
}
