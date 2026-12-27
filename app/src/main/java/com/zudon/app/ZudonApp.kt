package com.zudon.app

import com.zudon.app.util.UpdateInstaller
import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.zudon.app.data.worker.RecapWorker
import java.util.concurrent.TimeUnit
import com.zudon.app.data.local.dao.ExerciseDao
import com.zudon.app.data.local.seed.ExerciseSeeder
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ZudonApp : Application(), Configuration.Provider {

    @Inject lateinit var exerciseDao: ExerciseDao
    @Inject lateinit var liftStyleDao: com.zudon.app.data.local.dao.LiftStyleDao
    @Inject lateinit var hiltWorkerFactory: HiltWorkerFactory
    @Inject lateinit var pendingClipRepository: com.zudon.app.domain.repository.PendingClipRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(hiltWorkerFactory)
            .build()

    override fun onCreate() {
        CrashReporter.install(this) // before super so even Hilt/startup crashes are captured
        super.onCreate()
        applicationScope.launch {
            exerciseDao.insertAll(ExerciseSeeder.DATA)
            liftStyleDao.insertMissing(com.zudon.app.data.local.entity.LiftStyleEntity.DEFAULTS)
        }
        val startedMs = System.currentTimeMillis()
        // Downloaded update APKs are done with once the app starts again: free the space.
        applicationScope.launch(Dispatchers.IO) {
            runCatching { UpdateInstaller.clearDownloadedUpdates(this@ZudonApp) }
            runCatching { com.zudon.app.util.DataExportWriter.clearExports(this@ZudonApp) }
            runCatching { com.zudon.app.util.barpath.PathVideoExporter.clearExports(this@ZudonApp) }
            runCatching { com.zudon.app.presentation.screens.recaps.opening.OpeningVideoMaker.clearExports(this@ZudonApp) }
            runCatching { com.zudon.app.util.barpath.RecordingCache.clear(this@ZudonApp, beforeMs = startedMs) }
            // Videos nobody knows go into the list on Home.
            runCatching { pendingClipRepository.tidyUp(beforeMs = startedMs) }
        }
        // Daily check for a new weekly/monthly recap to announce (KEEP: scheduled once).
        runCatching {
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                RecapWorker.UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RecapWorker>(1, TimeUnit.DAYS).build()
            )
        }
    }
}
