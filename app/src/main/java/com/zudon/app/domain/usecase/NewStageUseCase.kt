package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.replayStep
import com.zudon.app.domain.util.stageStep
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Decides when the "new stage" page is shown: once per stage, after a finished workout. */
class NewStageUseCase @Inject constructor(
    private val userRepository: UserRepository,
    private val getEvolutionStageUseCase: GetEvolutionStageUseCase
) {
    /** The step to show now, or null. It counts as shown from here on. */
    suspend fun takeStep(): StageStep? {
        val lastShown = userRepository.getLastShownStage().first()
        val current = currentStage()
        val step = stageStep(lastShown, current)
        if (lastShown == null || step != null) userRepository.setLastShownStage(current)
        return step
    }

    /** The step into [stage] once more, to look at; null for the first one. Nothing counts as shown. */
    fun replayOf(stage: ZudonStage): StageStep? = replayStep(stage)

    /** The first start of a version that remembers stages: the current one counts as shown. */
    suspend fun startRemembering() {
        if (userRepository.getLastShownStage().first() == null) rememberCurrent()
    }

    /** For a restored backup: its stage isn't news. */
    suspend fun rememberCurrent() = userRepository.setLastShownStage(currentStage())

    private suspend fun currentStage(): ZudonStage = getEvolutionStageUseCase.execute().first().stage
}
