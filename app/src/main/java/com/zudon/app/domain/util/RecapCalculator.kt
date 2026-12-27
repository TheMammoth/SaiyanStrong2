package com.zudon.app.domain.util

import com.zudon.app.domain.model.FastestRep
import com.zudon.app.domain.model.LiftBest
import com.zudon.app.domain.model.MilestoneDef
import com.zudon.app.domain.model.MilestoneHit
import com.zudon.app.domain.model.MilestoneStatus
import com.zudon.app.domain.model.PowerProgress
import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapAnalysis
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.WorkoutSession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Recaps built locally from the logged sessions and saved analyses. */
object RecapCalculator {

    private fun epley(weightKg: Double, reps: Int): Double = if (reps <= 1) weightKg else weightKg * (1.0 + reps / 30.0)

    /** The [count] most recent FINISHED periods (newest first): weeks start Monday, months on the 1st. */
    fun finishedPeriods(kind: RecapKind, nowMs: Long, zone: ZoneId, count: Int = 12): List<RecapPeriod> {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        var currentStart: LocalDate = when (kind) {
            RecapKind.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            RecapKind.MONTH -> today.withDayOfMonth(1)
        }
        val out = ArrayList<RecapPeriod>(count)
        repeat(count) {
            val start = if (kind == RecapKind.WEEK) currentStart.minusWeeks(1) else currentStart.minusMonths(1)
            out += RecapPeriod(kind, start.atStartOfDay(zone).toInstant().toEpochMilli(), currentStart.atStartOfDay(zone).toInstant().toEpochMilli())
            currentStart = start
        }
        return out
    }

    fun build(
        period: RecapPeriod,
        sessions: List<WorkoutSession>,
        analyses: List<RecapAnalysis>,
        milestones: List<MilestoneDef>,
        /** What kJ is calculated from; null = a recap without work. */
        workContext: WorkContext? = null,
    ): Recap {
        val inPeriod = sessions.filter { it.dateMs >= period.startMs && it.dateMs < period.endMs }
        val periodSets = inPeriod.flatMap { s -> s.exerciseLogs.flatMap { log -> log.sets.map { log.exercise to it } } }

        // PRs: a non-warm-up set beating every earlier set's e1RM of that exercise (never the first one).
        var prCount = 0
        val bestBefore = HashMap<Int, Double>()
        sessions.filter { it.dateMs < period.endMs }.sortedBy { it.dateMs }.forEach { s ->
            s.exerciseLogs.forEach { log ->
                log.sets.forEach { set ->
                    val e = epley(set.weightKg, set.reps)
                    val prev = bestBefore[log.exercise.id]
                    if (s.dateMs >= period.startMs && set.setType != SetType.WARMUP && prev != null && e > prev + 1e-9) prCount++
                    if (prev == null || e > prev) bestBefore[log.exercise.id] = e
                }
            }
        }

        // Best e1RM per lift trained this period, vs the best before it.
        val liftBests = periodSets.groupBy { it.first.id }.map { (id, sets) ->
            val best = sets.maxOf { epley(it.second.weightKg, it.second.reps) }
            val earlier = sessions.filter { it.dateMs < period.startMs }
                .flatMap { s -> s.exerciseLogs.filter { it.exercise.id == id }.flatMap { it.sets } }
                .maxOfOrNull { epley(it.weightKg, it.reps) }
            LiftBest(sets.first().first, best, earlier?.let { best - it })
        }.sortedByDescending { it.e1rmKg }.take(5)

        val periodAnalyses = analyses.filter { it.createdAtMs >= period.startMs && it.createdAtMs < period.endMs }
        val losses = periodAnalyses.filter { it.setType != SetType.WARMUP }.mapNotNull { it.velocityLoss }
        val fastest = periodAnalyses.filter { it.massKg != null && it.massKg > 0 && it.bestMeanVelocityMs != null }
            .groupBy { it.exerciseName }
            .map { (name, list) ->
                FastestRep(name, list.groupBy { it.massKg!! }.map { (kg, l) -> kg to l.maxOf { it.bestMeanVelocityMs!! } }.sortedBy { it.first })
            }.sortedBy { it.exerciseName }

        val powerStart = sessions.filter { it.dateMs < period.startMs }.sumOf { it.powerEarned }
        val powerEnd = sessions.filter { it.dateMs < period.endMs }.sumOf { it.powerEarned }

        return Recap(
            period = period,
            sessions = inPeriod.size,
            sets = periodSets.size,
            volumeKg = inPeriod.sumOf { it.totalVolumeKg },
            prCount = prCount,
            liftBests = liftBests,
            avgSpeedLoss = losses.takeIf { it.isNotEmpty() }?.average(),
            speedLossSets = losses.size,
            fastestReps = fastest,
            power = powerProgress(powerStart, powerEnd),
            milestones = milestoneHits(milestones, sessions, analyses).filter { it.atMs >= period.startMs && it.atMs < period.endMs },
            work = workContext?.let { context -> WorkSummary.of(inPeriod.flatMap { it.exerciseLogs }, context) },
        )
    }

