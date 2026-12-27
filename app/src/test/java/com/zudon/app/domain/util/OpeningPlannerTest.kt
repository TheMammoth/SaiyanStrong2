package com.zudon.app.domain.util

import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.PanelContent
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.WorkoutSession
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningPlannerTest {
    private val zone = ZoneId.of("UTC")
    private fun day(month: Int, day: Int) = LocalDate.of(2026, month, day).atStartOfDay(zone).toInstant().toEpochMilli()
    private val week = RecapPeriod(RecapKind.WEEK, day(12, 14), day(12, 21))
    private val month = RecapPeriod(RecapKind.MONTH, day(11, 1), day(12, 1))

    private fun session(dateMs: Long, vararg logs: Pair<Int, List<SetLog>>) = WorkoutSession(
        dateMs = dateMs, durationMs = 0, powerEarned = 0, totalVolumeKg = logs.sumOf { log -> log.second.sumOf { it.volumeKg } },
        exerciseLogs = logs.mapIndexed { index, (id, sets) ->
            ExerciseLog(exercise = Exercise(id, "Lift $id", ExerciseCategory.PULL, emptyList(), emptyList(), "", ""), sets = sets, orderIndex = index)
        }
    )
    private fun sets(count: Int, kg: Double = 100.0, reps: Int = 5, type: SetType = SetType.WORK) = List(count) { SetLog(setNumber = it + 1, weightKg = kg, reps = reps, setType = type) }

    private fun planOf(period: RecapPeriod, vararg sessions: WorkoutSession): OpeningPlan? =
        OpeningInputs.of(period, sessions.toList(), zone)?.let { OpeningPlanner.plan(it, soundWords = true) }

    private fun OpeningPlan.lifts() = pages.mapNotNull { it.content as? PanelContent.Lift }
    private fun OpeningPlan.ids() = (pages + wallOnly).mapNotNull { (it.content as? PanelContent.Lift)?.art?.exerciseId }.toSet()

    @Test
    fun `one exercise with one set fills the whole opening`() {
        val plan = planOf(week, session(day(12, 15), 1 to sets(1)))!!
        assertEquals(plan.times.flips.size + 1, plan.pages.size)
        assertNull(plan.record)
        assertEquals(PanelContent.Words("Tuesday"), plan.pages[3].content)
        assertEquals(PanelContent.BestSet(100.0, 5), plan.pages[7].content)
        // Start and finish follow each other, and it isn't the same picture all the time.
        assertEquals(listOf(DrawingSide.START, DrawingSide.FINISH), plan.lifts().take(2).map { it.side })
        assertTrue(plan.lifts().map { it.crop }.toSet().size > 3)
        assertEquals("Week 51", plan.label)
    }

    @Test
    fun `three exercises come in order, then the one with more sets more often, never twice in a row`() {
        val turns = planOf(week, session(day(12, 14), 1 to sets(8), 2 to sets(2), 3 to sets(2)))!!.lifts().chunked(2).map { it.first().art.exerciseId!! }
        assertEquals(listOf(1, 2, 3), turns.take(3))
        assertTrue(turns.zipWithNext().none { (one, next) -> one == next })
        assertTrue(turns.count { it == 1 } > turns.count { it == 2 })
    }

    @Test
    fun `with 40 exercises the 24 with the most sets are there, and all of them on the wall`() {
        for (period in listOf(week, month)) {
            val logs = Array(40) { index -> (index + 1) to sets(if (index < 10) 1 else 3) }
            val plan = planOf(period, session(period.startMs, *logs))!!
            assertEquals(24, plan.ids().size)
            assertTrue(plan.ids().all { it > 10 })
            for (isWide in listOf(false, true)) {
                val panels = OpeningPlanner.panelsOf(plan)
                val onWall = OpeningPlanner.wallOf(plan, isWide).cells.mapNotNull { (panels[it.panel].content as? PanelContent.Lift)?.art?.exerciseId }
                assertEquals(plan.ids(), onWall.toSet())
            }
        }
    }

    @Test
    fun `the best PR gets the red page, by the rule of the recap`() {
        val sessions = listOf(
            session(day(12, 7), 1 to sets(1, 180.0, 1), 2 to sets(1, 100.0, 1)),
            session(day(12, 15), 1 to sets(1, 250.0, 1, SetType.WARMUP), 2 to sets(1, 105.0, 1), 3 to sets(1, 300.0, 1)),
            session(day(12, 16), 1 to sets(1, 240.0, 1), 2 to sets(1, 110.0, 1))
        )
        val record = planOf(week, *sessions.toTypedArray())!!.record!!.content as PanelContent.Record
        assertEquals(110.0, record.weightKg, 0.0)
        assertEquals(2, RecapCalculator.build(week, sessions, emptyList(), emptyList()).prCount)
        // The first time and a warm-up are none, there and here.
        val first = listOf(session(day(12, 15), 1 to sets(3)))
        assertNull(planOf(week, first.single())!!.record)
        assertEquals(0, RecapCalculator.build(week, first, emptyList(), emptyList()).prCount)
    }

    @Test
    fun `the set of the PR isn't shown a second time`() {
        val plan = planOf(week, session(day(12, 7), 1 to sets(1, 100.0, 5)), session(day(12, 15), 1 to sets(1, 120.0, 5) + sets(1, 90.0, 5)))!!
        assertNotNull(plan.record)
        assertEquals(PanelContent.BestSet(90.0, 5), plan.pages[7].content)
    }

    @Test
    fun `the same period gives the same opening, and one without sets gives none`() {
        val session = session(day(11, 3), 1 to sets(3), 2 to sets(5))
        val plan = planOf(month, session)!!
        assertEquals(plan, planOf(month, session))
        assertEquals(OpeningPlanner.wallOf(plan, false), OpeningPlanner.wallOf(plan, false))
        assertEquals("November", plan.label)
        assertEquals(PanelContent.Words("Week 1"), plan.pages[3].content)
        assertNull(planOf(week, session))
        assertNull(planOf(week, session(day(12, 15), 1 to emptyList())))
    }

    @Test
    fun `sound words follow the switch`() {
        val input = OpeningExample.of(RecapKind.MONTH)
        assertEquals(2, OpeningPlanner.plan(input, soundWords = true).pages.count { it.content is PanelContent.SoundWord })
        assertEquals(0, OpeningPlanner.plan(input, soundWords = false).pages.count { it.content is PanelContent.SoundWord })
    }

    @Test
    fun `without a PR everything from the wall on comes earlier`() {
        for (kind in RecapKind.entries) {
            val full = OpeningTiming.of(kind, hasRecord = true)
            val short = OpeningTiming.of(kind, hasRecord = false)
            assertNull(short.record)
            assertEquals(full.record!!, short.wall, 0f)
            assertEquals(full.flips, short.flips)
            assertEquals(full.hit - full.wall, short.hit - short.wall, 0.001f)
            assertEquals(full.end - full.hit, short.end - short.hit, 0.001f)
        }
        assertEquals(9.124f, OpeningTiming.of(RecapKind.WEEK, true).end, 0f)
        assertEquals(13.928f, OpeningTiming.of(RecapKind.MONTH, true).end, 0f)
    }

    /** The first numbers of `rnd(3)` in preview.html. */
    @Test
    fun `the numbers are those of the preview`() {
        val random = SeededRandom(3)
        PREVIEW_NUMBERS.forEach { assertEquals(it, random.next(), 0.000001f) }
    }

    private companion object {
        val PREVIEW_NUMBERS = listOf(0.7202268f, 0.0386622f, 0.4561922f, 0.0749280f)
    }
}
