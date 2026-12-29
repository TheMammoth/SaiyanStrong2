package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/**
 * assets/biomechanics/man_overhead_press.json and man_bench_press.json: the man of the two presses from 45 degrees, 25 pictures of
 * half a rep (docs/bendable_man_spec.md). In mm; x = his left, y = up, z = forward. Made by scripts/exercise_art/bend.py and pack.py.
 * Only for reading the file: [com.zudon.app.domain.util.PressFigure] is what everybody uses.
 */
@Serializable
class PressDrawing(
    /** Width and height of the picture the [bench] is drawn in. */
    val size: Int,
    val floor: Int,
    /** Half the grip width. */
    val grip: Int,
    val camera: PressCameraDrawing,
    /** Outlines x, y, x, y, ... in the units of [size], y down. Empty for the overhead press. */
    val bench: List<FloatArray>,
    val frames: List<PressFrameDrawing>
)

/** In metres. [f], [r], [u] = forward, right and up, [c] = the point it looks at, [d] = how far away it is. */
@Serializable
class PressCameraDrawing(
    val f: DoubleArray, val r: DoubleArray, val u: DoubleArray, val c: DoubleArray,
    val d: Double,
    /** The middle of the picture, and its width. */
    val mid: DoubleArray, val span: Double
)

@Serializable
class PressFrameDrawing(val joints: Map<String, DoubleArray>, val man: List<PressPathDrawing>, /** Outlines x, y, z, ... */ val bar: List<IntArray>)

@Serializable
class PressPathDrawing(
    /** A muscle line; otherwise the body. */
    val line: Boolean,
    /** x, y, z, x, y, z, ... */
    val at: IntArray,
    /** For every point: how many bones, then bone and weight in thousandths for each. */
    val bones: IntArray
)
