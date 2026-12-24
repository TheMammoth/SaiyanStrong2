package com.saiyanstrong.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.saiyanstrong.data.local.entity.TemplateEntity
import com.saiyanstrong.data.local.entity.TemplateExerciseEntity
import com.saiyanstrong.data.local.entity.TemplateSetEntity
import kotlinx.coroutines.flow.Flow

data class TemplateExerciseEntry(
    val id: Long,
    @ColumnInfo(name = "template_id") val templateId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    val name: String,
    val note: String?,
    @ColumnInfo(name = "superset_group") val supersetGroup: Int?,
    @ColumnInfo(name = "progression_kg") val progressionKg: Double?
)

@Dao
interface TemplateDao {
    /** The user's own templates; the days of programs are left out. */
    @Query("SELECT * FROM templates WHERE id NOT IN (SELECT template_id FROM program_days) ORDER BY created_ms DESC")
    fun getAll(): Flow<List<TemplateEntity>>

    @Query("""
        SELECT te.id, te.template_id, te.exercise_id, e.name, te.note, te.superset_group, te.progression_kg
        FROM template_exercises te
        INNER JOIN exercises e ON te.exercise_id = e.id
        ORDER BY te.order_index ASC
    """)
    fun getAllTemplateExerciseEntries(): Flow<List<TemplateExerciseEntry>>

    @Insert
    suspend fun insert(template: TemplateEntity): Long

    @Insert
    suspend fun insertAll(templates: List<TemplateEntity>)

    @Insert
    suspend fun insertExercise(templateExercise: TemplateExerciseEntity): Long

    @Insert
    suspend fun insertExercises(templateExercises: List<TemplateExerciseEntity>)

    @Insert
    suspend fun insertSets(sets: List<TemplateSetEntity>)

    @Query("UPDATE templates SET name = :name WHERE id = :templateId")
    suspend fun updateName(templateId: Long, name: String)

    /** Their planned sets go with them. */
    @Query("DELETE FROM template_exercises WHERE template_id = :templateId")
    suspend fun deleteExercisesOf(templateId: Long)

    @Query("DELETE FROM templates WHERE id = :templateId")
    suspend fun deleteById(templateId: Long)

    @Query("DELETE FROM templates")
    suspend fun deleteAll()

    @Query("DELETE FROM template_exercises")
    suspend fun deleteAllExercises()

    @Query("DELETE FROM template_sets")
    suspend fun deleteAllSets()

    @Query("SELECT * FROM template_sets ORDER BY template_exercise_id, set_number")
    fun getAllTemplateSets(): Flow<List<TemplateSetEntity>>

    @Query("SELECT * FROM templates WHERE id IN (SELECT template_id FROM program_days)")
    fun getProgramDayTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates WHERE id = :templateId")
    fun getById(templateId: Long): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates")
    fun getAllTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM template_exercises")
    fun getAllTemplateExercises(): Flow<List<TemplateExerciseEntity>>
}
