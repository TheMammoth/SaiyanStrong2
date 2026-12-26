package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.ClipInfo
import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.OpenedClip
import com.saiyanstrong.domain.model.PendingClip
import kotlinx.coroutines.flow.Flow

/** The filmed videos that aren't analysed yet. A clip is known by the name of its file. */
interface PendingClipRepository {
    /** Those of finished workouts, oldest first. One whose file is gone isn't in it. Clips of the running workout are in its draft. */
    val clips: Flow<List<PendingClip>>

    /** Moves the recording to the folder of the clips, with [info] next to it. Null = not possible (a full phone); the recording is still there. */
    suspend fun keep(videoPath: String, info: ClipInfo): FilmedClip?

    /** "Analyse now": the video goes back to the recordings, as if it was never kept. Returns its path; null = not possible. */
    suspend fun release(fileName: String): String?

    /** Null = the video isn't on the phone any more. */
    suspend fun open(fileName: String): OpenedClip?

    /** For a clip of a finished workout; the running workout keeps its own. */
    suspend fun saveTrim(fileName: String, startMs: Long, endMs: Long)

    /** "Keep them": ask again 14 days after [nowMs]. */
    suspend fun askLater(fileNames: List<String>, nowMs: Long)

    /** The only place in the app that deletes a clip: after its analysis was saved, or after the user said yes. */
    suspend fun delete(fileName: String)

    fun sizeBytes(fileName: String): Long

    /** Space left for recording. */
    fun freeBytes(): Long

    /** At app start: finishes deletes that were cut off, and brings back clips nobody knows ("Without a set"). [beforeMs] = the start of the app. */
    suspend fun tidyUp(beforeMs: Long)
}
