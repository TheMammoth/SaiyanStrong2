package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.WorkoutTemplate
import kotlinx.coroutines.flow.Flow

interface TemplateRepository {
    fun getAllTemplates(): Flow<List<WorkoutTemplate>>
    suspend fun saveTemplate(name: String, exercises: List<TemplateExercise>, isFromCoach: Boolean = false): Long
    /** Replaces the name and all exercises. */
    suspend fun updateTemplate(templateId: Long, name: String, exercises: List<TemplateExercise>)
    suspend fun deleteTemplate(templateId: Long)
}
