package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.repository.BackupRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.RecapCalculator
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.ZoneId
import javax.inject.Inject

/** Goes on when the user leaves the page: half a restore would be worse than none. */
class RestoreBackupUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
    private val newStageUseCase: NewStageUseCase,
    private val userRepository: UserRepository
) {
    suspend fun execute(): Result<Unit> = withContext(NonCancellable) {
        backupRepository.restoreLatest().onSuccess {
            // Nothing in the backup is news: no "new stage" page, no old recap or its opening, no intro.
            newStageUseCase.rememberCurrent()
            userRepository.setRecapNotified(weekStart = lastPeriodStart(RecapKind.WEEK), monthStart = lastPeriodStart(RecapKind.MONTH))
            userRepository.setOpeningSeen(weekStart = lastPeriodStart(RecapKind.WEEK), monthStart = lastPeriodStart(RecapKind.MONTH))
            userRepository.setOnboardingComplete(true)
        }
    }

    private fun lastPeriodStart(kind: RecapKind): Long =
        RecapCalculator.finishedPeriods(kind, System.currentTimeMillis(), ZoneId.systemDefault(), count = 1).first().startMs
}
