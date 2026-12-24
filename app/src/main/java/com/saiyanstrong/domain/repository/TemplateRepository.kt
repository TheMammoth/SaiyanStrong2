package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.WorkoutTemplate
import kotlinx.coroutines.flow.Flow

interface TemplateRepository {
    /** The user's own templates, without the days of programs. */
    fun getAllTemplates(): Flow<List<WorkoutTemplate>>
    fun getProgramDayTemplates(): Flow<List<WorkoutTemplate>>
    /** Any template, also a program's day. */
    fun getTemplate(templateId: Long): Flow<WorkoutTemplate?>
    suspend fun saveTemplate(name: String, exercises: List<TemplateExercise>, isFromCoach: Boolean = false): Long
    /** Replaces the name and all exercises. */
    suspend fun updateTemplate(templateId: Long, name: String, exercises: List<TemplateExercise>)
    suspend fun deleteTemplate(templateId: Long)
}
