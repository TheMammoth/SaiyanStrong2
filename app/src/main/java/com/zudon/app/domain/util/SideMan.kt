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
    val footShare: Double = 1.0
)

/** The lifts that are drawn with the man. The bench and the overhead press keep the stick figure. */
val LiftType.isDrawnFromTheSide: Boolean get() = this == LiftType.SQUAT || this == LiftType.DEADLIFT

/** The three numbers under the man. */
data class ManNumbers(val backDeg: Int, val hipToBarCm: Int, val kneeToBarCm: Int)

fun ManPose.numbers() = ManNumbers(abs(leanDeg).roundToInt(), abs(hip.x - bar.x).roundToInt(), abs(knee.x - bar.x).roundToInt())

/**
 * How thick he is, in cm, from docs/side_man/preview.html. The same for everybody: only the lengths between the joints change.
 * Change his look here.
 */
object SideManSizes {
    const val HIP = 14.5
    const val THIGH = 13.5
    const val KNEE = 8.8
    const val CALF = 9.2
    const val ANKLE = 5.2
    /** How far the leg on the other side stands behind. */
    const val FAR_LEG_BACK = 5.0
    const val PELVIS = 14.0
    const val WAIST = 13.0
    const val CHEST = 16.5
    const val UPPER_CHEST = 11.5
    const val NECK = 6.5
    const val HEAD_WIDE = 10.8
    const val HEAD_HIGH = 13.0
    /** From the neck to the middle of the head. */
    const val HEAD_UP = 17.0
    /** How far the body is in front of the line from hip to shoulder, so the bar lies on the back. */
    const val BODY_FORWARD_SQUAT = 5.5
    const val BODY_FORWARD_DEADLIFT = 1.0
    const val SHOULDER = 10.0
    const val ELBOW = 6.8
    const val WRIST = 4.4
    const val HAND = 5.4
    /** Elbow to hand in the squat. */
    const val FOREARM_LENGTH = 21.0
    const val PLATE = BodyStickmanBuilder.PLATE_RADIUS_CM
    val PLATE_RINGS = listOf(17.5, 8.0)
    const val RING_LINE = 1.5
    const val BAR_END_SQUAT = 2.6
    const val BAR_END_DEADLIFT = 3.4
    /** Height of a picture next to his body height, and the least room over his head with the floor's strip (cm). */
    const val VIEW = 1.158
    const val VIEW_ON_EXERCISE_PAGE = 1.137
    const val VIEW_ROOM = 20.0
    /** The gap between two parts. */
    const val GAP = 1.5
    /** The box of a box squat: from this far behind the hip, and how long. */
    const val BOX_BEHIND = 24.0
    const val BOX_LENGTH = 42.0
}

/** A part with round ends of different size. */
data class Limb(val from: SidePoint, val fromRadius: Double, val to: SidePoint, val toRadius: Double)

/** An egg that leans [leanDeg] forward. */
data class ManHead(val middle: SidePoint, val leanDeg: Double)

/** What the man is made of. Parts with a gap between them are separate. */
sealed interface ManPart {
    data class Body(val limbs: List<Limb>, val head: ManHead? = null) : ManPart
    data class Plate(val middle: SidePoint) : ManPart
    data class BarEnd(val middle: SidePoint, val radius: Double) : ManPart
    data class Box(val left: Double, val right: Double, val top: Double) : ManPart
}

/** The man for a pose. The only place that knows his shape: the app and scripts/make_squat_drawings.py both use it. */
object SideMan {

    /** From back to front. [boxUnder] = where the hip is when he sits on a box. */
    fun partsOf(pose: ManPose, boxUnder: SidePoint? = null): List<ManPart> = buildList {
        boxUnder?.let {
            val left = it.x - SideManSizes.BOX_BEHIND
            add(ManPart.Box(left, left + SideManSizes.BOX_LENGTH, it.y - SideManSizes.HIP))
        }
        add(ManPart.Body(leg(pose, -SideManSizes.FAR_LEG_BACK)))
        if (pose.isBarOnBack) add(ManPart.Plate(pose.bar))
        add(body(pose))
        add(ManPart.Body(leg(pose, 0.0)))
        if (pose.isBarOnBack) {
            val elbow = elbowOf(pose)
            val middle = along(elbow, pose.bar, 0.35)
            add(ManPart.Body(listOf(Limb(shoulderOf(pose), SideManSizes.SHOULDER, elbow, SideManSizes.ELBOW))))
            add(
                ManPart.Body(
                    listOf(
                        Limb(elbow, 6.6, middle, 6.4), Limb(middle, 6.4, pose.bar, SideManSizes.WRIST),
                        Limb(pose.bar, SideManSizes.HAND, pose.bar, SideManSizes.HAND)
                    )
                )
            )
            add(ManPart.BarEnd(pose.bar, SideManSizes.BAR_END_SQUAT))
        } else {
            val shoulder = shoulderOf(pose)
            val elbow = along(shoulder, pose.bar, 0.5, forward = -1.0)
            add(
                ManPart.Body(
                    listOf(
                        Limb(shoulder, SideManSizes.SHOULDER, elbow, SideManSizes.ELBOW),
                        Limb(elbow, SideManSizes.ELBOW, along(shoulder, pose.bar, 0.94), 4.2)
                    )
                )
            )
            add(ManPart.Plate(pose.bar))
            add(ManPart.BarEnd(pose.bar, SideManSizes.BAR_END_DEADLIFT))
        }
    }

