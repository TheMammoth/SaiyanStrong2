package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A set whose video isn't analysed yet. */
class WorkoutChangesTest {

    private val lift = Exercise(1, "Deadlift", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "")
    private val clip = FilmedClip("a.mp4", filmedMs = 1)
    private val open = ActiveWorkoutUiState().withAdded(lift, emptyList(), null, null, emptyList()).withRows(1) { List(2) { OpenRow(rowKey(it)) } }

    private fun ActiveWorkoutUiState.tick(atMs: Long): ActiveWorkoutUiState {
        val row = rowsOf(1).first()
        return withTicked(1, row, SetLog(setNumber = 1, weightKg = 200.0, reps = 5, timestampMs = atMs, clip = row.clip))
    }

    private val filmed = open.tick(atMs = 1).withSet(1, 0) { it.copy(clip = clip) }

    @Test
    fun `a ticked set has the video, the row it came from doesn't`() {
        assertEquals(clip, filmed.logOf(1)!!.sets.single().clip)
        assertNull(filmed.logOf(1)!!.sets.single().row?.clip)
        assertEquals(listOf("a.mp4"), filmed.clipsOf(1))
        assertEquals(emptyList<String>(), filmed.openClips())
    }

    @Test
    fun `untick keeps the video with the row, and ticking gives it back`() {
        val unticked = filmed.withUnticked(1, setMs = 1, rowKey = "row 0", style = null)
        assertEquals(listOf("a.mp4"), unticked.openClips())
        val again = unticked.tick(atMs = 2)
        assertEquals(clip, again.logOf(1)!!.sets.single().clip)
        assertEquals(emptyList<String>(), again.openClips())
    }

    @Test
    fun `delete hands the video to Undo, and Undo brings it back`() {
        val deleted = filmed.withDeletedSet(1, 0)
        assertEquals(emptyList<String>(), deleted.clipsOf(1))
        assertEquals("a.mp4", deleted.undo?.clip)
        assertEquals(clip, deleted.withUndone().logOf(1)!!.sets.single().clip)
    }

    @Test
    fun `the same for an unticked row`() {
        val removed = filmed.withUnticked(1, 1, "row 0", null).withoutRow(1, "row 0", null)
        assertEquals("a.mp4", removed.undo?.clip)
        assertEquals(listOf("a.mp4"), removed.withUndone().openClips())
    }

    @Test
    fun `other kg and reps keep the video`() =
        assertEquals(clip, filmed.withSet(1, 0) { it.copy(weightKg = 210.0, reps = 3) }.logOf(1)!!.sets.single().clip)

    @Test
    fun `filming again puts the new video in the place of the old one`() {
        val again = filmed.withSet(1, 0) { it.copy(clip = FilmedClip("b.mp4", 2)) }
        assertEquals(listOf("b.mp4"), again.clipsOf(1))
    }

    @Test
    fun `an exercise with a video can't be replaced`() {
        val unticked = filmed.withUnticked(1, 1, "row 0", null)
        assertEquals(unticked, unticked.withReplaced(1, lift.copy(id = 2), null, emptyList()))
    }
}
