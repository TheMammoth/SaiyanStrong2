package com.saiyanstrong.data.draft

import com.saiyanstrong.domain.model.DraftExercise
import com.saiyanstrong.domain.model.DraftPlannedRow
import com.saiyanstrong.domain.model.DraftRest
import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.PickedStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.WorkoutDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class WorkoutDraftFileTest {

    @get:Rule
    val temporary = TemporaryFolder()
    private val folder: File get() = temporary.root
    private val saved: File get() = File(folder, WorkoutDraftFile.FILE_NAME)

    private val target = TemplateSet(repsMin = 5, loadMode = TargetLoad.RPE, targetRpe = 8f, restSec = 180)
    private val draft = WorkoutDraft(
        startedMs = 1_000, pausedMs = 20, savedMs = 3_000, templateId = 7, programDayId = 9,
        exercises = listOf(
            DraftExercise(
                exerciseId = 3,
                sets = listOf(
                    SetLog(setNumber = 1, weightKg = 202.5, reps = 5, rpe = 7.5f, isFailure = true, timestampMs = 2_000,
                        setType = SetType.TOP_SET, analysisId = 44, styleId = 2)
                ),
                supersetGroup = 1, openRows = 2, targets = listOf(target, target), plannedRows = listOf(DraftPlannedRow(1, target, 195.0, 240.0)),
                templateNote = "Belt", typed = mapOf("plan 1" to RowInput(kg = "197,5", rpe = 8f), "row 0" to RowInput(setType = SetType.WARMUP))
            ),
            DraftExercise(
                exerciseId = 4,
                sets = listOf(SetLog(setNumber = 1, weightKg = 80.0, reps = 5, timestampMs = 2_500, row = OpenRow("row 0", target = target, weightKg = 80.0))),
                rows = listOf(
                    OpenRow("row 1", SetType.BACKOFF, target, 70.0, maxKg = 100.0, restSec = 300, style = PickedStyle(null), analysisId = 45),
                    OpenRow("row 2", weightKg = 80.0, reps = 5)
                )
            )
        ),
        pickedStyles = mapOf(3 to null, 4 to 5L), rest = DraftRest(3, 5_000, setMs = 2_000),
        title = "Heavy day", note = "Slept badly", planName = "Day 1", pickedStartMs = 900, lastBreakMs = 950, finishDateMs = 901
    )

    @Test
    fun `everything comes back`() {
        WorkoutDraftFile(folder).write(draft)
        assertEquals(draft, WorkoutDraftFile(folder).read())
    }

    @Test
    fun `no file means no workout`() = assertNull(WorkoutDraftFile(folder).read())

    @Test
    fun `a new version takes the place of the old one`() {
        val file = WorkoutDraftFile(folder)
        file.write(draft)
        file.write(draft.copy(pausedMs = 99))
        assertEquals(99L, file.read()?.pausedMs)
        assertEquals(listOf(WorkoutDraftFile.FILE_NAME), folder.list()?.toList())
    }

    @Test
    fun `a crash before the swap leaves the old version`() {
        WorkoutDraftFile(folder).write(draft)
        val crashing = WorkoutDraftFile(folder, replace = { _, _ -> throw IOException("no power") })
        try {
            crashing.write(draft.copy(pausedMs = 99))
            fail("the crash was swallowed")
        } catch (expected: IOException) {
        }
        assertEquals(draft, WorkoutDraftFile(folder).read())
    }

    @Test
    fun `a half-written new version is never read and does not stop the next save`() {
        WorkoutDraftFile(folder).write(draft)
        File(folder, "${WorkoutDraftFile.FILE_NAME}.new").writeText("{\"startedMs\":10")
        assertEquals(draft, WorkoutDraftFile(folder).read())
        WorkoutDraftFile(folder).write(draft.copy(pausedMs = 99))
        assertEquals(99L, WorkoutDraftFile(folder).read()?.pausedMs)
    }

    @Test
    fun `the old version is untouched until the new one is complete`() {
        WorkoutDraftFile(folder).write(draft)
        val before = saved.readText()
        val watching = WorkoutDraftFile(folder, replace = { from, to ->
            assertEquals(before, to.readText())
            assertTrue(from.readText().endsWith("}"))
        })
        watching.write(draft.copy(pausedMs = 99))
    }

    @Test
    fun `a broken file is kept under another name`() {
        saved.writeText("{\"startedMs\": 1000, \"exer")
        assertNull(WorkoutDraftFile(folder).read())
        assertFalse(saved.exists())
        assertEquals("{\"startedMs\": 1000, \"exer", File(folder, "workout_draft_broken_1.json").readText())
    }

    @Test
    fun `a second broken file does not replace the first`() {
        listOf("one", "", "[]").forEach {
            saved.writeText(it)
            assertNull(WorkoutDraftFile(folder).read())
        }
        assertEquals(listOf("one", "", "[]"), (1..3).map { File(folder, "workout_draft_broken_$it.json").readText() })
    }

    @Test
    fun `a new workout can be saved after a broken file`() {
        saved.writeText("broken")
        val file = WorkoutDraftFile(folder)
        file.read()
        file.write(draft)
        assertEquals(draft, file.read())
        assertTrue(File(folder, "workout_draft_broken_1.json").exists())
    }

    @Test
    fun `files of other app versions can be read`() {
        saved.writeText("""{"startedMs":5,"fromTheFuture":{"a":1},"exercises":[{"exerciseId":3,"sets":[{"setNumber":1,"weightKg":100.0,"reps":5}]}]}""")
        val read = WorkoutDraftFile(folder).read()
        assertEquals(5L, read?.startedMs)
        assertEquals(100.0, read?.exercises?.single()?.sets?.single()?.weightKg)
    }

    @Test
    fun `a file of v0-132-0 has no name, note or picked start`() {
        saved.writeText("""{"startedMs":5,"pausedMs":2,"savedMs":9,"templateId":7,"exercises":[],"rest":null}""")
        assertEquals(WorkoutDraft(startedMs = 5, pausedMs = 2, savedMs = 9, templateId = 7), WorkoutDraftFile(folder).read())
        assertEquals(5L, WorkoutDraftFile(folder).read()?.startMs)
    }

    @Test
    fun `a file of v0-146-1 has no videos to analyse`() {
        saved.writeText(
            """{"startedMs":5,"exercises":[{"exerciseId":3,"sets":[{"setNumber":1,"weightKg":100.0,"reps":5,"timestampMs":9,"analysisId":44}],""" +
                """"rows":[{"key":"row 1","analysisId":45}]}],"title":"Heavy day"}"""
        )
        val read = WorkoutDraftFile(folder).read()!!
        assertEquals(emptyList<FilmedClip>(), read.clips)
        assertEquals(listOf(44L, 45L), read.analysisIds)
        assertEquals("Heavy day", read.title)
    }

    @Test
    fun `a video to analyse comes back with its set and with its row`() {
        val ofSet = FilmedClip("a.mp4", filmedMs = 2_000, trimStartMs = 1_500, trimEndMs = 9_000)
        val ofRow = FilmedClip("b.mp4", filmedMs = 3_000)
        val withClips = WorkoutDraft(
            startedMs = 1_000,
            exercises = listOf(DraftExercise(3, sets = listOf(SetLog(setNumber = 1, weightKg = 100.0, reps = 5, clip = ofSet)), rows = listOf(OpenRow("row 1", clip = ofRow))))
        )
        WorkoutDraftFile(folder).write(withClips)
        val read = WorkoutDraftFile(folder).read()!!
        assertEquals(withClips, read)
        assertEquals(listOf(ofSet, ofRow), read.clips)
        assertEquals(listOf(ofRow), read.withoutLostClips { it == "b.mp4" }.clips)
        assertEquals(1, read.withoutLostClips { false }.setCount)
    }

    @Test
    fun `delete removes only the workout`() {
        val file = WorkoutDraftFile(folder)
        saved.writeText("broken")
        file.read()
        file.write(draft)
        file.delete()
        assertNull(file.read())
        assertEquals(listOf("workout_draft_broken_1.json"), folder.list()?.toList())
    }
}
