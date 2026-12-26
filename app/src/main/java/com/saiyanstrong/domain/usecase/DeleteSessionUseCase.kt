package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.PendingClipRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Deleting a session must reverse the lifetime power it earned — otherwise Power Level
 * (and the Saiyan stage derived from it) stays inflated by sessions that no longer exist.
 * CompleteSessionUseCase is the only other place lifetime power changes, so this is the
 * one place a deletion needs to undo that.
 */
class DeleteSessionUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val pendingClipRepository: PendingClipRepository
) {
    suspend fun execute(sessionId: Long) {
        val session = sessionRepository.getSessionById(sessionId).first()
        val setIds = session?.exerciseLogs.orEmpty().flatMap { log -> log.sets.map { it.id } }.toSet()
        val clips = pendingClipRepository.clips.first().filter { it.setLogId in setIds }
        sessionRepository.deleteSession(sessionId)
        session?.let { userRepository.addPowerEarned(-it.powerEarned) }
        // The question before said that they go too.
        clips.forEach { pendingClipRepository.delete(it.clip.fileName) }
    }
}
