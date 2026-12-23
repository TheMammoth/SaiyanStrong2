package com.saiyanstrong.data.repository

import com.saiyanstrong.data.local.dao.BodyProfileDao
import com.saiyanstrong.data.local.entity.BodyProfileEntity
import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.repository.BodyProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BodyProfileRepositoryImpl @Inject constructor(
    private val dao: BodyProfileDao
) : BodyProfileRepository {

    override fun getLatest(): Flow<BodyProfile?> = dao.getLatest().map { it?.toDomain() }

    override suspend fun save(profile: BodyProfile) {
        dao.insert(
            BodyProfileEntity(
                measuredAtMs = profile.measuredAtMs,
                heightCm = profile.heightCm,
                knuckleHeightCm = profile.knuckleHeightCm,
                shoulderHeightCm = profile.shoulderHeightCm,
                upperArmCm = profile.upperArmCm,
                forearmCm = profile.forearmCm,
                footLeverCm = profile.footLeverCm,
                kneeHeightCm = profile.kneeHeightCm,
                hipHeightCm = profile.hipHeightCm,
                calfRangeCm = profile.calfRangeCm,
                curlRangeCm = profile.curlRangeCm,
                squatHipCm = profile.squatHipCm,
                kneeTravelCm = profile.kneeTravelCm
            )
        )
    }

    private fun BodyProfileEntity.toDomain() = BodyProfile(
        measuredAtMs = measuredAtMs,
        heightCm = heightCm,
        knuckleHeightCm = knuckleHeightCm,
        shoulderHeightCm = shoulderHeightCm,
        upperArmCm = upperArmCm,
        forearmCm = forearmCm,
        footLeverCm = footLeverCm,
        kneeHeightCm = kneeHeightCm,
        hipHeightCm = hipHeightCm,
        calfRangeCm = calfRangeCm,
        curlRangeCm = curlRangeCm,
        squatHipCm = squatHipCm,
        kneeTravelCm = kneeTravelCm
    )
}
