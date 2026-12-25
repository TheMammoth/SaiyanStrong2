package com.saiyanstrong.presentation.screens.template

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorDraftTest {

    private val squat = Exercise(1, "Squat", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
    private val row = EditorExercise(
        squat, "Belt on", listOf(EditorSet(4, TemplateSet(SetType.TOP_SET, 3, loadMode = TargetLoad.RPE, targetRpe = 8f, restSec = 180))),
        supersetGroup = 1, progressionText = "2,5"
    )
    private val state = TemplateEditorUiState(name = "Heavy", exercises = listOf(row), openIds = setOf(1), hasChanges = true)

    @Test
    fun `everything typed comes back`() {
        val draft = EditorDraft.fromJson(EditorDraft.of(state).toJson())!!
        assertEquals(EditorDraft.of(state), draft)
        assertEquals(listOf(row), draft.exercises(mapOf(1 to squat)))
    }

    @Test
    fun `an unknown exercise is left out`() = assertEquals(emptyList<EditorExercise>(), EditorDraft.of(state).exercises(emptyMap()))

    @Test
    fun `something broken is nothing`() {
        assertNull(EditorDraft.fromJson(null))
        assertNull(EditorDraft.fromJson("{"))
    }

    @Test
    fun `kg to add is off when it isn't a number in the range`() {
        assertEquals(2.5, row.progressionKg!!, 1e-9)
        listOf("", "abc", "0", "51").forEach { assertNull(row.copy(progressionText = it).progressionKg) }
    }
}
