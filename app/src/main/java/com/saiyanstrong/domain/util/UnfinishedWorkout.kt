package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.WorkoutDraft

/**
 * Ends the running workout [draft] so that it's never saved twice and never lost, wherever the app closes on the way. First the date it
 * gets in the database is written to its file ([mark]); the file goes last. Until then the workout is in the file, in the database, or in
 * both, and the date in the file tells which. [inFile] = the file as it is now.
 */
suspend fun finishOnce(
    draft: WorkoutDraft, inFile: WorkoutDraft?, findSaved: suspend (dateMs: Long) -> Long?, mark: suspend (WorkoutDraft) -> Unit,
    save: suspend (dateMs: Long) -> Long, deleteDraft: suspend () -> Unit
): Long {
    val alreadySaved = inFile?.takeIf { it.startedMs == draft.startedMs }?.finishDateMs?.let { findSaved(it) }
    val sessionId = alreadySaved ?: run {
        val dateMs = freeTime(draft.startMs) { findSaved(it) != null }
        mark(draft.copy(finishDateMs = dateMs))
        save(dateMs)
    }
    deleteDraft()
    return sessionId
}

/** [draft], unless it's in the database already: then the app closed right after saving it, and only its file is left. */
suspend fun stillRunning(
    draft: WorkoutDraft?, findSaved: suspend (dateMs: Long) -> Long?, deleteDraft: suspend (startedMs: Long) -> Unit
): WorkoutDraft? {
    // Without a date: not finished, or finished by v0.132.0 or older, which saved it with its first start.
    if (draft == null || findSaved(draft.finishDateMs ?: draft.startedMs) == null) return draft
    deleteDraft(draft.startedMs)
    return null
}
