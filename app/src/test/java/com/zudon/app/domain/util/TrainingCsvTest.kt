package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.Program
import com.zudon.app.domain.model.ProgramDay
import com.zudon.app.domain.model.ProgramPosition
import com.zudon.app.domain.model.SavedVideoRep
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.model.WorkoutTemplate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.ZoneOffset
import java.util.Locale

class TrainingCsvTest {

    private val csv = TrainingCsv(ZoneOffset.UTC)
    private val noWork = WorkContext(emptyMap(), emptyMap(), emptyList())
    private val defaultLocale = Locale.getDefault()

    /** A locale with a decimal comma. */
    @Before
    fun setLocale() = Locale.setDefault(Locale.GERMANY)

    @After
    fun resetLocale() = Locale.setDefault(defaultLocale)

    private fun session(title: String, programDayId: Long? = null, dateMs: Long = 0) = WorkoutSession(
        dateMs = dateMs, durationMs = 0, totalVolumeKg = 0.0, powerEarned = 0, title = title, programDayId = programDayId,
        exerciseLogs = listOf(
            ExerciseLog(
                exercise = Exercise(1, "Squat (Barbell)", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", ""),
                sets = listOf(SetLog(id = 7, setNumber = 2, weightKg = 101.25, reps = 5, rpe = 8.5f)), orderIndex = 0
            )
        )
    )

    private fun rows(text: String) = text.trimEnd().split("\r\n").drop(1)

    @Test
    fun `a set has decimal dots and empty cells for what isn't known`() = assertEquals(
        listOf("1970-01-01 00:00,Legs,Squat (Barbell),1,Work,,101.25,5,8.5,no,,"),
        rows(csv.sets(listOf(session("Legs")), emptyMap(), noWork))
    )

    @Test
    fun `warm-ups have their own numbers, also when the sets come in another order`() {
        val types = listOf(SetType.WARMUP, SetType.WARMUP, SetType.TOP_SET, SetType.WARMUP, SetType.BACKOFF)
        val sets = types.mapIndexed { i, type -> SetLog(id = i + 1L, setNumber = i + 1, weightKg = 100.0, reps = 5, setType = type) }
        val workout = session("Legs").let { it.copy(exerciseLogs = listOf(it.exerciseLogs.single().copy(sets = sets.reversed()))) }
        assertEquals(
            listOf("1,Warm-up", "2,Warm-up", "1,Top set", "3,Warm-up", "2,Back-off"),
            rows(csv.sets(listOf(workout), emptyMap(), noWork)).map { row -> row.split(",").let { "${it[3]},${it[4]}" } }
        )
        val videos = listOf(3L, 4L, 5L).map { SavedVideoRep(it, 1, it, "Squat", 0.27, 0.39, 58.0, "GREEN") }
        assertEquals(listOf("1", "3", "2"), rows(csv.videoReps(videos, listOf(workout))).map { it.split(",")[2] })
    }

    @Test
    fun `commas and quotes are quoted, formulas are not run`() {
        fun title(text: String) = rows(csv.sets(listOf(session(text)), emptyMap(), noWork)).single().removePrefix("1970-01-01 00:00,")
        assertEquals("\"Legs, \"\"heavy\"\"\",Squat", title("Legs, \"heavy\"").substringBefore(" (Barbell)"))
        assertEquals("'=1+1,Squat", title("=1+1").substringBefore(" (Barbell)"))
    }

    @Test
    fun `whole numbers have no decimals`() =
        assertEquals(listOf("1970-01-01 00:00,100"), rows(csv.bodyweight(listOf(BodyWeightLog(dateMs = 0, weightKg = 100.0)))))

    @Test
    fun `a red video has no speed, a gallery video has no set`() {
        val rep = SavedVideoRep(0, 1, 7, "Squat", 0.2712, 0.39, 58.04, "GREEN")
        assertEquals(
            listOf(
                "1970-01-01 00:00,Squat,1,fastest,0.271,0.39,58,green",
                "1970-01-01 00:00,Squat,,fastest,,,,red"
            ),
            rows(csv.videoReps(listOf(rep, rep.copy(setLogId = null, confidence = "RED")), listOf(session(""))))
        )
    }

    @Test
    fun `a program day shows the last time it was done`() {
        val days = (1..2).map { ProgramDay(it.toLong(), ProgramPosition(1, it), WorkoutTemplate(name = "Day $it", createdMs = 0, exercises = emptyList())) }
        val program = Program(1, "Block", weeks = 1, daysPerWeek = 2, days = days)
        assertEquals(
            listOf("Block,1,1,Day 1,1970-01-02 00:00", "Block,1,2,Day 2,"),
            rows(csv.programs(listOf(program), listOf(session("", 1), session("", 1, dateMs = 86_400_000))))
        )
    }
}
