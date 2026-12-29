package com.zudon.app.domain.util

import com.zudon.app.domain.model.SideManDrawing
import com.zudon.app.domain.model.SideManPart
import com.zudon.app.domain.model.SideManPath
import com.zudon.app.domain.model.SideManTone
import kotlin.math.atan2
import kotlin.math.hypot

/** The man of side_man.json, ready to be moved. Made once and shared by all pictures: nothing in it changes. */
class ManFigure(drawing: SideManDrawing) {
    val leg = ManShape(drawing.parts.getValue("leg"))
    val trunkSquat = ManShape(drawing.parts.getValue("trunkSquat"))
    val upperArm = ManShape(drawing.parts.getValue("upperArm"))
    val forearm = ManShape(drawing.parts.getValue("forearm"))
    val trunkDeadlift = ManShape(drawing.parts.getValue("trunkDeadlift"))
    val armDeadlift = ManShape(drawing.parts.getValue("armDeadlift"))

    /** Points of the biggest part. */
    val mostPoints = listOf(leg, trunkSquat, upperArm, forearm, trunkDeadlift, armDeadlift).maxOf { it.pointCount }
}

/**
 * One part of him. A point keeps its distance from its bone and its place along it, so a limb gets longer or shorter,
 * never thicker (docs/side_man_v2_spec.md, section 4).
 */
class ManShape(part: SideManPart) {
    val pathCount = part.paths.size
    val pointCount = part.paths.sumOf { it.weights.size }
    private val isBody = BooleanArray(pathCount) { part.paths[it].tone == SideManTone.BODY }
    private val pathStart = IntArray(pathCount + 1)
    /** Points that belong more to the back than to the leg: no gap there, or a line runs across his hip. */
    private val isOnBack = BooleanArray(pointCount)

    // One entry for each bone of a point; those of point p are linkStart[p] until linkStart[p + 1].
    private val linkStart = IntArray(pointCount + 1)
    private val bone: IntArray
    private val share: DoubleArray
    /** Along the bone and to the left of it, in the drawing. */
    private val along: DoubleArray
    private val left: DoubleArray
    private val restLength: DoubleArray
    private val head: HeadRest?

    init {
        val bones = part.bones.map { ManBone.of(it.name) }
        val fromX = part.bones.map { it.from[0] }
        val fromY = part.bones.map { it.from[1] }
        val lengths = part.bones.map { hypot(it.to[0] - it.from[0], it.to[1] - it.from[1]) }
        val directionX = part.bones.mapIndexed { index, drawn -> (drawn.to[0] - drawn.from[0]) / lengths[index] }
        val directionY = part.bones.mapIndexed { index, drawn -> (drawn.to[1] - drawn.from[1]) / lengths[index] }

        val links = part.paths.sumOf { path -> path.weights.sumOf { it.size } }
        bone = IntArray(links)
        share = DoubleArray(links)
        along = DoubleArray(links)
        left = DoubleArray(links)
        restLength = DoubleArray(links)
        var point = 0
        var link = 0
        part.paths.forEachIndexed { index, path ->
            pathStart[index] = point
            for (place in path.pointOrder()) {
                linkStart[point] = link
                for ((boneIndex, weight) in path.weights[place]) {
                    val number = boneIndex.toInt()
                    val x = path.points[2 * place] - fromX[number]
                    val y = path.points[2 * place + 1] - fromY[number]
                    bone[link] = bones[number].ordinal
                    share[link] = weight
                    along[link] = x * directionX[number] + y * directionY[number]
                    left[link] = y * directionX[number] - x * directionY[number]
                    restLength[link] = lengths[number]
                    if (bones[number] == ManBone.BACK && weight >= ON_BACK) isOnBack[point] = true
                    link++
                }
                point++
            }
        }
        pathStart[pathCount] = point
        linkStart[pointCount] = link

        head = part.neck?.let { neck ->
            val shoulder = checkNotNull(part.shoulder)
            val back = bones.indexOf(ManBone.BACK)
            val drawn = part.bones[bones.indexOf(ManBone.HEAD)]
            val x = neck[0] - shoulder[0]
            val y = neck[1] - shoulder[1]
            HeadRest(
                neckAlong = x * directionX[back] + y * directionY[back], neckLeft = y * directionX[back] - x * directionY[back],
                x = drawn.to[0] - drawn.from[0], y = drawn.to[1] - drawn.from[1], backRadians = atan2(directionX[back], directionY[back])
            )
        }
    }

    fun isBody(path: Int): Boolean = isBody[path]

    /** The points of [path] are [firstPoint] until firstPoint(path + 1). */
    fun firstPoint(path: Int): Int = pathStart[path]

    /** No gap to the trunk on the piece that ends in [point]. Only for the near leg. */
    fun isOnBack(point: Int): Boolean = isOnBack[point]

    /** Puts all points into [points] (x, y, x, y, ...), where [bones] are now. */
    fun move(bones: ManBones, points: FloatArray) {
        head?.let(bones::putHead)
        for (point in 0 until pointCount) {
            var x = 0.0
            var y = 0.0
            for (link in linkStart[point] until linkStart[point + 1]) {
                val index = bone[link]
                val length = bones.length[index]
                val rest = along[link]
                val now = when {
                    rest < 0 -> rest
                    rest > restLength[link] -> rest - restLength[link] + length
                    else -> rest * length / restLength[link]
                }
                val directionX = bones.directionX[index]
                val directionY = bones.directionY[index]
                x += share[link] * (bones.fromX[index] + now * directionX - left[link] * directionY)
                y += share[link] * (bones.fromY[index] + now * directionY + left[link] * directionX)
            }
            points[2 * point] = x.toFloat()
            points[2 * point + 1] = y.toFloat()
        }
    }

    private companion object {
        const val ON_BACK = 0.55
    }
}

/** The muscle lines all run the same way round: they are filled together, and two that overlap must not make a hole. */
private fun SideManPath.pointOrder(): IntProgression {
    val last = weights.lastIndex
    if (tone == SideManTone.BODY) return 0..last
    val area = (0..last).sumOf { point ->
        val next = if (point == last) 0 else point + 1
        points[2 * point] * points[2 * next + 1] - points[2 * next] * points[2 * point + 1]
    }
    return if (area >= 0) 0..last else last downTo 0
}
