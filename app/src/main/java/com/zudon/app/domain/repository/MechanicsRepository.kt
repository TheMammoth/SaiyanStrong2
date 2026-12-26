package com.zudon.app.domain.repository

import com.zudon.app.domain.model.ExerciseMechanics

/** Exercise mechanics from the bundled JSON asset, parsed once. */
interface MechanicsRepository {
    /** Exercise id → mechanics. */
    suspend fun getAll(): Map<Int, ExerciseMechanics>
    suspend fun get(exerciseId: Int): ExerciseMechanics?
}
