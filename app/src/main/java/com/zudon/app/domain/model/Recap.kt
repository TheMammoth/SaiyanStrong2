package com.zudon.app.domain.model

import com.zudon.app.domain.util.WorkSummary
import kotlinx.serialization.Serializable

enum class RecapKind { WEEK, MONTH }

/** A finished recap period, [startMs] inclusive to [endMs] exclusive (local time). */
data class RecapPeriod(val kind: RecapKind, val startMs: Long, val endMs: Long)

/** One saved analysis, as the recap needs it. */
data class RecapAnalysis(
    val createdAtMs: Long,
    val exerciseId: Int,
    val exerciseName: String,
    val massKg: Double?,
    /** The stored (fastest) rep's mean velocity. */
    val bestMeanVelocityMs: Double?,
    val velocityLoss: Double?,
    /** Null for analyses without a set. */
    val setType: SetType?,
)

data class LiftBest(val exercise: Exercise, val e1rmKg: Double, /** vs the best before the period; null = first time. */ val changeKg: Double?) {
    val exerciseName: String get() = exercise.name
}

data class FastestRep(val exerciseName: String, /** (weight kg, mean velocity m/s), lightest first. */ val byWeight: List<Pair<Double, Double>>)

data class PowerProgress(
    val earned: Int,
    val totalAtEnd: Int,
    val stageAtStart: ZudonStage,
    val stage: ZudonStage,
    val nextStage: ZudonStage?,
    /** 0..1 of the way from [stage] to [nextStage]. */
    val progress: Float,
)

data class MilestoneHit(val id: String, val title: String, val atMs: Long)

data class Recap(
    val period: RecapPeriod,
    val sessions: Int,
    val sets: Int,
    val volumeKg: Double,
    val prCount: Int,
    val liftBests: List<LiftBest>,
    /** Average speed loss over analysed work sets (warm-ups left out); null when none. */
    val avgSpeedLoss: Double?,
    val speedLossSets: Int,
    val fastestReps: List<FastestRep>,
    val power: PowerProgress,
    val milestones: List<MilestoneHit>,
    /** Null = not worked out. */
    val work: WorkSummary? = null,
)

/**
 * One milestone from `assets/recaps/milestones.json`. Types: FIRST_ANALYSIS; LIFT_WEIGHT (lift, kg —
 * first set at or above); E1RM_HIGH (lift or "ANY" — a new estimated-1RM high, can repeat);
 * SESSIONS_IN_MONTH (count — can repeat); POWER_STAGE (stage — a ZudonStage name); TOTAL_SESSIONS (count).
 * Lifts: DEADLIFT, SQUAT, BENCH, OVERHEAD_PRESS.
 */
@Serializable
data class MilestoneDef(
    val id: String,
    val title: String,
    val type: String,
    val lift: String? = null,
    val kg: Double? = null,
    val count: Int? = null,
    val stage: String? = null,
)

/** A milestone and when it was first reached (null = locked). */
data class MilestoneStatus(val def: MilestoneDef, val firstReachedMs: Long?)
