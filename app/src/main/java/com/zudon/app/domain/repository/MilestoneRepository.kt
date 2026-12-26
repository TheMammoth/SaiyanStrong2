package com.zudon.app.domain.repository

import com.zudon.app.domain.model.MilestoneDef

/** The milestone definitions (bundled JSON asset). */
interface MilestoneRepository {
    suspend fun getMilestones(): List<MilestoneDef>
}
