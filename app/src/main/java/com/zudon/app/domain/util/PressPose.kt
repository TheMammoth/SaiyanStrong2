package com.zudon.app.domain.util

import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * How much longer each part is than the one of the drawn, balanced man: 1 = as drawn.
 * [gripCm] = his own grip width; null = it follows the shoulders and the upper arm.
 */
data class PressLengths(
    val thigh: Double = 1.0, val shin: Double = 1.0, val torso: Double = 1.0, val upperArm: Double = 1.0, val forearm: Double = 1.0,
    val shoulder: Double = 1.0, val hip: Double = 1.0, val foot: Double = 1.0, val heightCm: Double = 183.0, val gripCm: Double? = null
)

/** The joints of one picture with other lengths. [grip] = half the grip width, in metres of the drawn man. */
internal class PressPose(val joints: PressJoints, val trunk: TrunkMove, val grip: Double)

/** Port of `pose` and `elbow` in docs/bendable_man/bend.js, the reference. Every bone keeps its length, the feet stay on the floor. */
internal object PressPoser {
    /** Height of the drawn man, in metres. */
    const val DRAWN_HEIGHT = 1.812
    /** Half of the widest grip that's allowed in the bench press: 81 cm. */
    private const val WIDEST_HALF_GRIP_CM = 40.5
    /** Half an own grip width, in metres of the drawn man. */
    private val OWN_GRIP = 0.2..0.47
    private const val TINY = 1e-4

    fun pose(figure: PressFigure, frame: Int, lengths: PressLengths): PressPose {
        val drawn = figure.frames[frame].joints
        val hips = (drawn.left.hip + drawn.right.hip) * 0.5
        val back = (drawn.left.shoulder + drawn.right.shoulder) * 0.5 - hips
        // On the bench the shoulders stay where they are, in the press the feet.
        val newHips = if (figure.isBench) hips + back - back * lengths.torso else drawn.left.let { leg ->
            val up = (leg.knee - leg.ankle) * lengths.shin + (leg.hip - leg.knee) * lengths.thigh
            Vec(hips.x, leg.ankle.y + up.y, leg.ankle.z + up.z + hips.z - leg.hip.z)
        }
        val trunk = TrunkMove(hips, back, newHips, lengths)
        val grip = halfGrip(figure, trunk, drawn, lengths)
        val slower = slower(figure, trunk, drawn, grip, lengths)
        fun side(side: PressSide): PressSide {
            val shoulder = trunk.of(side.shoulder)
            val hip = trunk.of(side.hip)
            val knee: Vec
            val ankle: Vec
            if (figure.isBench) {
                knee = benchKnee(side, hip, lengths)
                val shin = (side.knee - side.ankle) * lengths.shin
                ankle = Vec(knee.x - shin.x, side.ankle.y, knee.z - shin.z)
            } else {
                ankle = Vec(side.ankle.x + hip.x - side.hip.x, side.ankle.y, side.ankle.z)
                knee = ankle + (side.knee - side.ankle) * lengths.shin
            }
            val upperArm = side.upperArm * lengths.upperArm
            val forearm = side.forearm * lengths.forearm
            val wrist = wrist(figure, side, shoulder, grip, slower, longest = upperArm + forearm - TINY)
            return PressSide(
                shoulder, elbow(shoulder, wrist, upperArm, forearm, side), wrist, hip, knee, ankle,
                toe = ankle + (side.toe - side.ankle) * lengths.foot
            )
        }
        val left = side(drawn.left)
        val moved = left.wrist - drawn.left.wrist
        val bar = Vec(0.0, drawn.bar.y + moved.y, drawn.bar.z + moved.z)
        return PressPose(PressJoints(trunk.of(drawn.neck), bar, left, side(drawn.right)), trunk, grip)
    }

    /** How far the left shoulder went to the side. */
    private fun wider(trunk: TrunkMove, drawn: PressJoints) = abs(trunk.of(drawn.left.shoulder).x) - abs(drawn.left.shoulder.x)

