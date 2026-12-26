package com.saiyanstrong

import com.saiyanstrong.util.UpdateInstaller
import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.saiyanstrong.data.worker.RecapWorker
import java.util.concurrent.TimeUnit
import com.saiyanstrong.data.local.dao.ExerciseDao
import com.saiyanstrong.data.local.seed.ExerciseSeeder
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SaiyanStrongApp : Application(), Configuration.Provider {

    @Inject lateinit var exerciseDao: ExerciseDao
    @Inject lateinit var liftStyleDao: com.saiyanstrong.data.local.dao.LiftStyleDao
    @Inject lateinit var hiltWorkerFactory: HiltWorkerFactory
    @Inject lateinit var pendingClipRepository: com.saiyanstrong.domain.repository.PendingClipRepository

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
            liftStyleDao.insertMissing(com.saiyanstrong.data.local.entity.LiftStyleEntity.DEFAULTS)
        }
        val startedMs = System.currentTimeMillis()
        // Downloaded update APKs are done with once the app starts again: free the space.
        applicationScope.launch(Dispatchers.IO) {
            runCatching { UpdateInstaller.clearDownloadedUpdates(this@SaiyanStrongApp) }
            runCatching { com.saiyanstrong.util.DataExportWriter.clearExports(this@SaiyanStrongApp) }
            runCatching { com.saiyanstrong.util.barpath.PathVideoExporter.clearExports(this@SaiyanStrongApp) }
            runCatching { com.saiyanstrong.util.barpath.RecordingCache.clear(this@SaiyanStrongApp, beforeMs = startedMs) }
            // Shared files from before the app was called ZUDON (v0.149.0).
            runCatching { java.io.File(cacheDir, "shares").listFiles { file -> file.name.startsWith("saiyanstrong-") }?.forEach { it.delete() } }
            // Videos nobody knows go into the list on Home.
            runCatching { pendingClipRepository.tidyUp(beforeMs = startedMs) }
            // Exercise photos from the internet, gone since v0.135.0. Nothing fills this folder any more.
            runCatching { java.io.File(cacheDir, "image_cache").deleteRecursively() }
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
