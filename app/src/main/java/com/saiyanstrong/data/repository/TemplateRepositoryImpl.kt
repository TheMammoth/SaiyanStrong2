package com.saiyanstrong.data.repository

import androidx.room.withTransaction
import com.saiyanstrong.data.local.AppDatabase
import com.saiyanstrong.data.local.dao.TemplateDao
import com.saiyanstrong.data.local.entity.TemplateEntity
import com.saiyanstrong.data.local.entity.TemplateExerciseEntity
import com.saiyanstrong.data.mapper.toDomain
import com.saiyanstrong.data.mapper.toEntity
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.domain.repository.TemplateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TemplateRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val templateDao: TemplateDao
) : TemplateRepository {

    override fun getAllTemplates(): Flow<List<WorkoutTemplate>> = withExercises(templateDao.getAll())

    override fun getProgramDayTemplates(): Flow<List<WorkoutTemplate>> = withExercises(templateDao.getProgramDayTemplates())

    override fun getTemplate(templateId: Long): Flow<WorkoutTemplate?> =
        withExercises(templateDao.getById(templateId)).map { it.firstOrNull() }

    private fun withExercises(templateRows: Flow<List<TemplateEntity>>): Flow<List<WorkoutTemplate>> =
        combine(
            templateRows,
            templateDao.getAllTemplateExerciseEntries(),
            templateDao.getAllTemplateSets()
        ) { templates, entries, sets ->
            val setsByExercise = sets.groupBy { it.templateExerciseId }
            val entriesByTemplate = entries.groupBy { it.templateId }
            templates.map { template ->
                val templateEntries = entriesByTemplate[template.id].orEmpty()
                WorkoutTemplate(
                    id = template.id,
                    name = template.name,
                    createdMs = template.createdMs,
                    exercises = templateEntries.map { entry ->
                        TemplateExercise(
                            entry.exerciseId, entry.name, entry.note, setsByExercise[entry.id].orEmpty().map { it.toDomain() }, entry.supersetGroup,
                            entry.progressionKg
                        )
                    },
                    isFromCoach = template.isFromCoach
                )
            }
        }

    override suspend fun saveTemplate(name: String, exercises: List<TemplateExercise>, isFromCoach: Boolean): Long =
        appDatabase.withTransaction {
            val templateId = templateDao.insert(
                TemplateEntity(name = name, createdMs = System.currentTimeMillis(), isFromCoach = isFromCoach)
            )
            insertExercises(templateId, exercises)
            templateId
        }

    override suspend fun updateTemplate(templateId: Long, name: String, exercises: List<TemplateExercise>) =
        appDatabase.withTransaction {
            templateDao.updateName(templateId, name)
            templateDao.deleteExercisesOf(templateId)
            insertExercises(templateId, exercises)
        }

    private suspend fun insertExercises(templateId: Long, exercises: List<TemplateExercise>) {
        exercises.forEachIndexed { index, exercise ->
            val templateExerciseId = templateDao.insertExercise(
                TemplateExerciseEntity(
                    templateId = templateId,
                    exerciseId = exercise.exerciseId,
                    orderIndex = index,
                    note = exercise.note,
                    supersetGroup = exercise.supersetGroup,
                    progressionKg = exercise.progressionKg
                )
            )
            templateDao.insertSets(exercise.sets.mapIndexed { i, set -> set.toEntity(templateExerciseId, setNumber = i + 1) })
        }
    }

    override suspend fun deleteTemplate(templateId: Long) =
        templateDao.deleteById(templateId)
}
