package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.SwitchRow
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.presentation.components.ScreenHeader
import android.content.res.Configuration
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.REASON_PHONE_MOVED
import java.io.File
import kotlin.math.abs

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
fun DuoCompareScreen(onBack: () -> Unit, viewModel: DuoCompareViewModel = hiltViewModel()) = CleanBoxes {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val a = state.a
    val b = state.b
    Column(Modifier.fillMaxSize().background(LocalManga.current.paper).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader(title = "Compare", onBack = onBack)
        when {
            state.error != null -> WarningBox(state.error!!, "compare error", Modifier.padding(16.dp))
            a == null || b == null -> Text("Loading…", style = ZudonType.Body, color = LocalManga.current.ink, modifier = Modifier.padding(16.dp))
            else -> DuoContent(a, a.reps[state.repA], state.repA, b, b.reps[state.repB], state.repB)
        }
    }
}

@Composable
private fun DuoContent(
    a: DuoClip, repA: RepMetrics, repIndexA: Int,
    b: DuoClip, repB: RepMetrics, repIndexB: Int,
) {
    val playback = rememberDuoPlayback(a, repA, b, repB)
    var showGhost by rememberSaveable { mutableStateOf(true) }
    val sideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val labelA = "A · ${a.label} · Rep ${repIndexA + 1}"
    val labelB = if (a.videoPath == b.videoPath) "B · Rep ${repIndexB + 1}" else "B · ${b.label} · Rep ${repIndexB + 1}"
    val estimated = a.level == ConfidenceLevel.AMBER || b.level == ConfidenceLevel.AMBER
    val videoA: @Composable (Modifier) -> Unit = { DuoPlayerView(playback, a, repA, DuoColorA, if (showGhost) b to repB else null, isA = true, it) }
    val videoB: @Composable (Modifier) -> Unit = { DuoPlayerView(playback, b, repB, DuoColorB, ghost = null, isA = false, it) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (sideways) {
            Row(Modifier.fillMaxWidth().height(240.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                videoA(Modifier.weight(1f).fillMaxHeight())
                videoB(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            videoA(Modifier.fillMaxWidth().height(260.dp))
            videoB(Modifier.fillMaxWidth().height(260.dp))
        }
        PlaybackRow(
            playing = playback.playing, onTogglePlay = playback::togglePlay,
            fraction = { playback.window.let { (playback.relMs - it.first).toFloat() / (it.last - it.first) } },
            onScrub = { to -> playback.window.let { playback.seekTo(it.first + (to * (it.last - it.first)).toLong()) } },
            speed = playback.speed, onCycleSpeed = playback::cycleSpeed
        )
        TimeFromLiftOff { playback.relMs }
        SwitchRow("Ghost path", showGhost, { showGhost = it }, hint = "The path of B on the video of A")
        DuoNames(labelA, labelB)
        if (a.level == ConfidenceLevel.RED || b.level == ConfidenceLevel.RED) {
            WarningBox("No speed chart: $REASON_PHONE_MOVED.", "no speed chart")
        } else {
            SpeedByHeightChart(repA, repB, estimated)
        }
        DuoTable(duoDeltas(repA, repB, a.level, b.level), estimated)
    }
}

/** [relMs] is read in here, so only this line is built again while the videos play. */
@Composable
private fun TimeFromLiftOff(relMs: () -> Long) =
    Text("%+.2f s from lift-off".format(relMs() / 1000.0), style = ZudonType.Body, color = LocalManga.current.ink)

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
    val ghostPoints = remember(clip, rep, ghost) {
        ghost?.let { (gClip, gRep) ->
            liftOffAnchor(clip.samples, rep)?.let { anchor ->
                ghostPath(gClip.samples, gRep, playback.window.last, gClip.metersPerPixel, anchor, clip.metersPerPixel)
            }
        }.orEmpty()
    }
    Box(modifier.pictureFrame()) {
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
        // The position is read in here: a playing video only draws this layer again.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            if (clip.widthPx <= 0 || clip.heightPx <= 0) return@Canvas
            val relMs = playback.relMs
            val clipMs = clipTimeAt(relMs, rep)
            val rect = computeFittedVideoRect(size.width, size.height, clip.widthPx, clip.heightPx)
            val sx = rect.width / clip.widthPx
            val sy = rect.height / clip.heightPx
            fun screen(x: Double, y: Double) = Offset(rect.left + x.toFloat() * sx, rect.top + y.toFloat() * sy)
            clipRect(rect.left, rect.top, rect.left + rect.width, rect.top + rect.height) {
                // Ghost first, under the clip's own path; shown in the CURRENT frame via its inverse homography.
                if (ghostPoints.isNotEmpty()) {
                    val inverse = sampleAt(clip.samples, clipMs)?.homography?.let { invertHomography(it) }
                    var prev: Offset? = null
                    ghostPoints.filter { it.relMs <= relMs }.forEach { g ->
                        val p = if (g.valid) {
                            val (x, y) = inverse?.let { applyHomography(it, g.x, g.y) } ?: (g.x to g.y)
                            screen(x, y)
                        } else null
                        val from = prev
                        if (from != null && p != null) drawLine(DuoColorB.copy(alpha = 0.75f), from, p, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        prev = p
                    }
                }
                val segments = overlaySegments(clip.samples, listOf(rep), clipMs, clip.widthPx, clip.heightPx)
                val (lifts, lowerings) = segments.partition { it.phase == PathPhase.CONCENTRIC }
                (lowerings + lifts).forEach { seg ->
                    val concentric = seg.phase == PathPhase.CONCENTRIC
                    drawLine(
                        if (concentric) color else VideoColors.Lowering, screen(seg.x0, seg.y0), screen(seg.x1, seg.y1),
                        strokeWidth = if (concentric) 3.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round
                    )
                }
                barPosition(clip.samples, clipMs, clip.widthPx, clip.heightPx)?.let { (barX, barY) ->
                    val dot = screen(barX, barY)
                    drawCircle(VideoColors.Light, radius = 5.dp.toPx(), center = dot)
                    drawCircle(color, radius = 3.5.dp.toPx(), center = dot)
                }
            }
        }
        Text(
            if (isA) "A" else "B", color = color, style = ZudonType.Heading,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(VideoColors.Dark.copy(alpha = 0.7f)).padding(horizontal = 8.dp)
        )
    }
}
