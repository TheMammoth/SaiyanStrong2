package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.rankStep
import com.zudon.app.domain.util.replayStep
import com.zudon.app.domain.util.stageStep
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Decides when the "new stage" page and the panel of a new rank are shown: once per level and rank, after a finished workout. */
class NewStageUseCase @Inject constructor(
    private val userRepository: UserRepository,
    private val getEvolutionStageUseCase: GetEvolutionStageUseCase
) {
    /** The step to show now, or null. It counts as shown from here on, and with a new level the rank of now too. */
    suspend fun takeStep(): StageStep? {
        val lastShown = userRepository.getLastShownStage().first()
        val current = currentRank()
        val step = stageStep(lastShown, current.stage)
        if (lastShown == null || step != null) userRepository.setLastShownStage(current.stage)
        if (step != null) raiseRank(current)
        return step
    }

    /** The rank whose panel is shown now, or null. The rank of now counts as shown from here on. */
    suspend fun takeRank(): Rank? {
        val current = currentRank()
        val step = rankStep(
            lastShown = userRepository.getLastShownRank().first(), lastShownStage = userRepository.getLastShownStage().first(), current = current
        )
        raiseRank(current)
        return step
    }

    /** The step into [stage] once more, to look at; null for the first one. Nothing counts as shown. */
    fun replayOf(stage: ZudonStage): StageStep? = replayStep(stage)

    /** The first start of a version that remembers levels or ranks: the current one counts as shown. */
    suspend fun startRemembering() {
        if (userRepository.getLastShownStage().first() == null) userRepository.setLastShownStage(currentRank().stage)
        if (userRepository.getLastShownRank().first() == null) userRepository.setLastShownRank(currentRank())
    }

    /** For a restored backup: its level and rank aren't news. */
    suspend fun rememberCurrent() {
        val current = currentRank()
        userRepository.setLastShownStage(current.stage)
        userRepository.setLastShownRank(current)
    }

    /** Never down: a rank reached again after a deleted workout isn't news. */
    private suspend fun raiseRank(current: Rank) {
        val lastShown = userRepository.getLastShownRank().first()
        if (lastShown == null || current > lastShown) userRepository.setLastShownRank(current)
    }

    private suspend fun currentRank(): Rank = getEvolutionStageUseCase.execute().first().rank
}
