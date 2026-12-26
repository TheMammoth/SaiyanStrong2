package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.AccountDeletion
import com.saiyanstrong.domain.repository.AuthRepository
import com.saiyanstrong.domain.repository.BackupRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Deletes the account and everything in the cloud, never anything on the phone. Goes on when the user leaves the page. */
@Singleton
class DeleteAccountUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val backupRepository: BackupRepository
) {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /** Null = it's running already. */
    suspend fun execute(): AccountDeletion? {
        if (!_isRunning.compareAndSet(expect = false, update = true)) return null
        return try {
            withContext(NonCancellable) { delete() }
        } finally {
            _isRunning.value = false
        }
    }

    private suspend fun delete(): AccountDeletion {
        // First, so that no planned backup is uploaded after the files are gone.
        backupRepository.cancelAutoBackup()
        val result = authRepository.deleteAccount()
        when (result) {
            AccountDeletion.DELETED -> {
                backupRepository.forgetLastBackup()
                authRepository.forgetSession()
            }
            // The server did nothing, so the planned backup comes back.
            AccountDeletion.SUBSCRIPTION_RUNNING -> backupRepository.scheduleAutoBackup()
            // Maybe the account is gone: no upload. The next workout plans a backup again.
            AccountDeletion.FAILED -> Unit
        }
        return result
    }
}
