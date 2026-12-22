package com.saiyanstrong.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.GetRecapsUseCase
import com.saiyanstrong.util.RecapNotifier
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Daily: when a new weekly (Monday) or monthly (1st) recap with sessions is ready and hasn't been
 * announced, posts a local notification. Off when recap notifications are off.
 */
@HiltWorker
class RecapWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val getRecapsUseCase: GetRecapsUseCase,
    private val userRepository: UserRepository,
    private val notifier: RecapNotifier,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = runCatching {
        if (!userRepository.getRecapNotifications().first()) return Result.success()
        val (weekDone, monthDone) = userRepository.getRecapNotified()
        val week = getRecapsUseCase.summaries(RecapKind.WEEK).firstOrNull()
        val month = getRecapsUseCase.summaries(RecapKind.MONTH).firstOrNull()
        // Only the most recent finished period is announced; older ones never are.
        val newWeek = week?.takeIf { it.period.startMs > weekDone && it.period.endMs > System.currentTimeMillis() - FRESH_MS }
        val newMonth = month?.takeIf { it.period.startMs > monthDone && it.period.endMs > System.currentTimeMillis() - FRESH_MS }
        newWeek?.let { notifier.notifyReady(RecapKind.WEEK, it.period.startMs) }
        newMonth?.let { notifier.notifyReady(RecapKind.MONTH, it.period.startMs) }
        userRepository.setRecapNotified(newWeek?.period?.startMs, newMonth?.period?.startMs)
        Result.success()
    }.getOrElse { Result.retry() }

    companion object {
        const val UNIQUE_WORK_NAME = "recap_check"
        /** A recap whose period ended more than 3 days ago isn't "new" any more. */
        private const val FRESH_MS = 3L * 24 * 60 * 60 * 1000
    }
}
