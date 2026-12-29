package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeAnimation
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.isDrawnFromTheSide
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Composes two repositories (BiomechanicsRepository for the archetype content/angle template,
 * UserRepository for the user's saved custom ratios) rather than either repository depending on
 * the other — cross-repository resolution belongs at the use-case layer per this project's
 * Clean Architecture rule ("Use Cases call Repository interfaces"). */
class GetArchetypeAnimationUseCase @Inject constructor(
    private val biomechanicsRepository: BiomechanicsRepository,
    private val userRepository: UserRepository
) {
    suspend fun execute(archetype: Archetype, lift: LiftType): ArchetypeAnimation {
        if (archetype != Archetype.CUSTOM) {
            return biomechanicsRepository.getAnimation(archetype, lift)
        }
        // CUSTOM has no JSON entry — reuse PROPORTIONAL's angle keyframes and content (sagittal
        // joint angles are a movement-pattern choice, not a body proportion the user sets here),
        // swap in the user's own saved LimbRatios.
        val template = biomechanicsRepository.getAnimation(Archetype.PROPORTIONAL, lift)
        // A press shows the same man for every body, so nothing can be said about the own proportions there.
        if (!lift.isDrawnFromTheSide) {
            return template.copy(archetype = Archetype.CUSTOM, mechanicalFacts = emptyList(), stanceCue = "", irrelevantCue = "")
        }
        val customRatios = userRepository.getCustomLimbRatios().first()
        return template.copy(
            archetype = Archetype.CUSTOM,
            limbRatios = customRatios,
            mechanicalFacts = listOf(
                "This build reflects the proportions you set below — torso lean, joint travel, and " +
                    "depth follow whatever thigh, shin, and torso lengths you chose.",
                "Widening or narrowing a ratio changes how this animation moves; there's no single " +
                    "correct setting, only what matches your own build.",
                "The mechanics scale with your proportions the same way every body has to work with " +
                    "its own leverages."
            ),
            stanceCue = "Adjust the sliders until the standing pose matches your own proportions, " +
                "then compare the movement to how the lift actually feels for you.",
            irrelevantCue = "\"Everyone's lift should look the same\" → mechanics scale with the " +
                "proportions set here — there's no universal template to match."
        )
    }
}
