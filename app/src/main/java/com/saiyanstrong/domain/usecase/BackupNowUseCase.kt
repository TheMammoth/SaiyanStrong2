package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.BackupOutcome
import com.saiyanstrong.domain.repository.BackupRepository
import javax.inject.Inject

class BackupNowUseCase @Inject constructor(
    private val backupRepository: BackupRepository
) {
    /** [replaceMadeAtMs] = the time of a backup of another install that the user wants to replace. */
    suspend fun execute(replaceMadeAtMs: Long? = null): Result<BackupOutcome> = backupRepository.backupNow(replaceMadeAtMs)
}
