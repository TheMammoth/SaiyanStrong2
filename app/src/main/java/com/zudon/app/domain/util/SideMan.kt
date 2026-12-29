package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** A point seen from the side, in cm: [x] forward from the ankle, [y] up from the floor. */
data class SidePoint(val x: Double, val y: Double)

/** One moment of a rep, from [BodyStickmanBuilder]. [leanDeg] = how far the back leans forward from straight up. */
data class ManPose(
    val ankle: SidePoint, val knee: SidePoint, val hip: SidePoint, val shoulder: SidePoint, val bar: SidePoint,
    val leanDeg: Double,
    /** A squat; otherwise the bar hangs in the hands. */
    val isBarOnBack: Boolean,
    val heightCm: Double,
    /** Length of the foot, 1 = average. */
    val footShare: Double = 1.0,
    /** Length of the forearm in the squat, 1 = average. */
    val forearmShare: Double = 1.0
)

/** The lifts that are drawn from the side, from the lengths of a body. The bench and the overhead press are shown from 45 degrees: [PressMan]. */
val LiftType.isDrawnFromTheSide: Boolean get() = this == LiftType.SQUAT || this == LiftType.DEADLIFT

/** The three numbers under the man. */
data class ManNumbers(val backDeg: Int, val hipToBarCm: Int, val kneeToBarCm: Int)

fun ManPose.numbers() = ManNumbers(abs(leanDeg).roundToInt(), abs(hip.x - bar.x).roundToInt(), abs(knee.x - bar.x).roundToInt())

/** Sizes in cm of what isn't in side_man.json: arm, bar, plate and the room around him. The same for everybody. */
object SideManSizes {
    /** From the neck to the middle of the head, for the height of a picture. */
    const val HEAD_UP = 17.0
    const val HEAD_HIGH = 13.0
    /** Elbow to hand in the squat, with an average forearm. */
    const val FOREARM_LENGTH = 21.0
    const val PLATE = BodyStickmanBuilder.PLATE_RADIUS_CM
    val PLATE_RINGS = listOf(17.5, 8.0)
    const val RING_LINE = 1.5
    const val BAR_END = 2.8
    const val BAR_END_INK = 1.4
    /** The line around a part, half of it under the ink. */
    const val GAP_LINE = 2.8
    /** Height of a picture next to his body height, and the least room over his head with the floor's strip (cm). */
    const val VIEW = 1.158
    const val VIEW_ROOM = 20.0
    /** The floor's strip is at most this share of a picture, so his head stays inside a small one too. */
    const val FLOOR_SHARE = 0.055
}

/** What is calculated from a pose besides his drawing ([ManBones], [ManShape]). */
object SideMan {
    /** With the bar on the back always below and behind the bar, however far he leans. */
    fun elbowOf(pose: ManPose): SidePoint = SidePoint(elbowX(pose), elbowY(pose))

    internal fun elbowX(pose: ManPose): Double = pose.bar.x - SideManSizes.FOREARM_LENGTH * pose.forearmShare * sin(forearmRadians(pose))

    internal fun elbowY(pose: ManPose): Double = pose.bar.y - SideManSizes.FOREARM_LENGTH * pose.forearmShare * cos(forearmRadians(pose))

    private fun forearmRadians(pose: ManPose) = Math.toRadians(16 + pose.leanDeg * 0.5)

    /** How many cm have to fit into the height of a picture, so he is seen whole when he stands. */
    fun viewHeightCm(motion: BodyMotion): Double {
        val manAt = motion.manAt ?: return 0.0
        return listOf(0f, 0.5f).maxOf { progress ->
            val pose = manAt(progress)
            maxOf(SideManSizes.VIEW * pose.heightCm, headMiddleY(pose) + SideManSizes.HEAD_HIGH + SideManSizes.VIEW_ROOM)
        }
    }

    /** About the middle of the head. He looks forward: the head leans less than the back. */
    private fun headMiddleY(pose: ManPose): Double {
        val lean = pose.leanDeg * if (pose.isBarOnBack) 0.55 else 0.75
        val x = pose.shoulder.x - pose.hip.x
        val y = pose.shoulder.y - pose.hip.y
        val forward = if (pose.isBarOnBack) 4.5 else 0.0
        val neckY = pose.hip.y + y * 1.12 - x / hypot(x, y).coerceAtLeast(1e-6) * forward
        return neckY + SideManSizes.HEAD_UP * cos(Math.toRadians(lean))
    }
}
