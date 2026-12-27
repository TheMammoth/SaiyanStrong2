package com.zudon.app.domain.util

import com.zudon.app.domain.model.ExerciseMotion
import com.zudon.app.domain.model.MotionKind
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** What a moving panel shows at one moment. Two equal ones look the same, so the panel isn't drawn again. */
data class MotionMoment(
    val frame: Int,
    /** He drives the weight, or lets it fall. */
    val isFast: Boolean,
    /** 1 = towards the last frame, −1 = back, 0 = he waits. */
    val direction: Int,
    /** Since the hit of this round; null = not yet, or there is none. */
    val hitSeconds: Float?,
    /** How strong the speed lines are, 0 to 1. */
    val force: Float,
    /** Which speed lines: they change while they are strong. */
    val lines: Int,
    /** 0 = the first rep. */
    val round: Int
) {
    /** 1 at the hit, then quickly less. */
    val boom: Float get() = hitSeconds?.let { exp(-it * 5) } ?: 0f
}

/** The speed of the moving panels: `PH` and `at()` in docs/moving_man/preview.html. Change how fast he is here. */
object MotionTiming {
    private enum class Curve(val at: (Float) -> Float) {
        EVEN({ it }),
        SOFT({ it * it * (3 - 2 * it) }),
        /** Explosive: fast at first. */
        OUT({ 1 - (1 - it).pow(3) }),
        /** Faster and faster. */
        FALL({ it.pow(2.4f) })
    }

    /** A part of a rep, [from] and [to] between the first frame (0) and the last (1). [isHit] = it begins with the hit. */
    private class Phase(
        val seconds: Float, val from: Float, val to: Float, val curve: Curve = Curve.EVEN, val isFast: Boolean = false, val isHit: Boolean = false
    )

    private val Floor = listOf(
        Phase(0.5f, 0f, 0f), Phase(0.5f, 0f, 1f, Curve.OUT, isFast = true), Phase(0.45f, 1f, 1f),
        Phase(0.6f, 1f, 0f, Curve.FALL, isFast = true), Phase(0.95f, 0f, 0f, isHit = true)
    )
    private val Drive = listOf(
        Phase(0.35f, 0f, 0f), Phase(1.15f, 0f, 1f, Curve.SOFT), Phase(0.3f, 1f, 1f),
        Phase(0.42f, 1f, 0f, Curve.OUT, isFast = true), Phase(0.9f, 0f, 0f, isHit = true)
    )
    private val Press = listOf(
        Phase(0.45f, 0f, 0f), Phase(0.42f, 0f, 1f, Curve.OUT, isFast = true), Phase(0.95f, 1f, 1f, isHit = true), Phase(1.1f, 1f, 0f, Curve.SOFT)
    )
    private val Calm = listOf(Phase(0.3f, 0f, 0f), Phase(1.2f, 0f, 1f, Curve.SOFT), Phase(0.35f, 1f, 1f), Phase(1.2f, 1f, 0f, Curve.SOFT))

    /** This long before the hit of a cycle he is fast, and this long after a hit the word stays. */
    private const val RUN_UP = 0.45f
    private const val WORD_SECONDS = 0.85f
    private const val QUIET = 0.12f
    private const val DEFAULT_CYCLE = 4f

    private fun phasesOf(kind: MotionKind): List<Phase>? = when (kind) {
        MotionKind.FLOOR -> Floor
        MotionKind.DRIVE -> Drive
        MotionKind.PRESS -> Press
        MotionKind.CALM -> Calm
        MotionKind.CYCLE -> null
    }

    /** One rep, or one round of a cycle. */
    fun roundSeconds(motion: ExerciseMotion): Float =
        phasesOf(motion.kind)?.let { phases -> phases.sumOf { it.seconds.toDouble() }.toFloat() } ?: motion.seconds?.takeIf { it > 0 } ?: DEFAULT_CYCLE

    fun at(motion: ExerciseMotion, seconds: Float): MotionMoment {
        val total = roundSeconds(motion)
        val round = (seconds / total).toInt()
        val inRound = seconds % total
        val phases = phasesOf(motion.kind) ?: return cycleAt(motion, seconds, inRound, total, round)
        var left = inRound
        val phase = phases.firstOrNull { if (left < it.seconds) true else { left -= it.seconds; false } } ?: phases.last()
        val share = (left / phase.seconds).coerceIn(0f, 1f)
        val place = phase.from + (phase.to - phase.from) * phase.curve.at(share)
        return moment(
            seconds, (place * (motion.frames - 1)).roundToInt(), phase.isFast, sign(phase.to - phase.from).toInt(), share,
            left.takeIf { phase.isHit }, round
        )
    }

    private fun cycleAt(motion: ExerciseMotion, seconds: Float, inRound: Float, total: Float, round: Int): MotionMoment {
        val frame = (inRound / total * motion.frames).toInt() % motion.frames
        val afterHit = motion.hit?.let { inRound - it.toFloat() / motion.frames * total }
        val isFast = afterHit != null && afterHit < 0 && afterHit > -RUN_UP
        return moment(seconds, frame, isFast, 1, 1 + (afterHit ?: 0f) / RUN_UP, afterHit?.takeIf { it >= 0 && it < 1 }, round)
    }

    private fun moment(seconds: Float, frame: Int, isFast: Boolean, direction: Int, share: Float, hitSeconds: Float?, round: Int): MotionMoment {
        val run = if (isFast) sin(min(1f, share * 1.4f) * PI.toFloat() / 2) * 0.6f else 0f
        val force = maxOf(hitSeconds?.let { exp(-it * 5) } ?: 0f, run)
        return MotionMoment(frame, isFast, direction, hitSeconds, force, if (force > QUIET) (seconds * 16).toInt() % 5 else 0, round)
    }

    /** The sound word: only after the hit of the first rep. [isOn] = "Sound words on screen". */
    fun showsWord(motion: ExerciseMotion, moment: MotionMoment, isOn: Boolean): Boolean =
        isOn && motion.word != null && moment.round == 0 && moment.hitSeconds != null && moment.hitSeconds < WORD_SECONDS
}