    fun stageFor(total: Int): ZudonStage = ZudonStage.entries.filter { it.threshold <= total }.maxByOrNull { it.threshold } ?: ZudonStage.HUMAN

    fun powerProgress(startTotal: Int, endTotal: Int): PowerProgress {
        val stage = stageFor(endTotal)
        val next = ZudonStage.entries.firstOrNull { it.threshold > endTotal }
        val progress = next?.let { ((endTotal - stage.threshold).toFloat() / (it.threshold - stage.threshold)).coerceIn(0f, 1f) } ?: 1f
        return PowerProgress(endTotal - startTotal, endTotal, stageFor(startTotal), stage, next, progress)
    }

    /** Every time a milestone was reached (repeating types can appear more than once). */
    fun milestoneHits(defs: List<MilestoneDef>, sessions: List<WorkoutSession>, analyses: List<RecapAnalysis>): List<MilestoneHit> {
        val ordered = sessions.sortedBy { it.dateMs }
        val hits = ArrayList<MilestoneHit>()
        defs.forEach { def ->
            when (def.type) {
                "FIRST_ANALYSIS" -> analyses.minOfOrNull { it.createdAtMs }?.let { hits += MilestoneHit(def.id, def.title, it) }
                "LIFT_WEIGHT" -> {
                    val kg = def.kg ?: return@forEach
                    ordered.firstOrNull { s ->
                        s.exerciseLogs.any { log -> liftMatches(def.lift, log.exercise.name) && log.sets.any { it.weightKg >= kg - 1e-9 && it.reps >= 1 } }
                    }?.let { hits += MilestoneHit(def.id, def.title, it.dateMs) }
                }
                "E1RM_HIGH" -> {
                    val best = HashMap<Int, Double>()
                    ordered.forEach { s ->
                        s.exerciseLogs.filter { liftMatches(def.lift, it.exercise.name) }.forEach { log ->
                            val top = log.sets.filter { it.setType != SetType.WARMUP }.maxOfOrNull { epley(it.weightKg, it.reps) } ?: return@forEach
                            val prev = best[log.exercise.id]
                            if (prev != null && top > prev + 1e-9) {
                                hits += MilestoneHit(def.id, "${def.title}: ${log.exercise.name} %.0f kg".format(top), s.dateMs)
                            }
                            if (prev == null || top > prev) best[log.exercise.id] = top
                        }
                    }
                }
                "SESSIONS_IN_MONTH" -> {
                    val count = def.count ?: return@forEach
                    ordered.groupBy { Instant.ofEpochMilli(it.dateMs).atZone(ZoneId.systemDefault()).toLocalDate().withDayOfMonth(1) }
                        .forEach { (_, list) -> if (list.size >= count) hits += MilestoneHit(def.id, def.title, list[count - 1].dateMs) }
                }
                "POWER_STAGE" -> {
                    val stage = ZudonStage.entries.firstOrNull { it.name == def.stage } ?: return@forEach
                    var total = 0
                    ordered.firstOrNull { total += it.powerEarned; total >= stage.threshold && stage.threshold > 0 }
                        ?.let { hits += MilestoneHit(def.id, def.title, it.dateMs) }
                }
                "TOTAL_SESSIONS" -> {
                    val count = def.count ?: return@forEach
                    ordered.getOrNull(count - 1)?.let { hits += MilestoneHit(def.id, def.title, it.dateMs) }
                }
            }
        }
        return hits.sortedBy { it.atMs }
    }

    /** Each milestone with the first time it was reached. */
    fun milestoneStatuses(defs: List<MilestoneDef>, sessions: List<WorkoutSession>, analyses: List<RecapAnalysis>): List<MilestoneStatus> {
        val first = milestoneHits(defs, sessions, analyses).groupBy { it.id }.mapValues { (_, l) -> l.minOf { it.atMs } }
        return defs.map { MilestoneStatus(it, first[it.id]) }
    }

    private fun liftMatches(lift: String?, exerciseName: String): Boolean =
        lift == null || lift == "ANY" || MvtLift.of(exerciseName)?.name == lift
}
