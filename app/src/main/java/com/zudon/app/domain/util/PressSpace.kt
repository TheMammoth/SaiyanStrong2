package com.zudon.app.domain.util

import com.zudon.app.domain.model.PressCameraDrawing
import kotlin.math.sqrt

/** A place or a direction in space, in metres. Only for joints: the points of an outline are in arrays. */
internal class Vec(val x: Double, val y: Double, val z: Double) {
    operator fun plus(other: Vec) = Vec(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec) = Vec(x - other.x, y - other.y, z - other.z)
    operator fun times(factor: Double) = Vec(x * factor, y * factor, z * factor)
    infix fun dot(other: Vec) = x * other.x + y * other.y + z * other.z
    infix fun cross(other: Vec) = Vec(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)
    val length: Double get() = sqrt(this dot this)
    fun unit(): Vec = this * (1 / length.coerceAtLeast(1e-9))
}

/** [v] with the smallest turn that brings the direction [from] to [to]. */
internal fun turned(from: Vec, to: Vec, v: Vec): Vec {
    val cos = from dot to
    val axis = from cross to
    val sin = axis.length
    if (sin < 1e-7) return v
    val unit = axis * (1 / sin)
    return v * cos + (unit cross v) * sin + unit * ((unit dot v) * (1 - cos))
}

/** Looks at him from 45 degrees. */
class PressCamera(drawing: PressCameraDrawing) {
    private val forward = drawing.f.toVec()
    private val right = drawing.r.toVec()
    private val up = drawing.u.toVec()
    private val target = drawing.c.toVec()
    private val distance = drawing.d
    private val middleX = drawing.mid[0]
    private val middleY = drawing.mid[1]
    val spanCm = drawing.span * CM

    /** Writes the place on the picture into [points] as point [index]: cm from its middle, y up. */
    internal fun put(x: Double, y: Double, z: Double, points: FloatArray, index: Int) {
        val fromX = x - target.x
        val fromY = y - target.y
        val fromZ = z - target.z
        val near = distance / (distance - (fromX * forward.x + fromY * forward.y + fromZ * forward.z))
        points[2 * index] = (((fromX * right.x + fromY * right.y + fromZ * right.z) * near - middleX) * CM).toFloat()
        points[2 * index + 1] = (((fromX * up.x + fromY * up.y + fromZ * up.z) * near - middleY) * CM).toFloat()
    }

    internal fun placeOf(at: Vec): FlatPoint = FloatArray(2).let { place ->
        put(at.x, at.y, at.z, place, 0)
        FlatPoint(place[0], place[1])
    }

    private companion object {
        const val CM = 100.0
    }
}

/** A place on the picture: cm from its middle, y up. */
data class FlatPoint(val x: Float, val y: Float)

internal fun DoubleArray.toVec(factor: Double = 1.0) = Vec(this[0] * factor, this[1] * factor, this[2] * factor)
