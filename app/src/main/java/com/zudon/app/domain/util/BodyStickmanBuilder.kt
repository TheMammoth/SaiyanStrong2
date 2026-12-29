package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPosition
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.RomResult
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A labelled moment of the rep; [fraction] is 0..1 along the slider. */
data class MotionTick(val fraction: Float, val label: String)

private typealias P = SidePoint

/** A whole rep of a body. [sideAt] and [manAt] take the slider position (0..1). */
class BodyMotion(
    /** How far the bar rises in the drawing; null when no distance is claimed (the presses, or a body that can't reach the bottom). */
    val barTravelCm: Double?,
    val ticks: List<MotionTick>,
    /** Squat bottom / deadlift start, degrees forward of vertical. */
    val shinLeanDeg: Double? = null,
    val torsoLeanDeg: Double? = null,
    /** Where the joints and the bar are, for joint demand; null for lifts that need a front view. */
    val sideAt: ((Float) -> SideView)? = null,
    /** The pose for the man seen from the side; null for the presses. */
    val manAt: ((Float) -> ManPose)? = null,
    /** The man of a press; null for the lifts from the side, and when his file is broken. */
    val press: PressMan? = null,
    /** "Me" in a press: the distance the app uses. */
    val appWay: RomResult? = null
)

/**
 * Draws a rep from the user's own lengths, in centimetres, seen from the side: x forward from the ankle, y up
 * from the floor. Every limb keeps its length and the bar stays over mid-foot. Only the squat and the deadlift: the presses
 * are drawn from 45 degrees ([pressMotion]).
 */
object BodyStickmanBuilder {
    const val PLATE_RADIUS_CM = 22.5
    /** The drawing agrees with the app's bar distance up to here. */
    const val MATCH_CM = 3.0
    /** Shin angles picked from when the knee travel isn't measured. */
    val SHIN_RANGE_DEG = 15.0..42.0
    private const val DEFAULT_SHIN_DEG = 30.0

    private class Pose(val knee: P, val hip: P, val shoulder: P, val bar: P, val leanDeg: Double)

    /**
     * [romCm] = the distance the app uses for this lift (or style). [shinDeg] forces the squat's shin angle at the bottom.
     * [stopsEarly] = with lengths that can't squat to level thighs with the bar over mid-foot, he only goes as deep as he can.
     */
    fun build(
        body: BodyLengths, lift: LiftType, romCm: Double?, barPosition: BarPosition? = null, shinDeg: Double? = null,
        stopsEarly: Boolean = false
    ): BodyMotion = when (lift) {
        LiftType.SQUAT -> squat(body, romCm, barPosition, shinDeg, stopsEarly)
        LiftType.DEADLIFT -> deadlift(body)
        LiftType.OVERHEAD_PRESS, LiftType.BENCH -> pressMotion(body, lift, figure = null)
    }

    private fun midFoot(b: BodyLengths) = 0.036 * b.heightCm * b.footShare

    /** 0 at both ends of the slider, 1 in the middle. */
    private fun halfRep(progress: Float): Double = 1.0 - abs(progress.coerceIn(0f, 1f) * 2.0 - 1.0)

    /** Slows down towards 1: a joint that straightens at a steady bar speed would snap at the end. */
    private fun slowing(u: Double) = sin(u * PI / 2)

    // ── Squat ──────────────────────────────────────────────────────────────────

    /** Null when the bar can't be balanced over mid-foot in this position. */
    private fun squatPose(b: BodyLengths, shinDeg: Double, thighDeg: Double, thighCm: Double, span: Double): Pose? {
        val knee = P(b.shinCm * sinDeg(shinDeg), b.ankleCm + b.shinCm * cosDeg(shinDeg))
        val hip = knee.up(thighCm, -thighDeg)
        val s = (midFoot(b) - hip.x) / span
        if (abs(s) > 0.985) return null // folded flat: nobody squats like that
        val lean = Math.toDegrees(asin(s))
        return Pose(knee, hip, hip.up(b.torsoCm, lean), hip.up(span, lean), lean)
    }

