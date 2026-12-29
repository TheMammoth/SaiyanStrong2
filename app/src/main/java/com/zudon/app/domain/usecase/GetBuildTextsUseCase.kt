package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.BuildTexts
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.util.isDrawnFromTheSide
import javax.inject.Inject

/** The texts of a body type; the own proportions have theirs here, not in the file. */
class GetBuildTextsUseCase @Inject constructor(private val biomechanicsRepository: BiomechanicsRepository) {
    suspend fun execute(archetype: Archetype, lift: LiftType): BuildTexts {
        if (archetype != Archetype.CUSTOM) return biomechanicsRepository.getBuildTexts(archetype, lift)
        // A press shows the same man for every body, so nothing can be said about the own proportions there.
        if (!lift.isDrawnFromTheSide) {
            return BuildTexts(Archetype.CUSTOM, lift, mechanicalFacts = emptyList(), stanceCue = "", irrelevantCue = "")
        }
        return BuildTexts(
            archetype = Archetype.CUSTOM,
            lift = lift,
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
