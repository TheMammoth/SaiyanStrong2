package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.SavedVideoRep
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.model.WorkoutTemplate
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
        listOf("1970-01-01 00:00,Legs,Squat (Barbell),2,Work,,101.25,5,8.5,no,,"),
        rows(csv.sets(listOf(session("Legs")), emptyMap(), noWork))
    )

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
                "1970-01-01 00:00,Squat,2,fastest,0.271,0.39,58,green",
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