    private fun squat(b: BodyLengths, romCm: Double?, position: BarPosition?, shinDeg: Double?, stopsEarly: Boolean): BodyMotion {
        // The bar along the back, measured from the shoulder point.
        val span = b.torsoCm + when (position) {
            BarPosition.HIGH_BAR -> 0.01 * b.heightCm
            BarPosition.LOW_BAR -> -0.035 * b.heightCm
            null -> -0.012 * b.heightCm
        }
        /** How far the thighs lean back at the bottom so the hips end at the user's depth; 90 = level. */
        fun bottomThigh(maxShin: Double): Double {
            val hip = b.squatHipCm ?: return 90.0
            val aboveKnee = hip - b.ankleCm - b.shinCm * cosDeg(maxShin)
            return Math.toDegrees(acos((aboveKnee / b.thighCm).coerceIn(-1.0, 1.0)))
        }
        /** How deep he can go, 1 = all the way. */
        var deepest = 1.0
        /** [u] 0 = standing, 1 = bottom. A higher [ease] brings the knees back sooner on the way up, so the hips lead. */
        fun pose(maxShin: Double, u: Double, ease: Double = 1.0): Pose? {
            val down = u * deepest
            return squatPose(b, maxShin * deepest * u.pow(ease), bottomThigh(maxShin) * down, b.thighCm * (1 - b.stanceShortening * down), span)
        }
        fun works(maxShin: Double, ease: Double) = (0..20).all { pose(maxShin, it / 20.0, ease) != null }
        fun travel(maxShin: Double) = pose(maxShin, 0.0)!!.bar.y - pose(maxShin, 1.0)!!.bar.y

        fun workingAngles(range: ClosedFloatingPointRange<Double>) =
            generateSequence(range.start) { it + 0.5 }.takeWhile { it <= range.endInclusive }.filter { works(it, 1.0) }

        // The measured knee travel decides; without it, the angle that fits the app's bar distance best.
        val wanted = shinDeg ?: b.kneeTravelCm?.let { Math.toDegrees(asin((it / b.shinCm).coerceIn(0.0, 0.9))) }
        val shin = when {
            wanted == null -> workingAngles(SHIN_RANGE_DEG)
                .minByOrNull { if (romCm != null) abs(travel(it) - romCm) else abs(it - DEFAULT_SHIN_DEG) }
            works(wanted, 1.0) -> wanted
            else -> workingAngles(0.0..60.0).minByOrNull { abs(it - wanted) }
        } ?: SHIN_RANGE_DEG.endInclusive
        if (stopsEarly) while (deepest > 0.05 && !works(shin, 1.0)) deepest -= 0.05
        val ease = listOf(1.6, 1.3).firstOrNull { works(shin, it) } ?: 1.0
        val bottom = pose(shin, 1.0)

        val parallel = (0..100).firstOrNull { i -> pose(shin, i / 100.0)?.let { it.hip.y <= it.knee.y + 0.5 } ?: false }?.div(200f)
        val ticks = buildList {
            add(MotionTick(0f, "STAND"))
            if (parallel != null && parallel < 0.41f) add(MotionTick(parallel, "PARALLEL"))
            add(MotionTick(0.5f, "BOTTOM"))
            add(MotionTick(1f, "STAND"))
        }
        fun poseAt(progress: Float) =
            pose(shin, halfRep(progress), if (progress > 0.5f) ease else 1.0) ?: pose(shin, 0.0)!!
        return BodyMotion(
            if (bottom == null) null else travel(shin), ticks, shin * deepest, bottom?.leanDeg,
            sideAt = { side(b, poseAt(it)) }, manAt = { man(b, poseAt(it), isBarOnBack = true) }
        )
    }

    // ── Deadlift ───────────────────────────────────────────────────────────────

    private fun deadlift(b: BodyLengths): BodyMotion {
        val mid = midFoot(b)
        val top = b.shoulderCm - sqrt(b.armCm.pow(2) - mid.pow(2))
        val start = PLATE_RADIUS_CM.coerceAtMost(top - 1.0)
        val startShin = Math.toDegrees(asin(((mid + 0.02 * b.heightCm) / b.shinCm).coerceIn(0.0, 0.7)))

        fun pose(barY: Double): Pose {
            // Shins are upright once the bar passes the knees; the shoulders move from just in front of the bar to
            // above the hips at lockout.
            val toKnee = ((barY - start) / (b.kneeCm - start).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
            val aboveKnee = ((barY - b.kneeCm) / (top - b.kneeCm).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
            val shin = startShin * (1 - toKnee)
            val knee = P(b.shinCm * sinDeg(shin), b.ankleCm + b.shinCm * cosDeg(shin))
            val front = mid + 0.02 * b.heightCm
            val shoulderX = front * (1 - aboveKnee * aboveKnee)
            val shoulder = P(shoulderX, barY + sqrt(b.armCm.pow(2) - (shoulderX - mid).pow(2)))
            val hip = backJoint(knee, b.thighCm, shoulder, b.torsoCm)
            val lean = Math.toDegrees(asin(((shoulder.x - hip.x) / b.torsoCm).coerceIn(-1.0, 1.0)))
            return Pose(knee, hip, shoulder, P(mid, barY), lean)
        }
        val kneeFraction = (asin(((b.kneeCm - start) / (top - start)).coerceIn(0.0, 1.0)) / PI).toFloat()
        val setup = pose(start)
        fun poseAt(progress: Float) = pose(start + (top - start) * slowing(halfRep(progress)))
        return BodyMotion(
            top - start,
            listOf(MotionTick(0f, "FLOOR"), MotionTick(kneeFraction, "KNEES"), MotionTick(0.5f, "LOCK"), MotionTick(1f, "FLOOR")),
            startShin, setup.leanDeg, sideAt = { side(b, poseAt(it)) }, manAt = { man(b, poseAt(it), isBarOnBack = false) }
        )
    }

    /** The joint [r1] from [a] and [r2] from [c], on the side away from the bar. */
    private fun backJoint(a: P, r1: Double, c: P, r2: Double): P {
        val d = hypot(c.x - a.x, c.y - a.y).coerceAtLeast(1e-6)
        val along = ((r1 * r1 - r2 * r2 + d * d) / (2 * d)).coerceIn(-r1, r1)
        val off = sqrt((r1 * r1 - along * along).coerceAtLeast(0.0))
        val ux = (c.x - a.x) / d; val uy = (c.y - a.y) / d
        return P(a.x + ux * along - uy * off, a.y + uy * along + ux * off)
    }

    // ── Views ──────────────────────────────────────────────────────────────────

    private fun side(b: BodyLengths, p: Pose) =
        SideView(p.knee.x, p.hip.x, p.shoulder.x, p.shoulder.up(0.11 * b.heightCm, p.leanDeg).x, p.bar.x)

    private fun man(b: BodyLengths, p: Pose, isBarOnBack: Boolean) =
        ManPose(P(0.0, b.ankleCm), p.knee, p.hip, p.shoulder, p.bar, p.leanDeg, isBarOnBack, b.heightCm, b.footShare, b.forearmShare)

    /** [length] up from here, leaning [leanDeg] forward. */
    private fun P.up(length: Double, leanDeg: Double) = P(x + length * sinDeg(leanDeg), y + length * cosDeg(leanDeg))
    private fun sinDeg(d: Double) = sin(Math.toRadians(d))
    private fun cosDeg(d: Double) = cos(Math.toRadians(d))
}
