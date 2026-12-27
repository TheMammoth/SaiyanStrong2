package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPosition
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.NodeId
import com.zudon.app.domain.model.NodePosition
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

/** A whole rep of a body. [nodesAt] and [manAt] take the slider position (0..1). */
class BodyMotion(
    /** How far the bar rises in the drawing; null when no distance is claimed (overhead press). */
    val barTravelCm: Double?,
    val ticks: List<MotionTick>,
    /** Squat bottom / deadlift start, degrees forward of vertical. */
    val shinLeanDeg: Double? = null,
    val torsoLeanDeg: Double? = null,
    /** Where the joints and the bar are, for joint demand; null for lifts that need a front view. */
    val sideAt: ((Float) -> SideView)? = null,
    /** The pose for the man seen from the side; null for lifts that keep the stick figure. */
    val manAt: ((Float) -> ManPose)? = null,
    val nodesAt: (Float) -> List<NodePosition>
)

/**
 * Draws a rep from the user's own lengths, in centimetres, seen from the side: x forward from the ankle, y up
 * from the floor. Every limb keeps its length and the bar stays over mid-foot in the squat and deadlift. The
 * result uses the same normalized nodes as [StickmanKinematics].
 */
object BodyStickmanBuilder {
    const val PLATE_RADIUS_CM = 22.5
    /** The drawing agrees with the app's bar distance up to here. */
    const val MATCH_CM = 3.0
    /** Shin angles picked from when the knee travel isn't measured. */
    val SHIN_RANGE_DEG = 15.0..42.0
    private const val DEFAULT_SHIN_DEG = 30.0
    private const val SCALE = 0.80
    /** Smaller, so arms overhead still fit. */
    private const val PRESS_SCALE = 0.72
    private const val FLOOR_Y = 0.93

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
        LiftType.OVERHEAD_PRESS -> press(body)
        LiftType.BENCH -> bench(body, romCm)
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
        ) { progress -> nodes(b, poseAt(progress), halfGrip = 0.12 * b.heightCm) }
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
        ) { progress -> nodes(b, poseAt(progress), halfGrip = 0.09 * b.heightCm) }
    }

    /** The joint [r1] from [a] and [r2] from [c], on the side away from the bar. */
    private fun backJoint(a: P, r1: Double, c: P, r2: Double): P {
        val d = hypot(c.x - a.x, c.y - a.y).coerceAtLeast(1e-6)
        val along = ((r1 * r1 - r2 * r2 + d * d) / (2 * d)).coerceIn(-r1, r1)
        val off = sqrt((r1 * r1 - along * along).coerceAtLeast(0.0))
        val ux = (c.x - a.x) / d; val uy = (c.y - a.y) / d
        return P(a.x + ux * along - uy * off, a.y + uy * along + ux * off)
    }

    // ── Overhead press ─────────────────────────────────────────────────────────

    private fun press(b: BodyLengths): BodyMotion {
        val knee = P(0.0, b.kneeCm); val hip = P(0.0, b.hipCm); val shoulder = P(0.0, b.shoulderCm)
        val rack = P(0.07 * b.heightCm, b.shoulderCm + 0.01 * b.heightCm)
        return BodyMotion(
            null, listOf(MotionTick(0f, "RACK"), MotionTick(0.5f, "LOCK"), MotionTick(1f, "RACK"))
        ) { progress ->
            val u = slowing(halfRep(progress))
            // Around the face first, then back over the shoulders.
            val bar = P(rack.x * (1 - u * u), rack.y + (b.shoulderCm + b.armCm - rack.y) * u)
            nodes(b, Pose(knee, hip, shoulder, bar, 0.0), halfGrip = 0.10 * b.heightCm, scale = PRESS_SCALE, bentElbows = true)
        }
    }

    // ── Bench press ────────────────────────────────────────────────────────────

    private fun bench(b: BodyLengths, romCm: Double?): BodyMotion {
        val h = b.heightCm
        val lying = 0.30 * h // the middle of the body on a bench of normal height
        val hip = P(0.10 * h, lying)
        val shoulder = P(hip.x - b.torsoCm, lying)
        val kneeX = hip.x + sqrt((b.thighCm.pow(2) - (b.kneeCm - lying).pow(2)).coerceAtLeast(0.0))
        val travel = (romCm ?: (0.2 * h)).coerceIn(1.0, b.armCm - 0.03 * h)
        return BodyMotion(
            travel, listOf(MotionTick(0f, "LOCK"), MotionTick(0.5f, "CHEST"), MotionTick(1f, "LOCK"))
        ) { progress ->
            val down = halfRep(progress)
            val bar = P(shoulder.x, lying + b.armCm - travel * down)
            val elbowOut = 0.10 * h * down
            val pose = Pose(P(kneeX, b.kneeCm), hip, shoulder, bar, 90.0)
            nodes(b, pose, halfGrip = 0.10 * h, ankleX = kneeX, head = P(shoulder.x - 0.11 * h, lying), elbowShift = elbowOut)
        }
    }

    // ── Nodes ──────────────────────────────────────────────────────────────────

    private fun side(b: BodyLengths, p: Pose) =
        SideView(p.knee.x, p.hip.x, p.shoulder.x, p.shoulder.up(0.11 * b.heightCm, p.leanDeg).x, p.bar.x)

    private fun man(b: BodyLengths, p: Pose, isBarOnBack: Boolean) =
        ManPose(P(0.0, b.ankleCm), p.knee, p.hip, p.shoulder, p.bar, p.leanDeg, isBarOnBack, b.heightCm, b.footShare)

    private fun nodes(
        b: BodyLengths, p: Pose, halfGrip: Double, scale: Double = SCALE, ankleX: Double = 0.0,
        head: P = p.shoulder.up(0.11 * b.heightCm, p.leanDeg), elbowShift: Double = 0.0, bentElbows: Boolean = false
    ): List<NodePosition> {
        val h = b.heightCm
        val out = mutableListOf<NodePosition>()
        fun add(id: NodeId, q: P) {
            out += NodePosition(id, (0.5 + q.x / h * scale).toFloat(), (FLOOR_Y - q.y / h * scale).toFloat())
        }
        fun pair(left: NodeId, right: NodeId, q: P, half: Double) { add(left, P(q.x - half, q.y)); add(right, P(q.x + half, q.y)) }

        val shoulderHalf = 0.09 * h
        val elbow = if (bentElbows) {
            // Elbows below and in front of the bar.
            val lower = b.armCm - b.upperArmCm
            backJoint(p.bar, lower, p.shoulder, b.upperArmCm)
        } else P((p.shoulder.x + p.bar.x) / 2 + elbowShift, (p.shoulder.y + p.bar.y) / 2)

        add(NodeId.HEAD, head); add(NodeId.NECK_BASE, p.shoulder); add(NodeId.HIP_CENTER, p.hip); add(NodeId.BAR, p.bar)
        pair(NodeId.L_SHOULDER, NodeId.R_SHOULDER, p.shoulder, shoulderHalf)
        pair(NodeId.L_ELBOW, NodeId.R_ELBOW, elbow, (shoulderHalf + halfGrip) / 2)
        pair(NodeId.L_WRIST, NodeId.R_WRIST, p.bar, halfGrip)
        pair(NodeId.L_HIP, NodeId.R_HIP, p.hip, 0.055 * h)
        pair(NodeId.L_KNEE, NodeId.R_KNEE, p.knee, 0.050 * h)
        pair(NodeId.L_ANKLE, NodeId.R_ANKLE, P(ankleX, b.ankleCm), 0.045 * h)
        pair(NodeId.L_TOE, NodeId.R_TOE, P(ankleX + 0.11 * h, 0.0), 0.045 * h)
        return out
    }

    /** [length] up from here, leaning [leanDeg] forward. */
    private fun P.up(length: Double, leanDeg: Double) = P(x + length * sinDeg(leanDeg), y + length * cosDeg(leanDeg))
    private fun sinDeg(d: Double) = sin(Math.toRadians(d))
    private fun cosDeg(d: Double) = cos(Math.toRadians(d))
}
