package com.zudon.app.domain.util

import com.zudon.app.domain.model.MilestoneDef
import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.WorkoutPower
import com.zudon.app.domain.model.ZudonStage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

class LevelHistoryTest {
    private val zone = ZoneId.of("UTC")
    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth).atStartOfDay(zone).toInstant().toEpochMilli()
    /** A Wednesday: the finished weeks start on 23 and 30 November, 7 and 14 December. */
    private val now = day(12, 23)

    private val peak = ZudonStage.PEAK_HUMAN.threshold
    private val enhanced = ZudonStage.ENHANCED_HUMAN.threshold

    @Test
    fun `a level is reached with the workout that comes to its limit`() {
        val first = WorkoutPower(day(9, 1), peak - 1)
        val second = WorkoutPower(day(9, 5), 1)
        val third = WorkoutPower(day(9, 9), enhanced - peak + 10)
        val reached = LevelHistory.reachedMs(listOf(third, first, second)) // the order in the list doesn't matter
        val expected = ZudonStage.HUMAN.ranks.associateWith { first.dateMs } + (ZudonStage.PEAK_HUMAN.ranks.first() to second.dateMs) +
            ZudonStage.PEAK_HUMAN.ranks.drop(1).associateWith { third.dateMs } + (ZudonStage.ENHANCED_HUMAN.ranks.first() to third.dateMs)
        assertEquals(expected, reached)
    }

    @Test
    fun `without a deleted workout the level comes later or not at all`() {
        val deleted = WorkoutPower(day(9, 1), peak)
        val others = listOf(WorkoutPower(day(9, 5), peak / 2), WorkoutPower(day(9, 9), peak / 2))
        assertEquals(day(9, 1), LevelHistory.reachedMs(others + deleted)[ZudonStage.PEAK_HUMAN.ranks.first()])
        assertEquals(day(9, 9), LevelHistory.reachedMs(others)[ZudonStage.PEAK_HUMAN.ranks.first()])
        assertNull(LevelHistory.reachedMs(others.take(1))[ZudonStage.PEAK_HUMAN.ranks.first()])
        assertEquals(emptyMap<Rank, Long>(), LevelHistory.reachedMs(emptyList()))
    }

    @Test
    fun `several levels with one workout have the same day`() {
        val reached = LevelHistory.reachedMs(listOf(WorkoutPower(day(9, 1), enhanced)))
        assertEquals(setOf(day(9, 1)), reached.values.toSet())
        assertEquals(7, reached.size) // three of Human, three of Peak human, Enhanced human I
    }

    @Test
    fun `every rank has the day of its own workout`() {
        val (one, two, three) = ZudonStage.HUMAN.ranks
        val workouts = listOf(
            WorkoutPower(day(9, 1), two.threshold - 1), WorkoutPower(day(9, 2), 1), WorkoutPower(day(9, 3), three.threshold - two.threshold)
        )
        assertEquals(mapOf(one to day(9, 1), two to day(9, 2), three to day(9, 3)), LevelHistory.reachedMs(workouts))
    }

    @Test
    fun `pace needs workouts in two of the last four finished weeks`() {
        val weeks = listOf(day(11, 24), day(12, 1), day(12, 8), day(12, 15)).map { WorkoutPower(it, 10_000) }
        fun pace(workouts: List<WorkoutPower>) = LevelHistory.powerPerWeek(workouts, now, zone)
        assertNull(pace(emptyList()))
        assertNull(pace(weeks.take(1)))
        assertNull(pace(listOf(weeks[0], weeks[0].copy(dateMs = day(11, 26))))) // twice in the same week
        assertEquals(5_000.0, pace(weeks.take(2))!!, 1e-9) // empty weeks count as 0
        assertEquals(10_000.0, pace(weeks)!!, 1e-9)
        // This week and the time before those four don't count.
        assertEquals(10_000.0, pace(weeks + WorkoutPower(day(12, 22), 99_000) + WorkoutPower(day(11, 22), 99_000))!!, 1e-9)
    }

    @Test
    fun `time left in words`() {
        assertNull(LevelHistory.timeLeft(1_000, null))
        assertNull(LevelHistory.timeLeft(1_000, 0.0))
        assertEquals("less than a week at your pace", LevelHistory.timeLeft(999, 1_000.0))
        assertEquals("about 1 week at your pace", LevelHistory.timeLeft(1_000, 1_000.0))
        assertEquals("about 10 weeks at your pace", LevelHistory.timeLeft(238_000, 24_000.0))
        assertEquals("about 104 weeks at your pace", LevelHistory.timeLeft(104_000, 1_000.0))
        assertNull(LevelHistory.timeLeft(104_001, 1_000.0))
    }

    @Test
    fun `every level but the first has its milestone in the real file`() {
        val milestones = Json { ignoreUnknownKeys = true }
            .decodeFromString<List<MilestoneDef>>(File("src/main/assets/recaps/milestones.json").readText())
            .filter { it.type == "POWER_STAGE" }
        assertEquals(ZudonStage.entries.drop(1).map { it.name to "Reached ${it.label}" }, milestones.map { it.stage to it.title })
    }
}
