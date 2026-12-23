package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.DemandJoint
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.NodeId
import kotlin.math.abs
import kotlin.math.max

/** Where one set slowed: height above the rep's lowest point and the rep's whole distance. */
data class StickPoint(val heightCm: Double, val romCm: Double, val massKg: Double) {
    val fraction: Double get() = (heightCm / romCm).coerceIn(0.0, 1.0)
}

sealed interface StickingPattern {
    /** Fewer than [WeakPointFinder.MIN_SETS] heavy sets filmed. */
    data class NeedsSets(val more: Int) : StickingPattern
    /** Most heavy sets never clearly slow down on the way up. */
    data class NoClearPoint(val sets: Int) : StickingPattern
    /** They slow, but at different heights. */
    data class Scattered(val sets: Int) : StickingPattern
    /** [matching] of [sets] slow at about [fraction] of the way up. */
    data class Found(val fraction: Double, val romCm: Double, val massKg: Double, val matching: Int, val sets: Int) : StickingPattern {
        val heightCm: Double get() = fraction * romCm
    }
}

object WeakPointFinder {
    const val MIN_SETS = 3
    const val MAX_SETS = 5
    /** Heavy = at least this share of the estimated 1RM. */
    const val HEAVY_SHARE = 0.80
    /** Sticking points this close together (share of the distance) are the same one. */
    const val MAX_SPREAD = 0.15
    /** Hips against knees closer than this to half and half is too close to call. */
    private const val CLEAR_SHARE = 0.55

    /** One entry per heavy set; null = that set had no clear sticking point. */
    fun find(heavySets: List<StickPoint?>): StickingPattern {
        val total = heavySets.size
        if (total < MIN_SETS) return StickingPattern.NeedsSets(MIN_SETS - total)
        val points = heavySets.filterNotNull().sortedBy { it.fraction }
        if (points.size * 2 <= total) return StickingPattern.NoClearPoint(total)
        // The biggest group that fits in the spread; of equal ones the tightest.
        val group = points.indices
            .map { i -> points.drop(i).takeWhile { it.fraction - points[i].fraction <= MAX_SPREAD + 1e-9 } }
            .maxWith(compareBy<List<StickPoint>> { it.size }.thenByDescending { it.last().fraction - it.first().fraction })
        if (group.size < MIN_SETS || group.size * 2 <= total) return StickingPattern.Scattered(total)
        return StickingPattern.Found(
            fraction = median(group.map { it.fraction }), romCm = median(group.map { it.romCm }),
            massKg = median(group.map { it.massKg }), matching = group.size, sets = total
        )
    }

    /** Joint demand on the way up, where the bar has covered [fraction] of its distance. Null without a side view. */
    fun demandAt(motion: BodyMotion, lift: LiftType, fraction: Double, loadKg: Double, bodyweightKg: Double): JointDemand? {
        val sideAt = motion.sideAt ?: return null
        // The way up is the first half of the deadlift's slider and the second half of the squat's.
        val start = if (lift == LiftType.DEADLIFT) 0f else 0.5f
        fun barY(p: Float) = motion.nodesAt(p).first { it.id == NodeId.BAR }.y.toDouble()
        val bottom = barY(start)
        val top = barY(start + 0.5f)
        val p = (0..100).map { start + it / 200f }.minBy { abs((bottom - barY(it)) / (bottom - top) - fraction) }
        return JointDemandCalculator.at(sideAt(p), loadKg, bodyweightKg)
    }

    /** The joint that works hardest in every one of [demands]; null when it's too close to call. */
    fun hardestJoint(demands: List<JointDemand>): DemandJoint? = when {
        demands.isEmpty() || demands.any { max(it.hipNm, it.kneeNm) <= 0.0 } -> null
        demands.all { it.hipShare >= CLEAR_SHARE } -> DemandJoint.HIPS
        demands.all { it.hipShare <= 1 - CLEAR_SHARE } -> DemandJoint.KNEES
        else -> null
    }

    private fun median(values: List<Double>): Double {
        val s = values.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }
}
