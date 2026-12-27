package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeAnimation
import com.zudon.app.domain.model.LiftType
import javax.inject.Inject

/** Backs both compare entry points (spec Screen 4): the visualizer's 2-up "Compare with
 * another build" and the selection screen's 4-up "Compare all four" — same use case, callers
 * just pass a different-sized [archetypes] list. */
class GetArchetypeComparisonUseCase @Inject constructor(
    private val getArchetypeAnimationUseCase: GetArchetypeAnimationUseCase
) {
    suspend fun execute(archetypes: List<Archetype>, lift: LiftType): List<ArchetypeAnimation> =
        archetypes.map { getArchetypeAnimationUseCase.execute(it, lift) }
}
