package com.saiyanstrong.presentation.screens.barpath

import android.content.res.Configuration
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.REASON_PHONE_MOVED
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/** Clip A's colour (green ki) and clip B's (amber). */
private val ColorA = NeonGreen
private val ColorB = PowerAmber

/**
 * Two players on one clock: A drives, B follows on the shared lift-off-aligned timeline (re-synced
 * when it drifts > 40 ms). Loops over [window]; one speed for both.
 */
@Stable
class DuoPlayback internal constructor(
    private val playerA: ExoPlayer,
    private val playerB: ExoPlayer,
    private val a: DuoClip,
    private val repA: RepMetrics,
    private val b: DuoClip,
    private val repB: RepMetrics,
) {
    val window: LongRange = duoWindow(repA, repB)
    var relMs by mutableLongStateOf(window.first)
        private set
    var playing by mutableStateOf(true)
        private set
    var speed by mutableFloatStateOf(1f)
        private set

    private fun playerMs(clip: DuoClip, rep: RepMetrics, rel: Long) = (clipTimeAt(rel, rep) - clip.timeOffsetMs).coerceAtLeast(0L)

    fun seekTo(rel: Long) {
        val target = rel.coerceIn(window.first, window.last)
        playerA.setSeekParameters(SeekParameters.EXACT)
        playerB.setSeekParameters(SeekParameters.EXACT)
        playerA.seekTo(playerMs(a, repA, target))
        playerB.seekTo(playerMs(b, repB, target))
        relMs = target
    }

    fun togglePlay() {
        if (playing) {
            playerA.pause(); playerB.pause()
        } else {
            playerA.play(); playerB.play()
        }
        playing = !playing
    }

    fun cycleSpeed() {
        speed = nextPlaybackSpeed(speed)
        playerA.setPlaybackSpeed(speed)
        playerB.setPlaybackSpeed(speed)
    }

    internal fun playerFor(isA: Boolean): ExoPlayer = if (isA) playerA else playerB

    fun release() {
        playerA.release()
        playerB.release()
    }

    internal fun tick() {
        val rel = playerA.currentPosition + a.timeOffsetMs - repA.liftOffMs
        if (rel > window.last || rel < window.first - 150) {
            seekTo(window.first)
            return
        }
        val targetB = playerMs(b, repB, rel)
        if (abs(playerB.currentPosition - targetB) > SYNC_TOLERANCE_MS) {
            playerB.setSeekParameters(SeekParameters.EXACT)
            playerB.seekTo(targetB)
        }
        relMs = rel
    }

    private companion object {
        const val SYNC_TOLERANCE_MS = 40L
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun rememberDuoPlayback(a: DuoClip, repA: RepMetrics, b: DuoClip, repB: RepMetrics): DuoPlayback {
    val context = LocalContext.current
    val playback = remember(a, repA, b, repB) {
        fun player(clip: DuoClip) = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(clip.videoPath))))
            volume = 0f
            playWhenReady = true
            prepare()
        }
        DuoPlayback(player(a), player(b), a, repA, b, repB).also { it.seekTo(it.window.first) }
    }
    DisposableEffect(playback) { onDispose { playback.release() } }
    LaunchedEffect(playback) {
        while (true) {
            playback.tick()
            kotlinx.coroutines.delay(16)
        }
    }
    return playback
}

@Composable
fun DuoCompareScreen(onBack: () -> Unit, viewModel: DuoCompareViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val a = state.a
    val b = state.b
    Box(Modifier.fillMaxSize().background(MatteBlack)) {
        when {
            state.error != null -> DuoMessage(state.error!!, onBack)
            a == null || b == null -> DuoMessage("Loading…", onBack)
            else -> DuoContent(a, a.reps[state.repA], state.repA, b, b.reps[state.repB], state.repB, onBack)
        }
    }
}

@Composable
private fun DuoMessage(text: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
        Text(text, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 24.dp))
    }
}

