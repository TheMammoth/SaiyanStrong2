package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.PostVideoOptions
import com.saiyanstrong.domain.model.RepMetrics
import kotlin.math.roundToInt

/** The "Save video" page. [repNumber] = the rep "this rep" means (as numbered in Details); null = nothing to choose. */
data class PostVideoState(
    val options: PostVideoOptions = PostVideoOptions(),
    val repNumber: Int? = null,
    val export: VideoExport = VideoExport.Idle,
)

sealed interface VideoExport {
    data object Idle : VideoExport
    data class Running(val percent: Int) : VideoExport
    /** [toShare] = what "Try again" does: share or save. */
    data class Failed(val toShare: Boolean) : VideoExport
    /** In the gallery at [uri]. */
    data class Saved(val uri: String) : VideoExport
}

/** Kept before the start and after the end when only one rep is posted. */
private const val REP_MARGIN_MS = 500L

/** Longest allowed short side of a posted video (px). */
private const val MAX_SHORT_SIDE_PX = 1080

/**
 * The part to post (original-video ms): the trimmed part, or [rep] with half a second around it, never outside
 * the trimmed part. [trimEndMs] 0 = to the end of the video, given back as [Long.MAX_VALUE].
 */
internal fun postRange(rep: RepMetrics?, trimStartMs: Long, trimEndMs: Long): LongRange {
    val end = if (trimEndMs > 0) trimEndMs else Long.MAX_VALUE
    if (rep == null) return trimStartMs..end
    val range = repPlayRange(rep)
    val start = (range.first - REP_MARGIN_MS).coerceIn(trimStartMs, end)
    return start..(range.last + REP_MARGIN_MS).coerceIn(start, end)
}

/** The rep playing at [ms], or the nearest one; null without reps. */
internal fun nearestRep(reps: List<RepMetrics>, ms: Long): Int? = reps.indices.minByOrNull { i ->
    val range = repPlayRange(reps[i])
    maxOf(range.first - ms, ms - range.last, 0L)
}

/**
 * What to cut out of the video file, in the FILE's own time. A saved clip doesn't start at 0 of the original
 * video: its t = 0 is original time [timeOffsetMs]. A new video has offset 0.
 */
internal data class ClipCut(val fileStartMs: Long, val fileEndMs: Long?, val timeOffsetMs: Long) {
    /** Time in the exported video (starts at 0 at the cut) → original-video ms, which the path is stored in. */
    fun originalMs(exportedUs: Long): Long = fileStartMs + timeOffsetMs + (exportedUs + 500) / 1000
}

internal fun clipCut(range: LongRange, timeOffsetMs: Long): ClipCut {
    val start = (range.first - timeOffsetMs).coerceAtLeast(0L)
    val end = if (range.last == Long.MAX_VALUE) null else (range.last - timeOffsetMs).takeIf { it > start }
    return ClipCut(start, end, timeOffsetMs)
}

/** At most 1080 on the short side, never enlarged; even numbers, which the encoder needs. */
internal fun postVideoSize(width: Int, height: Int): Pair<Int, Int> {
    val scale = minOf(1f, MAX_SHORT_SIDE_PX.toFloat() / minOf(width, height).coerceAtLeast(1))
    fun even(side: Int) = ((side * scale / 2f).roundToInt() * 2).coerceAtLeast(2)
    return even(width) to even(height)
}
