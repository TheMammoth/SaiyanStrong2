package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.TemplateRepository
import com.saiyanstrong.domain.util.LoadProgression
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * "Add kg when all reps are done". A normal template's own kg goes up; for a program the extra kg is kept with its run,
 * so the plan stays as written and a new run starts from it again.
 */
class ProgressLoadsUseCase @Inject constructor(
    private val templateRepository: TemplateRepository,
    private val programRepository: ProgramRepository
) {
    /** The exercises to start a workout with, extra kg included. */
    suspend fun plannedExercises(templateId: Long, programDayId: Long?): List<TemplateExercise> {
        val exercises = templateRepository.getTemplate(templateId).first()?.exercises.orEmpty()
        return LoadProgression.withAdded(exercises, activeProgramWith(programDayId)?.addedKg.orEmpty())
    }

    /** Call before the program moves on. */
    suspend fun onWorkoutFinished(templateId: Long, programDayId: Long?, exerciseLogs: List<ExerciseLog>) {
        val loggedSets = exerciseLogs.associate { it.exercise.id to it.sets }
        val earnedKg = LoadProgression.earned(plannedExercises(templateId, programDayId), loggedSets)
        if (earnedKg.isEmpty()) return
        if (programDayId != null) {
            val active = activeProgramWith(programDayId)?.takeIf { it.today?.id == programDayId } ?: return
            earnedKg.forEach { (exerciseId, kg) ->
                programRepository.setAddedKg(active.runId, exerciseId, (active.addedKg[exerciseId] ?: 0.0) + kg)
            }
        } else {
            val template = templateRepository.getTemplate(templateId).first() ?: return
            templateRepository.updateTemplate(templateId, template.name, LoadProgression.withAdded(template.exercises, earnedKg))
        }
    }

    private suspend fun activeProgramWith(programDayId: Long?) =
        if (programDayId == null) null
        else programRepository.getActiveProgram().first()?.takeIf { active -> active.program.days.any { it.id == programDayId } }
}
