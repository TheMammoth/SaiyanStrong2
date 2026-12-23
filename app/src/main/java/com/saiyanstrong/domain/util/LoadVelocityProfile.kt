package com.saiyanstrong.domain.util

import kotlin.math.abs
import kotlin.math.sqrt

/** Lifts with a minimum velocity threshold (MVT) default, m/s. */
enum class MvtLift(val label: String, val defaultMvtMs: Double) {
    DEADLIFT("Deadlift", 0.15),
    SQUAT("Squat", 0.30),
    BENCH("Bench press", 0.17),
    OVERHEAD_PRESS("Overhead press", 0.19);

    companion object {
        /** Same name rules as the Home "Big Three", plus the overhead press. Null = no speed-based e1RM. */
        fun of(exerciseName: String): MvtLift? {
            val n = exerciseName.lowercase()
            return when {
                "squat" in n && "barbell" in n -> SQUAT
                "bench press" in n && "barbell" in n && "incline" !in n && "decline" !in n -> BENCH
                "deadlift" in n && "romanian" !in n && "stiff" !in n -> DEADLIFT
                "overhead press" in n -> OVERHEAD_PRESS
                else -> null
            }
        }
    }
}

/** One analysed set: weight and the fastest rep's mean velocity. */
data class LoadVelocityPoint(val loadKg: Double, val velocityMs: Double)

sealed interface ProfileResult {
    /** Fewer than [LoadVelocityProfile.MIN_LOADS] loads at least 10% apart. */
    data object NeedsMoreLoads : ProfileResult
    /** The line doesn't slope down (heavier wasn't slower). */
    data class NoSlope(val fit: LineFit) : ProfileResult
    data class Estimate(
        val fit: LineFit,
        val e1rmKg: Double,
        /** ±1 standard error of the e1RM, kg. */
        val standardErrorKg: Double,
        val mvtMs: Double,
    ) : ProfileResult {
        /** The sets don't fit the line well: even less certain than usual. */
        val rough: Boolean get() = fit.r2 < ROUGH_R2
    }
}

/** velocity = intercept + slope × load. */
data class LineFit(val intercept: Double, val slope: Double, val r2: Double, val residualSd: Double, val n: Int, val meanLoad: Double, val sxx: Double)

private const val ROUGH_R2 = 0.8
private const val MIN_LOAD_STEP = 0.10

object LoadVelocityProfile {
    const val MIN_LOADS = 4

    /** Distinct loads, each at least 10% heavier than the previous one counted. */
    fun spreadLoadCount(points: List<LoadVelocityPoint>): Int {
        var count = 0
        var last = Double.NaN
        points.map { it.loadKg }.filter { it > 0 }.sorted().forEach { load ->
            if (last.isNaN() || load >= last * (1 + MIN_LOAD_STEP) - 1e-9) {
                count++
                last = load
            }
        }
        return count
    }

    fun fit(points: List<LoadVelocityPoint>): LineFit? {
        val n = points.size
        if (n < 2) return null
        val mx = points.sumOf { it.loadKg } / n
        val my = points.sumOf { it.velocityMs } / n
        val sxx = points.sumOf { (it.loadKg - mx) * (it.loadKg - mx) }
        if (sxx <= 0.0) return null
        val sxy = points.sumOf { (it.loadKg - mx) * (it.velocityMs - my) }
        val slope = sxy / sxx
        val intercept = my - slope * mx
        val ssRes = points.sumOf { val e = it.velocityMs - (intercept + slope * it.loadKg); e * e }
        val ssTot = points.sumOf { (it.velocityMs - my) * (it.velocityMs - my) }
        val r2 = if (ssTot > 0) 1 - ssRes / ssTot else 1.0
        val sd = if (n > 2) sqrt(ssRes / (n - 2)) else 0.0
        return LineFit(intercept, slope, r2, sd, n, mx, sxx)
    }

    /** e1RM = load where the line reaches [mvtMs]; SE by inverse prediction of the mean response. */
    fun estimate(points: List<LoadVelocityPoint>, mvtMs: Double): ProfileResult {
        if (spreadLoadCount(points) < MIN_LOADS) return ProfileResult.NeedsMoreLoads
        val fit = fit(points) ?: return ProfileResult.NeedsMoreLoads
        if (fit.slope >= 0.0) return ProfileResult.NoSlope(fit)
        val x0 = (mvtMs - fit.intercept) / fit.slope
        val se = fit.residualSd / abs(fit.slope) * sqrt(1.0 / fit.n + (x0 - fit.meanLoad) * (x0 - fit.meanLoad) / fit.sxx)
        return ProfileResult.Estimate(fit, x0, se, mvtMs)
    }

    /** "Learn my MVT": median mean velocity of analysed singles at RPE 10; null when there are none. */
    fun learnedMvt(singleVelocities: List<Double>): Double? {
        val v = singleVelocities.filter { it > 0 }.sorted()
        if (v.isEmpty()) return null
        return if (v.size % 2 == 1) v[v.size / 2] else (v[v.size / 2 - 1] + v[v.size / 2]) / 2
    }
}