    /** The grip goes with the shoulders and, on the bench, with the upper arm. */
    private fun halfGrip(figure: PressFigure, trunk: TrunkMove, drawn: PressJoints, lengths: PressLengths): Double {
        val perCm = DRAWN_HEIGHT / lengths.heightCm
        lengths.gripCm?.let { return (it / 2 * perCm).coerceIn(OWN_GRIP) }
        val grip = figure.grip + wider(trunk, drawn)
        if (!figure.isBench) return grip
        val aside = abs(figure.bottom.left.elbow.x - figure.bottom.left.shoulder.x)
        return minOf(WIDEST_HALF_GRIP_CM * perCm, grip + aside * (lengths.upperArm - 1))
    }

    /**
     * The bar touches the same place and ends where the arms are straight: how much more it moves between these two than the drawn one.
     */
    private fun slower(figure: PressFigure, trunk: TrunkMove, drawn: PressJoints, grip: Double, lengths: PressLengths): Double {
        val arm = figure.lockout.left
        val straight = arm.wrist - arm.shoulder
        val bent = figure.bottom.left.wrist - figure.bottom.left.shoulder
        val longer = (arm.upperArm * lengths.upperArm + arm.forearm * lengths.forearm) / (arm.upperArm + arm.forearm)
        val reach = straight.length * longer
        val aside = abs(straight.x) + (grip - figure.grip) - wider(trunk, drawn)
        val lockoutY = sqrt((reach * reach - aside * aside - straight.z * straight.z).coerceAtLeast(0.01))
        return (lockoutY - bent.y) / (straight.y - bent.y)
    }

    private fun wrist(figure: PressFigure, side: PressSide, shoulder: Vec, grip: Double, slower: Double, longest: Double): Vec {
        val bentY = figure.bottom.left.let { it.wrist.y - it.shoulder.y }
        val y = side.wrist.y - side.shoulder.y
        val wrist = Vec(
            side.wrist.x + sign(side.shoulder.x) * (grip - figure.grip), shoulder.y + bentY + (y - bentY) * slower,
            shoulder.z + side.wrist.z - side.shoulder.z
        )
        val arm = wrist - shoulder
        return if (arm.length > longest) shoulder + arm * (longest / arm.length) else wrist
    }

    /** On the side of the arm where the drawn elbow is. */
    private fun elbow(shoulder: Vec, wrist: Vec, upperArm: Double, forearm: Double, drawn: PressSide): Vec {
        val arm = wrist - shoulder
        val length = arm.length.coerceIn(abs(upperArm - forearm) + TINY, upperArm + forearm - TINY)
        val direction = arm.unit()
        val drawnDirection = (drawn.wrist - drawn.shoulder).unit()
        val drawnElbow = drawn.elbow - drawn.shoulder
        val drawnAside = drawnElbow - drawnDirection * (drawnElbow dot drawnDirection)
        val turned = turned(drawnDirection, direction, drawnAside)
        val aside = (turned - direction * (turned dot direction)).unit()
        val along = (upperArm * upperArm - forearm * forearm + length * length) / (2 * length)
        return shoulder + direction * along + aside * sqrt((upperArm * upperArm - along * along).coerceAtLeast(0.0))
    }

    /** As high as the shin is, as far from the hip as the thigh is long. */
    private fun benchKnee(side: PressSide, hip: Vec, lengths: PressLengths): Vec {
        val kneeY = side.ankle.y + (side.knee.y - side.ankle.y) * lengths.shin
        val drawnThigh = side.knee - side.hip
        val thigh = drawnThigh.length * lengths.thigh
        val up = (kneeY - hip.y).coerceIn(-thigh * 0.98, thigh * 0.98)
        val ahead = Vec(drawnThigh.x, 0.0, drawnThigh.z).unit() * sqrt(thigh * thigh - up * up)
        return Vec(hip.x + ahead.x, hip.y + up, hip.z + ahead.z)
    }
}
