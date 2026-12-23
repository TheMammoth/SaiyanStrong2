package com.saiyanstrong.data.repository

import com.saiyanstrong.data.local.dao.LiftStyleDao
import com.saiyanstrong.data.local.entity.LiftStyleEntity
import com.saiyanstrong.domain.model.BarPosition
import com.saiyanstrong.domain.model.BenchArch
import com.saiyanstrong.domain.model.DeadliftStance
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.RepStop
import com.saiyanstrong.domain.model.StyleRole
import com.saiyanstrong.domain.repository.LiftStyleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiftStyleRepositoryImpl @Inject constructor(
    private val dao: LiftStyleDao
) : LiftStyleRepository {

    override fun getAll(): Flow<Map<Int, List<LiftStyle>>> =
        dao.getAll().map { rows -> rows.map { it.toDomain() }.groupBy { it.exerciseId } }

    override suspend fun save(style: LiftStyle) {
        if (style.id == 0L) dao.insert(style.toEntity()) else dao.update(style.toEntity())
    }

    override suspend fun archive(styleId: Long) = dao.archive(styleId)

    override suspend fun restoreRemoved(exerciseId: Int) = dao.restoreForExercise(exerciseId)

    private fun LiftStyleEntity.toDomain() = LiftStyle(
        id = id,
        exerciseId = exerciseId,
        name = name,
        role = enumOrNull<StyleRole>(role) ?: StyleRole.CUSTOM,
        barPosition = enumOrNull<BarPosition>(barPosition),
        squatHipCm = squatHipCm,
        arch = enumOrNull<BenchArch>(arch),
        gripWidthCm = gripWidthCm,
        stance = enumOrNull<DeadliftStance>(stance),
        repStop = enumOrNull<RepStop>(repStop),
        archived = archived,
        kneeTravelCm = kneeTravelCm
    )

    private fun LiftStyle.toEntity() = LiftStyleEntity(
        id = id,
        exerciseId = exerciseId,
        name = name.trim(),
        role = role.name,
        barPosition = barPosition?.name,
        squatHipCm = squatHipCm,
        arch = arch?.name,
        gripWidthCm = gripWidthCm,
        stance = stance?.name,
        repStop = repStop?.name,
        archived = archived,
        kneeTravelCm = kneeTravelCm
    )

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }
}
