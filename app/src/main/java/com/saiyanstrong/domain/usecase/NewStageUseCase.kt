package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.StageStep
import com.saiyanstrong.domain.util.stageStep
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

    /** The first start of a version that remembers stages: the current one counts as shown. */
    suspend fun startRemembering() {
        if (userRepository.getLastShownStage().first() == null) rememberCurrent()
    }

    /** For a restored backup: its stage isn't news. */
    suspend fun rememberCurrent() = userRepository.setLastShownStage(currentStage())

    private suspend fun currentStage(): SaiyanStage = getEvolutionStageUseCase.execute().first().stage
}
