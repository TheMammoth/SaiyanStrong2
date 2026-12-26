package com.saiyanstrong.data.repository

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Constraints
import androidx.work.await
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.data.backup.BackupEnvelope
import com.saiyanstrong.data.backup.BackupSerializer
import com.saiyanstrong.data.datastore.UserPreferencesDataStore
import com.saiyanstrong.data.remote.cloudCall
import com.saiyanstrong.data.worker.BackupWorker
import com.saiyanstrong.domain.model.BackupOutcome
import com.saiyanstrong.domain.model.CloudBackup
import com.saiyanstrong.domain.repository.BackupRepository
import com.saiyanstrong.domain.util.BackupRules
import com.saiyanstrong.domain.util.OwnMessageException
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.NotFoundRestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.storage.storage
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val supabaseClient: SupabaseClient,
    private val backupSerializer: BackupSerializer,
    private val userPreferencesDataStore: UserPreferencesDataStore
) : BackupRepository {

    /** Looking, uploading and restoring never run at the same time. */
    private val mutex = Mutex()

    /** What was found for which user; another account never sees it. */
    private data class Looked(val userId: String, val cloud: CloudBackup)
    private val looked = MutableStateFlow<Looked?>(null)

    override val cloudBackup: Flow<CloudBackup> = combine(supabaseClient.auth.sessionStatus, looked) { status, known ->
        val userId = (status as? SessionStatus.Authenticated)?.session?.user?.id
        known?.takeIf { it.userId == userId }?.cloud ?: CloudBackup.Looking
    }

    override suspend fun lookInCloud(): CloudBackup = mutex.withLock {
        cloudCall { look(signedInUserId()) }.getOrDefault(CloudBackup.Unknown)
    }

    override suspend fun backupNow(replaceMadeAtMs: Long?): Result<BackupOutcome> = mutex.withLock {
        cloudCall {
            val userId = signedInUserId()
            val cloud = look(userId)
            when (BackupRules.upload(cloud, replaceMadeAtMs)) {
                BackupRules.Upload.YES -> {
                    upload(userId)
                    BackupOutcome.Done
                }
                BackupRules.Upload.ASK -> BackupOutcome.NotOurs(cloud as CloudBackup.Found)
                BackupRules.Upload.WAIT -> error("Not known what is in the cloud")
            }
        }
    }

    override suspend fun restoreLatest(): Result<Unit> = mutex.withLock {
        cloudCall {
            val userId = signedInUserId()
            val envelope = backupSerializer.decode(String(download(userId)))
            if (envelope.appVersionCode > BuildConfig.VERSION_CODE) {
                throw OwnMessageException("Backup was made with a newer app version. Update the app first.")
            }
            withContext(NonCancellable) {
                backupSerializer.restore(envelope.payload)
                rememberAsOurs(userId, envelope.timestampMs, envelope.appVersionCode)
            }
        }
    }

    private suspend fun signedInUserId(): String {
        supabaseClient.auth.awaitInitialization()
        return currentUserId() ?: throw OwnMessageException("You're not signed in.")
    }

    /** Null without a token too: such a call is made as nobody, and the server hides everything from nobody. */
    private fun currentUserId(): String? =
        supabaseClient.auth.run { if (currentAccessTokenOrNull() == null) null else currentUserOrNull()?.id }

    /** Throws when the server can't be asked; what was known before is then not known any more. */
    private suspend fun look(userId: String): CloudBackup {
        if (looked.value.let { it?.userId != userId || it.cloud == CloudBackup.Unknown }) looked.value = Looked(userId, CloudBackup.Looking)
        return try {
            ask(userId).also { looked.value = Looked(userId, it) }
        } catch (e: Throwable) {
            looked.value = Looked(userId, CloudBackup.Unknown)
            throw e
        }
    }

    private suspend fun ask(userId: String): CloudBackup {
        val start = try {
            download(userId, firstBytes = HEADER_BYTES)
        } catch (e: RestException) {
            if (e !is NotFoundRestException && e.statusCode != NOT_FOUND) throw e
            // The same answer comes when the sign-in isn't accepted. So the folder has to be empty as well, for the same user.
            val files = supabaseClient.storage.from(BACKUPS_BUCKET).list(userId)
            if (files.any { it.name == FILE_NAME } || currentUserId() != userId) error("Two different answers")
            return CloudBackup.None
        }
        val header = BackupRules.header(String(start)) ?: return CloudBackup.Found(madeAtMs = 0L, appVersionCode = 0, isOurs = false)
        val last = userPreferencesDataStore.lastBackupAtMs.first()
        val started = userPreferencesDataStore.startedBackupAtMs.first()
        val isOurs = BackupRules.isOurs(header.madeAtMs, listOf(last, started))
        // An upload that arrived without its answer. The next upload takes the place of its time.
        if (isOurs && header.madeAtMs != last) userPreferencesDataStore.setLastBackupAtMs(header.madeAtMs)
        return CloudBackup.Found(header.madeAtMs, header.appVersionCode, isOurs)
    }

    /** [firstBytes] = only the start of the file; the server may still send all of it. */
    private suspend fun download(userId: String, firstBytes: Int? = null): ByteArray =
        supabaseClient.storage.from(BACKUPS_BUCKET).downloadAuthenticated("$userId/$FILE_NAME") {
            httpOverride {
                // Never an old copy that is kept somewhere on the way.
                url.parameters.append("cacheNonce", System.currentTimeMillis().toString())
                firstBytes?.let { header(HttpHeaders.Range, "bytes=0-${it - 1}") }
            }
        }

    private suspend fun upload(userId: String) {
        val nowMs = System.currentTimeMillis()
        val json = backupSerializer.encode(BackupEnvelope(nowMs, BuildConfig.VERSION_CODE, backupSerializer.buildPayload()))
        // Before the upload: it can arrive although the app is stopped or the answer gets lost.
        userPreferencesDataStore.setStartedBackupAtMs(nowMs)
        supabaseClient.storage.from(BACKUPS_BUCKET).upload(path = "$userId/$FILE_NAME", data = json.toByteArray()) { upsert = true }
        withContext(NonCancellable) { rememberAsOurs(userId, nowMs, BuildConfig.VERSION_CODE) }
    }

    private suspend fun rememberAsOurs(userId: String, madeAtMs: Long, appVersionCode: Int) {
        userPreferencesDataStore.setLastBackupAtMs(madeAtMs)
        looked.value = Looked(userId, CloudBackup.Found(madeAtMs, appVersionCode, isOurs = true))
    }

    override fun scheduleAutoBackup() {
        if (supabaseClient.auth.currentUserOrNull() == null) return
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(BackupWorker.UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override suspend fun cancelAutoBackup() {
        WorkManager.getInstance(context).cancelUniqueWork(BackupWorker.UNIQUE_WORK_NAME).await()
    }

    override suspend fun forgetLastBackup() {
        userPreferencesDataStore.setLastBackupAtMs(0L)
        userPreferencesDataStore.setStartedBackupAtMs(0L)
        looked.value = null
    }

    private companion object {
        const val BACKUPS_BUCKET = "backups"
        const val FILE_NAME = "latest.json"
        const val NOT_FOUND = 404

        /** The time and the version are the first two values of the file. */
        const val HEADER_BYTES = 1024
    }
}