@Composable
private fun DuoContent(
    a: DuoClip, repA: RepMetrics, repIndexA: Int,
    b: DuoClip, repB: RepMetrics, repIndexB: Int,
    onBack: () -> Unit,
) {
    val playback = rememberDuoPlayback(a, repA, b, repB)
    var showGhost by remember { mutableStateOf(true) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val sameClip = a.videoPath == b.videoPath
    val labelA = "A · ${a.label} · Rep ${repIndexA + 1}"
    val labelB = if (sameClip) "B · Rep ${repIndexB + 1}" else "B · ${b.label} · Rep ${repIndexB + 1}"

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
            Text("DUO", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 18.sp)
        }
        val playerHeight = if (landscape) 240.dp else 260.dp
        if (landscape) {
            Row(Modifier.fillMaxWidth().height(playerHeight), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DuoPlayerView(playback, a, repA, ColorA, ghost = if (showGhost) b to repB else null, isA = true, modifier = Modifier.weight(1f).fillMaxSize())
                DuoPlayerView(playback, b, repB, ColorB, ghost = null, isA = false, modifier = Modifier.weight(1f).fillMaxSize())
            }
        } else {
            DuoPlayerView(playback, a, repA, ColorA, ghost = if (showGhost) b to repB else null, isA = true, modifier = Modifier.fillMaxWidth().height(playerHeight))
            Spacer(Modifier.height(4.dp))
            DuoPlayerView(playback, b, repB, ColorB, ghost = null, isA = false, modifier = Modifier.fillMaxWidth().height(playerHeight))
        }

        // Shared controls.
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = playback::togglePlay) {
                Icon(if (playback.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playback.playing) "Pause" else "Play", tint = Color.White)
            }
            Slider(
                value = playback.relMs.toFloat(),
                onValueChange = { playback.seekTo(it.toLong()) },
                valueRange = playback.window.first.toFloat()..playback.window.last.toFloat(),
                colors = SliderDefaults.colors(thumbColor = NeonGreen, activeTrackColor = NeonGreen),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = playback::cycleSpeed) { Text(speedLabel(playback.speed), color = NeonGreen, fontWeight = FontWeight.Black) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "%+.2f s from lift-off".format(playback.relMs / 1000.0), color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { showGhost = !showGhost }) {
                Text(if (showGhost) "GHOST PATH: ON" else "GHOST PATH: OFF", color = if (showGhost) ColorB else Color.White, fontSize = 12.sp)
            }
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            Legend(labelA, labelB)
            Spacer(Modifier.height(8.dp))
            val anyRed = a.level == ConfidenceLevel.RED || b.level == ConfidenceLevel.RED
            if (anyRed) {
                Text("Velocity chart hidden — $REASON_PHONE_MOVED.", color = DangerRed.copy(alpha = 0.85f), fontSize = 11.sp)
            } else {
                VelocityHeightChart(repA, repB, Modifier.fillMaxWidth().height(200.dp))
            }
            Spacer(Modifier.height(12.dp))
            DeltaTable(duoDeltas(repA, repB, a.level, b.level), estimated = a.level == ConfidenceLevel.AMBER || b.level == ConfidenceLevel.AMBER)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** One clip with its own rep path (up to the current time) and, on A, clip B's ghost path. */
