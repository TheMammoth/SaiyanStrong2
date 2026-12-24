package com.saiyanstrong.presentation.screens.barpath

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Which part of the plate outline a drag grabbed. */
internal enum class OutlineGrab { WIDTH, HEIGHT, MOVE }

/**
 * What a drag starting at ([x],[y]) (video px) grabs: a left/right handle → WIDTH, a top/bottom handle
 * → HEIGHT (both within [grabPx]), anywhere else inside the outline → MOVE, outside → null.
 */
internal fun outlineGrabAt(sel: PlateSelectionUi, x: Float, y: Float, grabPx: Float): OutlineGrab? {
    val rx = sel.diameterVideo / 2f
    val ry = sel.heightVideo / 2f
    val (along, across) = alongAxes(sel, x, y)
    val toSide = minOf(hypot(along - rx, across), hypot(along + rx, across))
    val toTopBottom = minOf(hypot(along, across - ry), hypot(along, across + ry))
    return when {
        toSide <= grabPx && toSide <= toTopBottom -> OutlineGrab.WIDTH
        toTopBottom <= grabPx -> OutlineGrab.HEIGHT
        rx > 0f && ry > 0f && (along / rx).let { it * it } + (across / ry).let { it * it } <= 1f -> OutlineGrab.MOVE
        else -> null
    }
}

/** ([x],[y]) relative to the outline's centre, along its width axis and its height axis. */
private fun alongAxes(sel: PlateSelectionUi, x: Float, y: Float): Pair<Float, Float> {
    val turn = Math.toRadians(sel.rotationDeg.toDouble())
    val c = cos(turn).toFloat()
    val s = sin(turn).toFloat()
    val dx = x - sel.centerXVideo
    val dy = y - sel.centerYVideo
    return (dx * c + dy * s) to (-dx * s + dy * c)
}

/** The outline after dragging [grab] to ([x],[y]) by ([dx],[dy]) since the last event (video px). It can't
 * get smaller than a few px. */
internal fun dragOutline(sel: PlateSelectionUi, grab: OutlineGrab, x: Float, y: Float, dx: Float, dy: Float): PlateSelectionUi =
    when (grab) {
        OutlineGrab.WIDTH -> sel.copy(diameterVideo = (2f * abs(alongAxes(sel, x, y).first)).coerceAtLeast(MIN_SIZE_PX))
        OutlineGrab.HEIGHT -> sel.copy(heightVideo = (2f * abs(alongAxes(sel, x, y).second)).coerceAtLeast(MIN_SIZE_PX))
        OutlineGrab.MOVE -> sel.copy(centerXVideo = sel.centerXVideo + dx, centerYVideo = sel.centerYVideo + dy)
    }

/** The smallest an outline can be dragged (video px). */
private const val MIN_SIZE_PX = 10f
