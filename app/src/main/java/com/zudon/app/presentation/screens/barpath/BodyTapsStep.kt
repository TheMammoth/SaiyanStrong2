package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** "Straight arms": the trimmed video plays, he pauses it and takes that picture. A tap on the video does nothing. */
@Composable
internal fun StraightArmsStep(
    videoPath: String,
    kind: FilmKind,
    rangeStartMs: Long,
    rangeEndMs: Long,
    isReading: Boolean,
    errorMessage: String?,
    onUsePicture: (atMs: Long) -> Unit,
    /** Back to the trim step (null = no back button). */
    onBack: (() -> Unit)?,
    /** Null = no such button. */
    onNewVideo: (() -> Unit)?,
) {
    val clip = rememberLoopingClip(videoPath, rangeStartMs, rangeEndMs)
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader("Straight arms", onBack = onBack?.let { { clip.player.pause(); it() } }) {
            if (onNewVideo != null) NewVideoButton({ clip.player.pause(); onNewVideo() }, Modifier.padding(end = 12.dp))
        }
        VideoStepLayout(
            top = { Text(BodyWords.pausePicture(kind), style = ZudonType.Body, color = colors.ink) },
            picture = { modifier ->
                Box(modifier.pictureFrame()) {
                    LoopingClipPicture(clip)
                    if (isReading) CircularProgressIndicator(Modifier.align(Alignment.Center), color = colors.ink)
                    else errorMessage?.let { WarningBox(it, "arms message", Modifier.align(Alignment.BottomCenter).padding(8.dp)) }
                }
            },
            middle = { LoopingClipControls(clip) },
            main = {
                MangaButton(
                    "Use this picture", { clip.player.pause(); onUsePicture(clip.player.currentPosition) }, Modifier.fillMaxWidth(), enabled = !isReading
                )
            }
        )
    }
}

/** The taps on the still picture, one after the other. Every point can be dragged until he goes on. */
@Composable
internal fun BodyTapsStep(
    taps: BodyTaps,
    kind: FilmKind,
    /** For the size of the ring. */
    armCm: Double,
    videoWidthPx: Int,
    videoHeightPx: Int,
    errorMessage: String?,
    onPoint: (index: Int?, point: BodyPoint) -> Unit,
    onUndo: () -> Unit,
    onFollow: () -> Unit,
    onBack: () -> Unit,
    onNewVideo: (() -> Unit)?,
) {
    val colors = LocalManga.current
    val count = BodyScale.pointCount(kind)
    val current = taps.points.size.coerceAtMost(count - 1)
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(BodyWords.tapTitle(current, kind), onBack = onBack) {
            if (onNewVideo != null) NewVideoButton(onNewVideo, Modifier.padding(end = 12.dp))
        }
        VideoStepLayout(
            top = {
                TapChips(kind, count, current)
                Text(BodyWords.tapText(current, kind), style = ZudonType.Body, color = colors.ink)
            },
            picture = { modifier ->
                Box(modifier.pictureFrame()) { TapPicture(taps, kind, count, armCm, videoWidthPx, videoHeightPx, onPoint) }
            },
            middle = { errorMessage?.let { WarningBox(it, "taps message") } },
            main = {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Undo", onUndo, Modifier.weight(1f).fillMaxHeight())
                    if (taps.points.size >= BodyScale.NEEDED_POINTS) MangaButton(
                        if (taps.points.size < count) "Skip" else "Follow it", onFollow, Modifier.weight(1f).fillMaxHeight(), seed = "follow"
                    )
                }
            }
        )
    }
}

