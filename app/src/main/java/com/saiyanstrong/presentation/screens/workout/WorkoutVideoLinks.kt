package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.repository.PendingClipRepository
import com.saiyanstrong.presentation.screens.barpath.BarPathResultStore
import com.saiyanstrong.presentation.screens.barpath.WorkoutClipSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The videos of the running workout: what the video screen brings back for a set, and what goes. */
internal class WorkoutVideoLinks(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<ActiveWorkoutUiState>,
    /** Done once the workout is on the screen. */
    private val loaded: Deferred<Unit>,
    private val barPathResultStore: BarPathResultStore,
    private val clips: PendingClipRepository,
    /** Writes the workout to its file now. */
    private val saveNow: suspend () -> Unit,
    /** The style a set gets by itself. */
    private val styleFor: (state: ActiveWorkoutUiState, exerciseId: Int, reps: Int) -> Long?
) {
    /** For the video screen. */
    fun clipSet(exerciseId: Int, setIndex: Int): WorkoutClipSet {
        suspend fun find() = loaded.await().let { uiState.value.logOf(exerciseId)?.sets?.getOrNull(setIndex) }
        return WorkoutClipSet(
            find = { find() },
            setClip = { clip ->
                val old = find()?.clip
                uiState.update { state -> state.withSet(exerciseId, setIndex) { it.copy(clip = clip) } }
                saveNow()
                // Filmed again: the old one goes when the new one is there. The app asked before it opened the camera.
                if (old != null && clip != null && old.fileName != clip.fileName) clips.delete(old.fileName)
            }
        )
    }

    fun isThere(fileName: String): Boolean = clips.sizeBytes(fileName) > 0

    /** The user said yes, and it can't be undone any more. */
    fun delete(analysisIds: List<Long>, clipFiles: List<String>) {
        if (analysisIds.isNotEmpty() || clipFiles.isNotEmpty()) scope.launch(NonCancellable) { deleteAll(analysisIds, clipFiles) }
    }

    suspend fun deleteAll(analysisIds: List<Long>, clipFiles: List<String>) {
        analysisIds.forEach { barPathResultStore.delete(it) }
        clipFiles.forEach { clips.delete(it) }
    }

    /** The workout's screen closed while the Undo bar was still there: nobody can undo it now. */
    fun onClosed(undo: Undoable?) {
        undo?.clip?.let { CoroutineScope(Dispatchers.IO).launch { clips.delete(it) } }
    }

    /** "exerciseId:setIndex:analysisId:setType:clipFile" — a video analysis saved for a set of this workout; clipFile = the kept video it came from, or empty. */
    fun onLinked(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val analysisId = parts.getOrNull(2)?.toLongOrNull() ?: return
        val type = SetType.fromName(parts.getOrNull(3))
        val clipFile = parts.getOrNull(4)?.ifEmpty { null }
        scope.launch {
            loaded.await()
            // A set keeps one analysis: drop the one it had.
            val old = uiState.value.logOf(exerciseId)?.sets?.getOrNull(setIndex)?.analysisId
            uiState.update { state ->
                state.withSet(exerciseId, setIndex) { set ->
                    set.copy(analysisId = analysisId, setType = type, clip = set.clip?.takeIf { it.fileName != clipFile })
                }
            }
            if (clipFile != null) withContext(NonCancellable) {
                saveNow() // first the workout knows the analysis, then the whole video goes
                clips.delete(clipFile)
            }
            if (old != null && old != analysisId) barPathResultStore.delete(old)
        }
    }

    /** "exerciseId:setIndex:reps" — the user accepted the video's rep count. */
    fun onRepsUpdate(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val reps = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 } ?: return
        scope.launch {
            loaded.await()
            uiState.update { state ->
                state.withSet(exerciseId, setIndex) {
                    val automatic = it.styleId == styleFor(state, exerciseId, it.reps)
                    it.copy(reps = reps, volumeKg = it.weightKg * reps, styleId = if (automatic) styleFor(state, exerciseId, reps) else it.styleId)
                }
            }
        }
    }
}
