package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.PressDrawing
import com.zudon.app.domain.model.PressFrameDrawing

private const val METRES = 0.001

/** The man of one press as he was drawn, ready to be changed. Made once and shared by all pictures: nothing in it changes. */
class PressFigure(val lift: LiftType, drawing: PressDrawing) {
    val camera = PressCamera(drawing.camera)
    internal val floor = drawing.floor * METRES
    /** Half the grip width. */
    internal val grip = drawing.grip * METRES
    val isBench = lift == LiftType.BENCH
    internal val frames = drawing.frames.map(::PressFrame)

    fun frameAt(index: Int): PressFrame = frames[index]

    /** The bench on the picture, in cm from its middle, y up: x, y, x, y, ... per outline. */
    val bench: List<FloatArray> = drawing.bench.map { outline ->
        val half = drawing.size / 2f
        val cm = (drawing.camera.span * 100 / drawing.size).toFloat()
        FloatArray(outline.size) { (outline[it] - half) * if (it % 2 == 0) cm else -cm }
    }

    /** The arms are straight there; at the other end the bar is on the chest or in the rack. */
    internal val lockout: PressJoints get() = (if (isBench) frames.first() else frames.last()).joints
    internal val bottom: PressJoints get() = (if (isBench) frames.last() else frames.first()).joints

    init {
        require(frames.size == FRAMES) { "${frames.size} pictures" }
    }

    companion object {
        const val FRAMES = 25
    }
}

internal class PressSide(
    val shoulder: Vec, val elbow: Vec, val wrist: Vec, val hip: Vec, val knee: Vec, val ankle: Vec, val toe: Vec
) {
    val upperArm get() = (elbow - shoulder).length
    val forearm get() = (wrist - elbow).length
}

internal class PressJoints(val neck: Vec, val bar: Vec, val left: PressSide, val right: PressSide)

/** One picture: joints, and the outlines with their bones. */
class PressFrame(drawing: PressFrameDrawing) {
    internal val joints = drawing.joints.let { all ->
        fun at(name: String) = all.getValue(name).toVec(METRES)
        fun side(s: String) = PressSide(at("sh$s"), at("el$s"), at("wr$s"), at("hip$s"), at("kn$s"), at("an$s"), at("toe$s"))
        PressJoints(at("neck"), at("bar"), side("L"), side("R"))
    }

    val pathCount = drawing.man.size
    private val isLine = BooleanArray(pathCount) { drawing.man[it].line }
    private val pathStart = IntArray(pathCount + 1)
    val barPathCount = drawing.bar.size
    private val barStart = IntArray(barPathCount + 1)

    /** x, y, z, ... in metres. */
    internal val at: FloatArray
    internal val bar: FloatArray
    // One entry for each bone of a point; those of point p are linkStart[p] until linkStart[p + 1].
    internal val linkStart: IntArray
    internal val bone: IntArray
    internal val share: FloatArray

    init {
        drawing.man.forEachIndexed { index, path -> pathStart[index + 1] = pathStart[index] + path.at.size / 3 }
        drawing.bar.forEachIndexed { index, outline -> barStart[index + 1] = barStart[index] + outline.size / 3 }
        at = FloatArray(3 * pointCount)
        bar = FloatArray(3 * barPointCount)
        drawing.man.forEachIndexed { index, path -> path.at.forEachIndexed { place, mm -> at[3 * pathStart[index] + place] = mm / 1000f } }
        drawing.bar.forEachIndexed { index, outline -> outline.forEachIndexed { place, mm -> bar[3 * barStart[index] + place] = mm / 1000f } }

        // In the file every point also has the number of its bones.
        val links = (drawing.man.sumOf { it.bones.size } - pointCount) / 2
        linkStart = IntArray(pointCount + 1)
        bone = IntArray(links)
        share = FloatArray(links)
        var point = 0
        var link = 0
        for (path in drawing.man) {
            var place = 0
            while (place < path.bones.size) {
                linkStart[point++] = link
                repeat(path.bones[place++]) {
                    bone[link] = path.bones[place++]
                    share[link++] = path.bones[place++] / 1000f
                }
            }
        }
        check(point == pointCount) { "$point of $pointCount points have bones" }
        linkStart[pointCount] = link
    }

    val pointCount: Int get() = pathStart[pathCount]
    val barPointCount: Int get() = barStart[barPathCount]

    /** A muscle line; otherwise the body. */
    fun isLine(path: Int): Boolean = isLine[path]

    /** The points of [path] are [firstPoint] until firstPoint(path + 1). */
    fun firstPoint(path: Int): Int = pathStart[path]

    fun firstBarPoint(path: Int): Int = barStart[path]
}
