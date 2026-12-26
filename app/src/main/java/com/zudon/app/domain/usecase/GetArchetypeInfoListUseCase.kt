package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.repository.BiomechanicsRepository
import javax.inject.Inject

class GetArchetypeInfoListUseCase @Inject constructor(
    private val biomechanicsRepository: BiomechanicsRepository
) {
    suspend fun execute(): List<ArchetypeInfo> = biomechanicsRepository.getArchetypeInfoList()
}
