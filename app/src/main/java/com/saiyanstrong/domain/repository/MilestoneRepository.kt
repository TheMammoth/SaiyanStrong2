package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.MilestoneDef

/** The milestone definitions (bundled JSON asset). */
interface MilestoneRepository {
    suspend fun getMilestones(): List<MilestoneDef>
}
