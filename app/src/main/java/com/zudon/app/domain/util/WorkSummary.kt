package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.Muscle
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkMissing
import com.zudon.app.domain.model.WorkResult
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/** Everything needed to turn any logged set into work: mechanics and current ROM per exercise id, and the bodyweight log. */
data class WorkContext(
    val mechanics: Map<Int, ExerciseMechanics>,
    val roms: Map<Int, RomResult>,
    val bodyweights: List<BodyWeightLog>,
    /** Style id → its ROM. */
    val styleRoms: Map<Long, RomResult> = emptyMap()
) {
    fun workFor(exerciseId: Int, set: SetLog): WorkResult {
        val m = mechanics[exerciseId] ?: return WorkResult(null, estimated = false, missing = WorkMissing.NO_ROM)
        return WorkCalculator.workForSet(set, m, bodyweightAt(set.timestampMs), styleRoms[set.styleId] ?: roms[exerciseId])
    }

    /** The bodyweight logged closest to [timeMs]. */
    fun bodyweightAt(timeMs: Long): Double? = bodyweights.closestTo(timeMs)?.weightKg
}

fun List<BodyWeightLog>.closestTo(timeMs: Long): BodyWeightLog? = minByOrNull { abs(it.dateMs - timeMs) }

data class LiftWork(val exerciseName: String, val kilojoules: Double, val estimated: Boolean)

/** Work, hard sets and tonnage of a group of sets (a workout, a week). */
data class WorkSummary(
    /** Null when no set could be calculated. */
    val kilojoules: Double?,
    val estimated: Boolean,
    /** Sets left out of [kilojoules] because the ROM or bodyweight is missing (holds and carries don't count here). */
    val missingSets: Int,
    val sets: Int,
    val hardSets: Int,
    val tonnageKg: Double,
    /** Most work first. */
    val perLift: List<LiftWork>,
    val hardSetsByMuscle: Map<Muscle, Double>
) {
    companion object {
        fun of(logs: List<ExerciseLog>, context: WorkContext): WorkSummary {
            val pairs = logs.flatMap { log -> log.sets.map { log.exercise to it } }
            val results = pairs.map { (exercise, set) -> exercise to context.workFor(exercise.id, set) }
            val done = results.filter { it.second.kilojoules != null }
            return WorkSummary(
                kilojoules = if (done.isEmpty()) null else done.sumOf { it.second.kilojoules!! },
                estimated = done.any { it.second.estimated },
                missingSets = results.count { it.second.missing == WorkMissing.NO_ROM || it.second.missing == WorkMissing.NO_BODYWEIGHT },
                sets = pairs.size,
                hardSets = pairs.count { WorkCalculator.isHardSet(it.second) },
                tonnageKg = pairs.sumOf { it.second.volumeKg },
                perLift = done.groupBy { it.first.id }.values
                    .map { list -> LiftWork(list.first().first.name, list.sumOf { it.second.kilojoules!! }, list.any { it.second.estimated }) }
                    .sortedByDescending { it.kilojoules },
                hardSetsByMuscle = WorkCalculator.hardSetsByMuscle(
                    pairs.mapNotNull { (exercise, set) -> context.mechanics[exercise.id]?.let { set to it } }
                )
            )
        }
    }
}

/** A training week: Monday 00:00 (inclusive) to the next Monday (exclusive), local time. */
data class TrainingWeek(val startMs: Long, val endMs: Long) {
    operator fun contains(timeMs: Long): Boolean = timeMs in startMs until endMs

    companion object {
        fun of(nowMs: Long, weeksAgo: Int = 0, zone: ZoneId = ZoneId.systemDefault()): TrainingWeek {
            val monday = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeksAgo.toLong())
            return TrainingWeek(
                monday.atStartOfDay(zone).toInstant().toEpochMilli(),
                monday.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()
            )
        }
    }
}
