package com.zudon.app.domain.util

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.MilestoneDef
import com.zudon.app.domain.model.RecapAnalysis
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RecapCalculatorTest {
    private val zone = ZoneId.of("UTC")
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli()
    private val deadlift = Exercise(2, "Deadlift (Barbell)", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "")

    private fun session(dateMs: Long, power: Int, vararg sets: SetLog) = WorkoutSession(
        dateMs = dateMs, durationMs = 0, exerciseLogs = listOf(ExerciseLog(exercise = deadlift, sets = sets.toList(), orderIndex = 0)),
        totalVolumeKg = sets.sumOf { it.volumeKg }, powerEarned = power
    )
    private fun set(kg: Double, reps: Int, type: SetType = SetType.WORK) = SetLog(setNumber = 1, weightKg = kg, reps = reps, setType = type)

    @Test
    fun `finished weeks start on Monday and months on the 1st`() {
        val now = day(2026, 12, 23) // a Wednesday
        val weeks = RecapCalculator.finishedPeriods(RecapKind.WEEK, now, zone, count = 2)
        assertEquals(day(2026, 12, 14), weeks[0].startMs)
        assertEquals(day(2026, 12, 21), weeks[0].endMs)
        assertEquals(day(2026, 12, 7), weeks[1].startMs)
        val months = RecapCalculator.finishedPeriods(RecapKind.MONTH, now, zone, count = 1)
        assertEquals(day(2026, 11, 1), months[0].startMs)
        assertEquals(day(2026, 12, 1), months[0].endMs)
    }

    @Test
    fun `totals, PRs, e1RM change and power progress`() {
        val period = RecapPeriod(RecapKind.WEEK, day(2026, 12, 14), day(2026, 12, 21))
        val sessions = listOf(
            session(day(2026, 12, 7), ZudonStage.PEAK_HUMAN.threshold - 5_000, set(180.0, 1)),
            session(day(2026, 12, 15), 10_000, set(100.0, 5, SetType.WARMUP), set(190.0, 1)),
            session(day(2026, 12, 22), 5_000, set(200.0, 1)) // after the period
        )
        val r = RecapCalculator.build(period, sessions, emptyList(), emptyList())
        assertEquals(1, r.sessions)
        assertEquals(2, r.sets)
        assertEquals(1, r.prCount) // 190 beats 180; the warm-up never counts
        assertEquals(190.0, r.liftBests.single().e1rmKg, 1e-9)
        assertEquals(10.0, r.liftBests.single().changeKg!!, 1e-9)
        assertEquals(10_000, r.power.earned)
        assertEquals(ZudonStage.PEAK_HUMAN, r.power.stage)
        assertEquals(ZudonStage.HUMAN, r.power.stageAtStart)
        assertEquals(5_000f / (ZudonStage.ENHANCED_HUMAN.threshold - ZudonStage.PEAK_HUMAN.threshold), r.power.progress, 1e-4f)
    }

    @Test
    fun `speed loss leaves warm-ups out, fastest rep per weight`() {
        val period = RecapPeriod(RecapKind.WEEK, day(2026, 12, 14), day(2026, 12, 21))
        val t = day(2026, 12, 15)
        val analyses = listOf(
            RecapAnalysis(t, 2, "Deadlift (Barbell)", 180.0, 0.40, 0.10, SetType.WORK),
            RecapAnalysis(t, 2, "Deadlift (Barbell)", 180.0, 0.45, 0.30, SetType.WORK),
            RecapAnalysis(t, 2, "Deadlift (Barbell)", 100.0, 0.90, 0.50, SetType.WARMUP),
        )
        val r = RecapCalculator.build(period, emptyList(), analyses, emptyList())
        assertEquals(0.20, r.avgSpeedLoss!!, 1e-9)
        assertEquals(2, r.speedLossSets)
        assertEquals(listOf(100.0 to 0.90, 180.0 to 0.45), r.fastestReps.single().byWeight)
        assertNull(RecapCalculator.build(period, emptyList(), emptyList(), emptyList()).avgSpeedLoss)
    }

    @Test
    fun `milestones from JSON definitions`() {
        val defs = listOf(
            MilestoneDef("dl200", "First 200 kg deadlift", "LIFT_WEIGHT", lift = "DEADLIFT", kg = 200.0),
            MilestoneDef("peak", "Reached Peak human", "POWER_STAGE", stage = "PEAK_HUMAN"),
            MilestoneDef("first", "First analysed set", "FIRST_ANALYSIS"),
            MilestoneDef("total2", "2 sessions", "TOTAL_SESSIONS", count = 2),
        )
        val sessions = listOf(
            session(day(2026, 12, 7), ZudonStage.PEAK_HUMAN.threshold - 5_000, set(180.0, 1)),
            session(day(2026, 12, 15), 10_000, set(200.0, 1)),
        )
        val analyses = listOf(RecapAnalysis(day(2026, 12, 10), 2, "Deadlift (Barbell)", 180.0, 0.3, null, null))
        val hits = RecapCalculator.milestoneHits(defs, sessions, analyses).associate { it.id to it.atMs }
        assertEquals(day(2026, 12, 15), hits["dl200"])
        assertEquals(day(2026, 12, 15), hits["peak"])
        assertEquals(day(2026, 12, 10), hits["first"])
        assertEquals(day(2026, 12, 15), hits["total2"])
        val statuses = RecapCalculator.milestoneStatuses(defs + MilestoneDef("x", "Locked", "TOTAL_SESSIONS", count = 99), sessions, analyses)
        assertTrue(statuses.last().firstReachedMs == null)
    }

    @Test
    fun `the work of a period is that of its own workouts`() {
        val period = RecapPeriod(RecapKind.WEEK, day(2026, 12, 14), day(2026, 12, 21))
        val inside = session(day(2026, 12, 15), 0, set(190.0, 3))
        val sessions = listOf(session(day(2026, 12, 7), 0, set(180.0, 1)), inside)
        val context = WorkContext(
            mapOf(2 to ExerciseMechanics(2, "Deadlift (Barbell)")), mapOf(2 to RomResult(50.0, RomSource.TAPE, false)), emptyList()
        )
        val recap = RecapCalculator.build(period, sessions, emptyList(), emptyList(), context)
        assertEquals(WorkSummary.of(inside.exerciseLogs, context), recap.work)
        assertNull(RecapCalculator.build(period, sessions, emptyList(), emptyList()).work)
    }
}
