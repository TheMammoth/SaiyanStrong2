package com.saiyanstrong.presentation.screens.barpath

import kotlin.math.abs
import kotlin.math.hypot

/** Which part of the plate outline a drag grabbed on the confirm screen. */
internal enum class OutlineGrab { WIDTH, HEIGHT, MOVE }

/**
 * What a drag starting at ([x],[y]) (video px) grabs: a left/right handle → WIDTH, a top/bottom handle
 * → HEIGHT (both within [grabPx]), anywhere else inside the outline → MOVE, outside → null.
 */
internal fun outlineGrabAt(sel: PlateSelectionUi, x: Float, y: Float, grabPx: Float): OutlineGrab? {
    val rx = sel.diameterVideo / 2f
    val ry = sel.heightVideo / 2f
    val cx = sel.centerXVideo
    val cy = sel.centerYVideo
    val toSide = minOf(hypot(x - (cx - rx), y - cy), hypot(x - (cx + rx), y - cy))
    val toTopBottom = minOf(hypot(x - cx, y - (cy - ry)), hypot(x - cx, y - (cy + ry)))
    return when {
        toSide <= grabPx && toSide <= toTopBottom -> OutlineGrab.WIDTH
        toTopBottom <= grabPx -> OutlineGrab.HEIGHT
        rx > 0f && ry > 0f && ((x - cx) / rx).let { it * it } + ((y - cy) / ry).let { it * it } <= 1f -> OutlineGrab.MOVE
        else -> null
    }
}

/** The outline after dragging [grab] to ([x],[y]) by ([dx],[dy]) since the last event (video px). */
internal fun dragOutline(sel: PlateSelectionUi, grab: OutlineGrab, x: Float, y: Float, dx: Float, dy: Float): PlateSelectionUi =
    when (grab) {
        OutlineGrab.WIDTH -> sel.copy(diameterVideo = 2f * abs(x - sel.centerXVideo))
        OutlineGrab.HEIGHT -> sel.copy(heightVideo = 2f * abs(y - sel.centerYVideo))
        OutlineGrab.MOVE -> sel.copy(centerXVideo = sel.centerXVideo + dx, centerYVideo = sel.centerYVideo + dy)
    }

/**
 * Index of the detected plate whose RIM is closest to a tap at ([x],[y]) (video px), if within
 * [grabPx] — concentric plates all contain the tap, so the rim the user tapped picks between them.
 */
internal fun candidateRimAt(candidates: List<PlateSelectionUi>, x: Float, y: Float, grabPx: Float): Int? =
    candidates.indices
        .map { i -> i to abs(hypot(x - candidates[i].centerXVideo, y - candidates[i].centerYVideo) - candidates[i].diameterVideo / 2f) }
        .filter { it.second <= grabPx }
        .minByOrNull { it.second }
        ?.first
