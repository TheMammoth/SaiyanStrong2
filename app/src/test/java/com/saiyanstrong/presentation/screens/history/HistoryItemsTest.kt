package com.saiyanstrong.presentation.screens.history

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.artFor
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryItemsTest {
    private val squat = Exercise(1, "Squat", ExerciseCategory.SQUAT, listOf(MuscleGroup.QUADRICEPS), emptyList(), "", "")
    private val deadlift = Exercise(2, "Deadlift", ExerciseCategory.HINGE, listOf(MuscleGroup.GLUTEUS_MAXIMUS), emptyList(), "", "")

    private fun session(id: Long, date: String, vararg lifts: Pair<Exercise, SetLog>) = WorkoutSession(
        id, dateMs = LocalDate.parse(date).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), durationMs = 0,
        totalVolumeKg = 100.0, powerEarned = 0,
        exerciseLogs = lifts.mapIndexed { i, (exercise, set) -> ExerciseLog(exercise = exercise, sets = listOf(set), orderIndex = i) }
    )

    private fun set(weightKg: Double, reps: Int) = SetLog(setNumber = 1, weightKg = weightKg, reps = reps)

    private fun items(vararg sessions: WorkoutSession) = buildHistoryItems(sessions.toList(), withVideo = setOf(2L), programDays = emptyMap(), zone = ZoneOffset.UTC)

    @Test
    fun `newest first, chapters and volumes count from the oldest, a month without workouts is no volume`() {
        val items = items(session(1, "2025-10-03"), session(3, "2025-12-20"), session(2, "2025-12-01"))
        assertEquals(
            listOf("2025-12 volume 2, 2 workouts", "3: chapter 3", "2: chapter 2", "2025-10 volume 1, 1 workouts", "1: chapter 1"),
            items.map {
                when (it) {
                    is HistoryItem.MonthHeader -> "${it.month} volume ${it.volume}, ${it.count} workouts"
                    is HistoryItem.SessionCard -> "${it.session.id}: chapter ${it.chapter}"
                }
            }
        )
        assertEquals(200.0, (items.first() as HistoryItem.MonthHeader).volumeKg, 0.0)
        assertEquals(YearMonth.of(2025, 10), (items[3] as HistoryItem.MonthHeader).month)
        assertEquals(listOf(false, true, false), items.filterIsInstance<HistoryItem.SessionCard>().map { it.hasVideo })
    }

    @Test
    fun `the picture is the lift with a PR, else the first exercise, else the plate`() {
        val cards = items(
            session(1, "2025-12-01", squat to set(100.0, 5), deadlift to set(200.0, 5)),
            session(2, "2025-12-02", squat to set(100.0, 5), deadlift to set(210.0, 5)),
            session(3, "2025-12-03"),
        ).filterIsInstance<HistoryItem.SessionCard>().associateBy { it.session.id }
        assertEquals(artFor(squat), cards.getValue(1).art)
        assertEquals(0, cards.getValue(1).prCount)
        assertEquals(artFor(deadlift), cards.getValue(2).art)
        assertEquals(1, cards.getValue(2).prCount)
        assertEquals(LiftArt(null, HeroPose.PLATE), cards.getValue(3).art)
    }
}
