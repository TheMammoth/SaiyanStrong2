package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.DraftRest
import com.saiyanstrong.domain.model.WorkoutDraft
import kotlinx.coroutines.flow.StateFlow

/** Keeps the running workout in a file, so an update or a closed app can't lose it. */
interface WorkoutDraftRepository {
    /** null = none, or not read yet (see [load]). */
    val running: StateFlow<WorkoutDraft?>

    /** Reads the file the first time. One that can't be read is kept under another name and counts as none. */
    suspend fun load(): WorkoutDraft?

    /** From now on only [writer] can save: an older copy of the workout screen must not write over a newer one. */
    fun takeOver(writer: Any)

    /** Does nothing for a workout that was deleted, for a [writer] that was replaced, or while another workout is unfinished. */
    suspend fun save(writer: Any, draft: WorkoutDraft)

    /** The workout is about to go into the database: from now on [save] does nothing for it. */
    suspend fun saveFinishing(draft: WorkoutDraft)

    /** The rest that is running, also changed while the workout isn't on the screen. Does nothing without a saved workout. */
    suspend fun saveRest(rest: DraftRest?)

    /** Only when the finished workout is in the database, or after the user confirmed "Throw away". */
    suspend fun delete(startedMs: Long)
}
