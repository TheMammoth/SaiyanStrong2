package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.WorkoutDraft

/**
 * Ends a running workout so that it's never saved twice and never lost, wherever the app closes on the way. The file goes
 * last: until then the workout is in the file, in the database, or in both, and [findSaved] tells which.
 */
suspend fun finishOnce(findSaved: suspend () -> Long?, save: suspend () -> Long, deleteDraft: suspend () -> Unit): Long {
    val sessionId = findSaved() ?: save()
    deleteDraft()
    return sessionId
}

/** [draft], unless it's in the database already: then the app closed right after saving it, and only its file is left. */
suspend fun stillRunning(
    draft: WorkoutDraft?, findSaved: suspend (startedMs: Long) -> Long?, deleteDraft: suspend (startedMs: Long) -> Unit
): WorkoutDraft? {
    if (draft == null || findSaved(draft.startedMs) == null) return draft
    deleteDraft(draft.startedMs)
    return null
}