/** Which tap it is: the current one is solid. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TapChips(kind: FilmKind, count: Int, current: Int) {
    val colors = LocalManga.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            val isCurrent = index == current
            Text(
                "${index + 1} ${BodyWords.pointName(index, kind)}", style = ZudonType.Small, color = if (isCurrent) colors.onInk else colors.ink,
                modifier = Modifier.cutBox("tap $index", if (isCurrent) colors.ink else colors.panel, colors.ink, 2.dp, ink = BoxInk.CLEAN)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun TapPicture(
    taps: BodyTaps, kind: FilmKind, count: Int, armCm: Double, videoWidthPx: Int, videoHeightPx: Int, onPoint: (index: Int?, BodyPoint) -> Unit
) {
    val image = remember(taps.picture) { taps.picture?.asImageBitmap() } ?: return
    val measurer = rememberTextMeasurer()
    val latestPoints by rememberUpdatedState(taps.points)
    val latestOnPoint by rememberUpdatedState(onPoint)
    /** While a finger is on the picture: the point it sets (null = a new one) and where. */
    var held by remember { mutableStateOf<Pair<Int?, Offset>?>(null) }
    val done = taps.points.indices.joinToString { BodyWords.pointName(it, kind).lowercase() }
    Canvas(
        Modifier.fillMaxSize().clipToBounds()
            .semantics { contentDescription = "Picture with straight arms. " + if (done.isEmpty()) "No taps yet" else "Set: $done" }
            .pointerInput(count, videoWidthPx, videoHeightPx) {
                val rect = computeFittedVideoRect(size.width.toFloat(), size.height.toFloat(), videoWidthPx, videoHeightPx)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val spots = latestPoints.map { it.onScreen(rect, videoWidthPx, videoHeightPx) }
                    val near = spots.indices.minByOrNull { (spots[it] - down.position).getDistance() }
                        ?.takeIf { (spots[it] - down.position).getDistance() <= POINT_REACH_DP.dp.toPx() }
                    if (near == null && spots.size >= count) return@awaitEachGesture
                    down.consume()
                    // A point that is dragged keeps its distance from the finger, so it doesn't jump.
                    val from = if (near == null) Offset.Zero else spots[near] - down.position
                    var at = down.position + from
                    held = near to at
                    val lifted = drag(down.id) { change ->
                        change.consume()
                        at = change.position + from
                        held = near to at
                    }
                    held = null
                    if (lifted) latestOnPoint(near, at.inVideo(rect, videoWidthPx, videoHeightPx))
                }
            }
    ) {
        if (videoWidthPx <= 0 || videoHeightPx <= 0) return@Canvas
        val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
        drawPicture(image, rect)
        val now = held
        val points = if (now == null) taps.points else now.second.inVideo(rect, videoWidthPx, videoHeightPx).let { point ->
            val index = now.first
            if (index == null) taps.points + point else taps.points.toMutableList().also { if (index in it.indices) it[index] = point }
        }
        drawBodyPoints(points, patternPx(points, armCm), rect, videoWidthPx, videoHeightPx, measurer)
        now?.let { drawTapMagnifier(image, rect, it.second) }
    }
}

/** Half the side of the pattern on the belt, in video px; 0 before there is an arm. */
internal fun patternPx(points: List<BodyPoint>, armCm: Double): Double =
    if (points.size <= BodyScale.SHOULDER) 0.0 else BodyScale.PATTERN_CM * BodyScale.firstPxPerCm(points, armCm)

/** How close to a point a finger must be to move it. */
private const val POINT_REACH_DP = 24

@Preview(name = "Small phone", widthDp = 320, heightDp = 568)
@Preview(name = "Big text", widthDp = 360, heightDp = 640, fontScale = 1.5f)
@Preview(name = "On its side", widthDp = 640, heightDp = 320)
@Composable
private fun BodyTapsStepPreview() = AlwaysNight {
    val picture = remember { Bitmap.createBitmap(72, 128, Bitmap.Config.ARGB_8888) }
    BodyTapsStep(
        BodyTaps(picture, 0L, points = listOf(BodyPoint(200.0, 200.0), BodyPoint(290.0, 480.0), BodyPoint(360.0, 800.0))),
        FilmKind.PULL_UP, armCm = 69.0, videoWidthPx = 720, videoHeightPx = 1280, errorMessage = null,
        onPoint = { _, _ -> }, onUndo = {}, onFollow = {}, onBack = {}, onNewVideo = {}
    )
}
