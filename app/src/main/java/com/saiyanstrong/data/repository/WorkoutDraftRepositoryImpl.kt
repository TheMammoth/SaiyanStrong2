package com.saiyanstrong.data.repository

import android.content.Context
import com.saiyanstrong.data.draft.WorkoutDraftFile
import com.saiyanstrong.domain.model.DraftRest
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutDraftRepositoryImpl internal constructor(
    private val file: WorkoutDraftFile, private val now: () -> Long
) : WorkoutDraftRepository {

    @Inject constructor(@ApplicationContext context: Context) : this(WorkoutDraftFile(context.filesDir), System::currentTimeMillis)

    private val mutex = Mutex()
    private var isRead = false
    /** Finished, being finished or thrown away since the app started: a late save must not bring them back. */
    private val ended = mutableSetOf<Long>()
    @Volatile private var writer: Any? = null

    private val _running = MutableStateFlow<WorkoutDraft?>(null)
    override val running: StateFlow<WorkoutDraft?> = _running.asStateFlow()

    override suspend fun load(): WorkoutDraft? = locked { _running.value }

    override fun takeOver(writer: Any) {
        this.writer = writer
    }

    override suspend fun save(writer: Any, draft: WorkoutDraft) = locked {
        val isOther = _running.value.let { it != null && it.startedMs != draft.startedMs } // never over an unfinished one
        if (writer !== this.writer || draft.startedMs in ended || isOther) return@locked
        write(draft.copy(savedMs = now()))
    }

    override suspend fun saveFinishing(draft: WorkoutDraft) = locked {
        ended += draft.startedMs
        val isOther = _running.value.let { it != null && it.startedMs != draft.startedMs }
        if (!isOther) write(draft.copy(savedMs = now()))
    }

    override suspend fun saveRest(rest: DraftRest?) = locked {
        val draft = _running.value
        if (draft != null && draft.rest != rest) write(draft.copy(rest = rest))
    }

    private fun write(draft: WorkoutDraft) {
        _running.value = draft
        try {
            file.write(draft)
        } catch (e: IOException) {
            // A full disk: the version before is still there, and the next change tries again.
        }
    }

    override suspend fun delete(startedMs: Long) = locked {
        ended += startedMs
        if (_running.value?.startedMs == startedMs) {
            file.delete()
            _running.value = null
        }
    }

    /** One at a time, with the file read before the first change. */
    private suspend fun <T> locked(block: () -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!isRead) {
                _running.value = file.read()
                isRead = true
            }
            block()
        }
    }
}