    /** With the bar on the back always below and behind the bar, however far he leans. */
    fun elbowOf(pose: ManPose): SidePoint {
        val angle = Math.toRadians(16 + pose.leanDeg * 0.5)
        return SidePoint(pose.bar.x - SideManSizes.FOREARM_LENGTH * sin(angle), pose.bar.y - SideManSizes.FOREARM_LENGTH * cos(angle))
    }

    /** How many cm have to fit into the height of a picture, so he is seen whole when he stands. [share] = of his body height. */
    fun viewHeightCm(motion: BodyMotion, share: Double = SideManSizes.VIEW): Double {
        val manAt = motion.manAt ?: return 0.0
        return listOf(0f, 0.5f).maxOf { progress ->
            val pose = manAt(progress)
            maxOf(share * pose.heightCm, headOf(pose).middle.y + SideManSizes.HEAD_HIGH + SideManSizes.VIEW_ROOM)
        }
    }

    private fun leg(pose: ManPose, back: Double): List<Limb> {
        fun moved(point: SidePoint) = SidePoint(point.x + back, point.y)
        val hip = moved(pose.hip)
        val knee = moved(pose.knee)
        val ankle = moved(pose.ankle)
        val thigh = along(hip, knee, 0.4, forward = 1.0)
        val calf = along(knee, ankle, 0.32, forward = -2.2)
        val foot = pose.footShare
        return listOf(
            Limb(hip, SideManSizes.HIP, thigh, SideManSizes.THIGH), Limb(thigh, SideManSizes.THIGH, knee, SideManSizes.KNEE),
            Limb(knee, SideManSizes.KNEE, calf, SideManSizes.CALF), Limb(calf, SideManSizes.CALF, ankle, SideManSizes.ANKLE),
            Limb(SidePoint(ankle.x - 3.5, 4.6), 4.4, SidePoint(ankle.x + 18 * foot, 3.6), 3.3),
            Limb(ankle, SideManSizes.ANKLE, SidePoint(ankle.x + 9 * foot, 5.0), 3.8)
        )
    }

    private fun forwardOf(pose: ManPose) = if (pose.isBarOnBack) SideManSizes.BODY_FORWARD_SQUAT else SideManSizes.BODY_FORWARD_DEADLIFT

    private fun shoulderOf(pose: ManPose) = along(pose.hip, pose.shoulder, 0.95, forwardOf(pose) - 1)

    private fun neckOf(pose: ManPose) = along(pose.hip, pose.shoulder, 1.12, forwardOf(pose) - 1)

    /** He looks forward: the head leans less than the back. */
    private fun headOf(pose: ManPose): ManHead {
        val lean = pose.leanDeg * if (pose.isBarOnBack) 0.55 else 0.75
        val neck = neckOf(pose)
        val radians = Math.toRadians(lean)
        return ManHead(SidePoint(neck.x + SideManSizes.HEAD_UP * sin(radians), neck.y + SideManSizes.HEAD_UP * cos(radians)), lean)
    }

    private fun body(pose: ManPose): ManPart.Body {
        val forward = forwardOf(pose)
        val waist = along(pose.hip, pose.shoulder, 0.34, forward * 0.5)
        val chest = along(pose.hip, pose.shoulder, 0.72, forward + 1)
        val upper = along(pose.hip, pose.shoulder, 0.97, forward)
        val neck = neckOf(pose)
        val head = headOf(pose)
        return ManPart.Body(
            listOf(
                Limb(pose.hip, SideManSizes.PELVIS, waist, SideManSizes.WAIST), Limb(waist, SideManSizes.WAIST, chest, SideManSizes.CHEST),
                Limb(chest, SideManSizes.CHEST, upper, SideManSizes.UPPER_CHEST), Limb(upper, SideManSizes.UPPER_CHEST, neck, SideManSizes.NECK),
                Limb(neck, SideManSizes.NECK, head.middle, 6.0)
            ),
            head
        )
    }

    /** The point after [share] of the way, [forward] cm to the right of it. */
    private fun along(from: SidePoint, to: SidePoint, share: Double, forward: Double = 0.0): SidePoint {
        val x = to.x - from.x
        val y = to.y - from.y
        val length = hypot(x, y).coerceAtLeast(1e-6)
        return SidePoint(from.x + x * share + y / length * forward, from.y + y * share - x / length * forward)
    }
}
