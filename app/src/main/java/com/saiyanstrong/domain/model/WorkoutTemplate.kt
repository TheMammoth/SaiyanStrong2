package com.saiyanstrong.domain.model

data class WorkoutTemplate(
    val id: Long = 0,
    val name: String,
    val createdMs: Long,
    val exercises: List<TemplateExercise>,
    val isFromCoach: Boolean = false
) {
    val exerciseIds: List<Int> get() = exercises.map { it.exerciseId }
    val exerciseNames: List<String> get() = exercises.map { it.name }
}
