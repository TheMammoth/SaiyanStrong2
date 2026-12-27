package com.zudon.app.domain.util

import com.zudon.app.domain.model.OpeningInput
import com.zudon.app.domain.model.PanelContent
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.WorkoutSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.IsoFields
import java.util.Locale

/** What a period gives to its opening. Pure. */
object OpeningInputs {
    /** [sessions] = all of them, for the PRs. null = no set in this period. */
    fun of(period: RecapPeriod, sessions: List<WorkoutSession>, zone: ZoneId): OpeningInput? {
        fun WorkoutSession.day(): LocalDate = Instant.ofEpochMilli(dateMs).atZone(zone).toLocalDate()
        val inPeriod = sessions.filter { it.dateMs >= period.startMs && it.dateMs < period.endMs }.sortedBy { it.dateMs }
        val logs = inPeriod.flatMap { session -> session.exerciseLogs.sortedBy { it.orderIndex } }.filter { it.sets.isNotEmpty() }
        if (logs.isEmpty()) return null
        val record = bestRecord(period, sessions)
        val start = Instant.ofEpochMilli(period.startMs).atZone(zone).toLocalDate()
        return OpeningInput(
            kind = period.kind,
            lifts = logs.groupBy { it.exercise.id }.values.map { same -> OpeningInput.Lift(artFor(same.first().exercise), same.sumOf { it.sets.size }) },
            parts = inPeriod.groupBy { partName(period.kind, it.day()) }.map { (name, part) ->
                OpeningInput.Part(name, bestSet(part.flatMap { session -> session.exerciseLogs.flatMap { it.sets } }, except = record?.second))
            },
            record = record?.let { (art, set) -> PanelContent.Record(art, set.weightKg, set.reps) },
            totalKg = inPeriod.sumOf { it.totalVolumeKg },
            sets = logs.sumOf { it.sets.size },
            label = when (period.kind) {
                RecapKind.WEEK -> "Week ${start.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
                RecapKind.MONTH -> start.month.getDisplayName(TextStyle.FULL, Locale.US)
            }
        )
    }

    private fun partName(kind: RecapKind, day: LocalDate): String = when (kind) {
        RecapKind.WEEK -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
        RecapKind.MONTH -> "Week ${(day.dayOfMonth - 1) / 7 + 1}"
    }

    private fun bestSet(sets: List<SetLog>, except: SetLog?): PanelContent.BestSet? =
        sets.filter { it !== except && it.setType != SetType.WARMUP && it.weightKg > 0 && it.reps > 0 }
            .maxByOrNull { PersonalRecord.epley(it.weightKg, it.reps) }?.let { PanelContent.BestSet(it.weightKg, it.reps) }

    /** By the rule of [RecapCalculator], so the red page and the "PRs" of the recap that opens after it always agree. */
    private fun bestRecord(period: RecapPeriod, sessions: List<WorkoutSession>): Pair<LiftArt, SetLog>? {
        val bestBefore = HashMap<Int, Double>()
        val records = ArrayList<Pair<LiftArt, SetLog>>()
        sessions.filter { it.dateMs < period.endMs }.sortedBy { it.dateMs }.forEach { session ->
            session.exerciseLogs.forEach { log ->
                log.sets.forEach { set ->
                    val oneRmKg = PersonalRecord.epley(set.weightKg, set.reps)
                    val previous = bestBefore[log.exercise.id]
                    if (session.dateMs >= period.startMs && set.setType != SetType.WARMUP && previous != null && oneRmKg > previous + 1e-9) {
                        records += artFor(log.exercise) to set
                    }
                    if (previous == null || oneRmKg > previous) bestBefore[log.exercise.id] = oneRmKg
                }
            }
        }
        return records.maxByOrNull { (_, set) -> PersonalRecord.epley(set.weightKg, set.reps) }
    }
}
