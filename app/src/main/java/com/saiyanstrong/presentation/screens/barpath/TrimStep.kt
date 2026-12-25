package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.VideoColors
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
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
@kotlin.OptIn(ExperimentalMaterial3Api::class)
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

    val duration = durationMs.coerceAtLeast(1L).toFloat()

    Column(Modifier.fillMaxSize().background(MatteBlack).padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TRIM TO THE LIFT", style = SaiyanType.Title, color = TextHigh, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            if (onNewVideo != null) NewVideoButton(onNewVideo)
        }
        Text(
            "Drag the handles so only the set is left — a shorter clip analyses faster.",
            color = TextMuted, fontSize = 13.sp
        )
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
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
        Spacer(Modifier.height(12.dp))

        // Timeline strip: thumbnails with the parts outside the range dimmed.
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(ArmorShapeSmall)
                .background(SaiyanGray).border(1.dp, PowerAmber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
        ) {
            Row(Modifier.fillMaxSize()) {
                thumbnails.forEach { bitmap ->
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(), contentDescription = null,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val left = size.width * (startMs / duration)
                val right = size.width * (endMs / duration)
                val shade = Color.Black.copy(alpha = 0.65f)
                drawRect(shade, Offset.Zero, Size(left, size.height))
                drawRect(shade, Offset(right, 0f), Size(size.width - right, size.height))
                drawRect(VideoColors.Orange, Offset(left, 0f), Size(3.dp.toPx(), size.height))
                drawRect(VideoColors.Orange, Offset(right - 3.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
            }
        }
        RangeSlider(
            value = (startMs / duration)..(endMs / duration),
            onValueChange = { range ->
                val newStart = (range.start * duration).toLong()
                val newEnd = (range.endInclusive * duration).toLong()
                exoPlayer.pause()
                // Show the frame at the handle that moved.
                exoPlayer.seekTo(if (newStart != startMs) newStart else newEnd)
                onRangeChanged(newStart, newEnd)
            },
            onValueChangeFinished = { exoPlayer.seekTo(rangeStart); exoPlayer.play() },
            colors = SliderDefaults.colors(
                thumbColor = PowerAmber, activeTrackColor = PowerAmber,
                inactiveTrackColor = TextHigh.copy(alpha = 0.2f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            trimLengthLabel(startMs, endMs, durationMs), color = NeonGreen, fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        if (isAutoTrimming) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { autoTrimProgress }, color = PowerAmber, trackColor = SaiyanGray,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Scanning for the lift…", color = PowerAmber, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        message?.let {
            Text(it, color = PowerAmber, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onAuto, enabled = !isAutoTrimming, modifier = Modifier.weight(1f)) {
                Text("⚡ Auto", color = PowerAmber, fontWeight = FontWeight.Black)
            }
            SaiyanButton(onClick = onNext, modifier = Modifier.weight(1f)) {
                Text("Next", fontWeight = FontWeight.Black)
            }
        }
    }
}

private const val SEEK_TOLERANCE_MS = 150L
