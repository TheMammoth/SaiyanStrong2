package com.saiyanstrong.domain.util

import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutTimesTest {

    private val zone = ZoneId.of("Europe/Rome")

    /** A moment in December 2026. */
    private fun at(day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, hour, minute, second).atZone(zone).toInstant().toEpochMilli()

    private fun startAt(hour: Int, minute: Int, oldMs: Long, latestMs: Long) = WorkoutTimes.startAt(hour, minute, oldMs, latestMs, zone)
    private fun endAt(hour: Int, minute: Int, oldMs: Long, startMs: Long, nowMs: Long) = WorkoutTimes.endAt(hour, minute, oldMs, startMs, nowMs, zone)

    @Test
    fun `a start on the same day keeps its seconds, and the old time gives the old start`() {
        val old = at(18, 18, 32, 41)
        assertEquals(at(18, 18, 12, 41), startAt(18, 12, old, latestMs = at(18, 18, 45)))
        assertEquals(old, startAt(18, 32, old, latestMs = at(18, 18, 45)))
    }

    @Test
    fun `just after midnight a late start is yesterday's`() =
        assertEquals(at(17, 23, 50), startAt(23, 50, oldMs = at(18, 0, 10), latestMs = at(18, 0, 20)))

    @Test
    fun `the seconds never make the start too late in the minute of the first set`() =
        assertEquals(at(18, 18, 45, 10), startAt(18, 45, oldMs = at(18, 18, 32, 50), latestMs = at(18, 18, 45, 10)))

    @Test
    fun `a start after the first set or in the future`() {
        val firstSet = at(18, 18, 45)
        val now = at(18, 19, 0)
        assertEquals(TimeProblem.START_AFTER_FIRST_SET, WorkoutTimes.startProblem(startAt(18, 50, at(18, 18, 32), firstSet), firstSet, null, now))
        assertEquals(TimeProblem.START_IN_FUTURE, WorkoutTimes.startProblem(startAt(19, 5, at(18, 18, 32), now), null, null, now))
        assertNull(WorkoutTimes.startProblem(firstSet, firstSet, null, now))
    }

    @Test
    fun `a start more than 12 hours too early`() {
        val firstSet = at(18, 18, 45)
        val early = startAt(6, 0, at(18, 18, 32), firstSet)
        assertEquals(at(18, 6, 0), early)
        assertEquals(TimeProblem.START_TOO_EARLY, WorkoutTimes.startProblem(early, firstSet, null, at(18, 19, 0)))
        assertNull(WorkoutTimes.startProblem(at(18, 7, 0), firstSet, null, at(18, 19, 0)))
    }

    @Test
    fun `an end after midnight is the next day's`() {
        val end = endAt(0, 30, oldMs = at(19, 0, 10), startMs = at(18, 23, 0), nowMs = at(19, 9, 0))
        assertEquals(at(19, 0, 30), end)
        assertNull(WorkoutTimes.endProblem(end, at(18, 23, 0), at(19, 9, 0)))
    }

    @Test
    fun `a workout that was finished the next morning gets its real end`() =
        assertEquals(at(18, 19, 30), endAt(19, 30, oldMs = at(19, 8, 30), startMs = at(18, 18, 0), nowMs = at(19, 8, 40)))

    @Test
    fun `an end before the start, in the future, or too late`() {
        val start = at(18, 18, 12)
        fun problem(hour: Int, minute: Int, nowMs: Long) = WorkoutTimes.endProblem(endAt(hour, minute, at(18, 19, 17), start, nowMs), start, nowMs)
        assertEquals(TimeProblem.END_BEFORE_START, problem(18, 0, at(18, 20, 0)))
        assertEquals(TimeProblem.END_IN_FUTURE, problem(20, 30, at(18, 20, 0)))
        assertEquals(TimeProblem.TOO_LONG, problem(7, 0, at(20, 12, 0)))
        assertNull(problem(19, 30, at(18, 20, 0)))
    }

    @Test
    fun `the start of a finished workout stays before its end and within 12 hours`() {
        val end = at(18, 19, 0)
        assertEquals(TimeProblem.END_BEFORE_START, WorkoutTimes.startProblem(at(18, 19, 5), null, end, at(18, 22, 0)))
        assertEquals(TimeProblem.TOO_LONG, WorkoutTimes.startProblem(at(18, 6, 0), null, end, at(18, 22, 0)))
        assertNull(WorkoutTimes.startProblem(at(18, 18, 0), at(18, 18, 10), end, at(18, 22, 0)))
    }

    @Test
    fun `a taken time moves on to the next free millisecond`() = runBlocking {
        val taken = setOf(1_000L, 1_001L)
        assertEquals(1_002L, freeTime(1_000) { it in taken })
        assertEquals(999L, freeTime(999) { it in taken })
    }

    @Test
    fun `the automatic name follows the start`() {
        assertEquals("Night workout", automaticName(at(18, 4, 59), zone))
        assertEquals("Morning workout", automaticName(at(18, 5, 0), zone))
        assertEquals("Afternoon workout", automaticName(at(18, 16, 59), zone))
        assertEquals("Evening workout", automaticName(at(18, 17, 0), zone))
    }
}
