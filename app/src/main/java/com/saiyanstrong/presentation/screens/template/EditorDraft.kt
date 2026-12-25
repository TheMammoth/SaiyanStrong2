package com.saiyanstrong.presentation.screens.template

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.TemplateSet
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The editor as it is now, for when Android closes the app in the background. Never written to the database. */
@Serializable
internal data class EditorDraft(
    /** false = only [openIds] matters, the rest is still as it was saved. */
    val hasChanges: Boolean,
    val openIds: Set<Int>,
    val name: String,
    val rows: List<Row>
) {
    @Serializable
    data class Row(
        val exerciseId: Int, val note: String, val sets: List<PlannedSet>, val supersetGroup: Int? = null, val progressionText: String = ""
    )

    @Serializable
    data class PlannedSet(val key: Int, val target: TemplateSet)

    /** Without the max, which is read again. */
    fun exercises(exercisesById: Map<Int, Exercise>): List<EditorExercise> = rows.mapNotNull { row ->
        exercisesById[row.exerciseId]?.let { exercise ->
            EditorExercise(
                exercise, row.note, row.sets.map { EditorSet(it.key, it.target) }, supersetGroup = row.supersetGroup, progressionText = row.progressionText
            )
        }
    }

    fun toJson(): String = Json.encodeToString(this)

    companion object {
        fun of(state: TemplateEditorUiState) = EditorDraft(
            state.hasChanges, state.openIds, state.name,
            state.exercises.map { row ->
                Row(row.exercise.id, row.note, row.sets.map { PlannedSet(it.key, it.target) }, row.supersetGroup, row.progressionText)
            }
        )

        /** null = nothing kept, or it can't be read. */
        fun fromJson(json: String?): EditorDraft? = json?.let { runCatching { Json.decodeFromString<EditorDraft>(it) }.getOrNull() }
    }
}
