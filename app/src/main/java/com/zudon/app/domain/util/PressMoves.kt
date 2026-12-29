package com.zudon.app.domain.util

import kotlin.math.abs
import kotlin.math.sign

/** Moves a point with one bone. Adds [share] of the new place to `sum`, so nothing new is made for a point. */
internal interface BoneMove {
    fun add(x: Double, y: Double, z: Double, share: Double, sum: DoubleArray)
}

private class Shift(from: Vec, to: Vec) : BoneMove {
    private val way = to - from

    override fun add(x: Double, y: Double, z: Double, share: Double, sum: DoubleArray) {
        sum[0] += share * (x + way.x)
        sum[1] += share * (y + way.y)
        sum[2] += share * (z + way.z)
    }
}

/** Along the back the trunk gets longer, to the side as wide as the hips below and the shoulders above. */
internal class TrunkMove(private val hips: Vec, back: Vec, private val newHips: Vec, private val lengths: PressLengths) : BoneMove {
    private val long = back.length
    private val direction = back.unit()

    override fun add(x: Double, y: Double, z: Double, share: Double, sum: DoubleArray) {
        val along = (x - hips.x) * direction.x + (y - hips.y) * direction.y + (z - hips.z) * direction.z
        val wide = lengths.hip + (lengths.shoulder - lengths.hip) * (along / long).coerceIn(0.0, 1.0)
        val now = stretched(along, long, long * lengths.torso) - along
        sum[0] += share * (newHips.x + x * wide - hips.x + direction.x * now)
        sum[1] += share * (newHips.y + y - hips.y + direction.y * now)
        sum[2] += share * (newHips.z + z - hips.z + direction.z * now)
    }

    fun of(point: Vec): Vec = DoubleArray(3).also { add(point.x, point.y, point.z, 1.0, it) }.toVec()
}

/** A limb: longer or shorter, never thicker, and turned with its bone. */
private class LimbMove(private val from: Vec, to: Vec, private val newFrom: Vec, newTo: Vec) : BoneMove {
    private val long = (to - from).length
    private val newLong = (newTo - newFrom).length
    private val direction = (to - from).unit()
    private val newDirection = (newTo - newFrom).unit()
    // The turn as three columns: where the axes go.
    private val turnX = turned(direction, newDirection, Vec(1.0, 0.0, 0.0))
    private val turnY = turned(direction, newDirection, Vec(0.0, 1.0, 0.0))
    private val turnZ = turned(direction, newDirection, Vec(0.0, 0.0, 1.0))

    override fun add(x: Double, y: Double, z: Double, share: Double, sum: DoubleArray) {
        val fromX = x - from.x
        val fromY = y - from.y
        val fromZ = z - from.z
        val along = fromX * direction.x + fromY * direction.y + fromZ * direction.z
        val asideX = fromX - direction.x * along
        val asideY = fromY - direction.y * along
        val asideZ = fromZ - direction.z * along
        val now = stretched(along, long, newLong)
        sum[0] += share * (newFrom.x + newDirection.x * now + turnX.x * asideX + turnY.x * asideY + turnZ.x * asideZ)
        sum[1] += share * (newFrom.y + newDirection.y * now + turnX.y * asideX + turnY.y * asideY + turnZ.y * asideZ)
        sum[2] += share * (newFrom.z + newDirection.z * now + turnX.z * asideX + turnY.z * asideY + turnZ.z * asideZ)
    }
}

/** Only between the two joints; what is over the end keeps its distance from it. */
private fun stretched(along: Double, long: Double, newLong: Double): Double = when {
    along < 0 -> along
    along > long -> along - long + newLong
    else -> along * newLong / long
}

/** Where the points of a picture are with other lengths: x, y, x, y, ... in cm from the middle of the picture, y up. */
class PressPicture(val man: FloatArray, val bar: FloatArray)

internal object PressPoints {
    /** Within this of the bar's height it's the bar itself, not a plate. */
    private const val BAR_HALF = 0.03
    private const val HAND = 0.06

    /** In the order of the file: trunk, head, then thigh, shin, foot, upper arm, forearm and hand, left and right. */
    private fun movesOf(drawn: PressJoints, pose: PressPose): Array<BoneMove> {
        val moves = mutableListOf<BoneMove>(pose.trunk, Shift(drawn.neck, pose.joints.neck))
        for ((old, new) in listOf(drawn.left to pose.joints.left, drawn.right to pose.joints.right)) {
            moves += LimbMove(old.hip, old.knee, new.hip, new.knee)
            moves += LimbMove(old.knee, old.ankle, new.knee, new.ankle)
            moves += LimbMove(old.ankle, old.toe, new.ankle, new.toe)
            moves += LimbMove(old.shoulder, old.elbow, new.shoulder, new.elbow)
            moves += LimbMove(old.elbow, old.wrist, new.elbow, new.wrist)
            moves += Shift(old.wrist, new.wrist)
        }
        return moves.toTypedArray()
    }

    fun of(figure: PressFigure, frame: Int, pose: PressPose): PressPicture {
        val drawn = figure.frames[frame]
        val moves = movesOf(drawn.joints, pose)
        val man = FloatArray(2 * drawn.pointCount)
        val sum = DoubleArray(3)
        for (point in 0 until drawn.pointCount) {
            sum.fill(0.0)
            val x = drawn.at[3 * point].toDouble()
            val y = drawn.at[3 * point + 1].toDouble()
            val z = drawn.at[3 * point + 2].toDouble()
            for (link in drawn.linkStart[point] until drawn.linkStart[point + 1]) {
                moves[drawn.bone[link]].add(x, y, z, drawn.share[link].toDouble(), sum)
            }
            figure.camera.put(sum[0], sum[1], sum[2], man, point)
        }
        val bar = FloatArray(2 * drawn.barPointCount)
        val old = drawn.joints.bar
        val way = pose.joints.bar - old
        for (point in 0 until drawn.barPointCount) {
            val x = drawn.bar[3 * point].toDouble()
            val y = drawn.bar[3 * point + 1].toDouble()
            val newX = if (abs(y - old.y) < BAR_HALF) alongBar(x, figure.grip, pose.grip) else x
            figure.camera.put(newX + way.x, y + way.y, drawn.bar[3 * point + 2] + way.z, bar, point)
        }
        return PressPicture(man, bar)
    }

    /** The gaps for the fingers go with the hands; the ends of the bar stay. */
    private fun alongBar(x: Double, drawnGrip: Double, grip: Double): Double {
        val out = abs(x)
        val near = drawnGrip - HAND
        val part = if (out < near) out / near else if (out < drawnGrip + HAND) 1.0 else 0.0
        return x + sign(x) * (grip - drawnGrip) * part
    }
}