@OptIn(UnstableApi::class)
@Composable
private fun DuoPlayerView(
    playback: DuoPlayback,
    clip: DuoClip,
    rep: RepMetrics,
    color: Color,
    ghost: Pair<DuoClip, RepMetrics>?,
    isA: Boolean,
    modifier: Modifier,
) {
    val playerKey = remember(playback, isA) { playback.playerFor(isA) }
    val clipMs = clipTimeAt(playback.relMs, rep)
    val ghostPoints = remember(clip, rep, ghost) {
        ghost?.let { (gClip, gRep) ->
            liftOffAnchor(clip.samples, rep)?.let { anchor ->
                ghostPath(gClip.samples, gRep, playback.window.last, gClip.metersPerPixel, anchor, clip.metersPerPixel)
            }
        }.orEmpty()
    }
    Box(modifier.background(Color.Black)) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = playerKey
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Canvas(Modifier.fillMaxSize()) {
            if (clip.widthPx <= 0 || clip.heightPx <= 0) return@Canvas
            val rect = computeFittedVideoRect(size.width, size.height, clip.widthPx, clip.heightPx)
            val sx = rect.width / clip.widthPx
            val sy = rect.height / clip.heightPx
            fun screen(x: Double, y: Double) = Offset(rect.left + x.toFloat() * sx, rect.top + y.toFloat() * sy)
            clipRect(rect.left, rect.top, rect.left + rect.width, rect.top + rect.height) {
                // Ghost first, under the clip's own path; shown in the CURRENT frame via its inverse homography.
                if (ghostPoints.isNotEmpty()) {
                    val inverse = sampleAt(clip.samples, clipMs)?.homography?.let { invertHomography(it) }
                    var prev: Offset? = null
                    ghostPoints.filter { it.relMs <= playback.relMs }.forEach { g ->
                        val p = if (g.valid) {
                            val (x, y) = inverse?.let { applyHomography(it, g.x, g.y) } ?: (g.x to g.y)
                            screen(x, y)
                        } else null
                        val from = prev
                        if (from != null && p != null) drawLine(ColorB.copy(alpha = 0.75f), from, p, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        prev = p
                    }
                }
                val segments = overlaySegments(clip.samples, listOf(rep), clipMs, clip.widthPx, clip.heightPx)
                segments.forEach { seg ->
                    val concentric = seg.phase == PathPhase.CONCENTRIC
                    drawLine(
                        if (concentric) color else Color.Gray, screen(seg.x0, seg.y0), screen(seg.x1, seg.y1),
                        strokeWidth = if (concentric) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round
                    )
                }
                segments.lastOrNull()?.let { last ->
                    val dot = screen(last.x1, last.y1)
                    drawCircle(Color.White, radius = 5.dp.toPx(), center = dot)
                    drawCircle(color, radius = 3.5.dp.toPx(), center = dot)
                }
            }
        }
        Text(
            if (isA) "A" else "B", color = color, fontWeight = FontWeight.Black, fontSize = 14.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(MatteBlack.copy(alpha = 0.6f)).padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun Legend(labelA: String, labelB: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(labelA to ColorA, labelB to ColorB).forEach { (text, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
            }
        }
    }
}

/** Velocity against bar height (lift only), both reps, with a direct label at each line's end. */
@Composable
private fun VelocityHeightChart(repA: RepMetrics, repB: RepMetrics, modifier: Modifier) {
    val seriesA = remember(repA) { velocityHeightSeries(repA) }
    val seriesB = remember(repB) { velocityHeightSeries(repB) }
    val measurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Text("VELOCITY vs BAR HEIGHT", color = axisColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Canvas(Modifier.fillMaxSize().padding(top = 4.dp).background(SaiyanGray)) {
            val all = seriesA + seriesB
            if (all.size < 2) return@Canvas
            val maxH = max(all.maxOf { it.first }, 1.0)
            val maxV = max(all.maxOf { it.second }, 0.1)
            val left = 36.dp.toPx(); val bottom = size.height - 18.dp.toPx(); val right = size.width - 18.dp.toPx(); val top = 8.dp.toPx()
            fun pt(h: Double, v: Double) = Offset(
                left + (h / maxH).toFloat() * (right - left),
                bottom - (v.coerceAtLeast(0.0) / maxV).toFloat() * (bottom - top)
            )
            drawLine(axisColor, Offset(left, bottom), Offset(right, bottom))
            drawLine(axisColor, Offset(left, bottom), Offset(left, top))
            val small = TextStyle(color = axisColor, fontSize = 9.sp)
            drawText(measurer, "%.2f m/s".format(maxV), Offset(2f, top), small)
            drawText(measurer, "0", Offset(left - 12.dp.toPx(), bottom - 6.dp.toPx()), small)
            drawText(measurer, "%.0f cm".format(maxH), Offset(right - 28.dp.toPx(), bottom + 2.dp.toPx()), small)
            listOf(seriesA to ColorA to "A", seriesB to ColorB to "B").forEach { (pair, name) ->
                val (series, color) = pair
                if (series.size < 2) return@forEach
                val path = Path()
                series.forEachIndexed { i, (h, v) ->
                    val p = pt(h, v)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
                val end = pt(series.last().first, series.last().second)
                drawText(measurer, name, Offset(end.x + 3.dp.toPx(), end.y - 7.dp.toPx()), TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Black))
            }
        }
    }
}

/** B − A per metric; the difference is bold text, never coloured as good/bad. */
@Composable
private fun DeltaTable(rows: List<DuoDeltaRow>, estimated: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text("", modifier = Modifier.weight(1.3f))
            Text("A", color = ColorA, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("B", color = ColorB, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("B − A", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        rows.forEach { r ->
            Row {
                Text(r.label, color = muted, fontSize = 12.sp, modifier = Modifier.weight(1.3f))
                Text(r.a, color = onSurface, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Text(r.b, color = onSurface, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Text(r.delta, color = onSurface, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            }
        }
        if (estimated) Text("est. — the phone moved a little in at least one clip.", color = PowerAmber, fontSize = 11.sp)
    }
}
