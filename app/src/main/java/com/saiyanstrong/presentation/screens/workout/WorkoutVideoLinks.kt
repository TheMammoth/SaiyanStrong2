package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.screens.barpath.BarPathResultStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the video screen brings back for a set of the running workout. */
internal class WorkoutVideoLinks(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<ActiveWorkoutUiState>,
    /** Done once the workout is on the screen. */
    private val loaded: Deferred<Unit>,
    private val barPathResultStore: BarPathResultStore,
    /** The style a set gets by itself. */
    private val styleFor: (state: ActiveWorkoutUiState, exerciseId: Int, reps: Int) -> Long?
) {
    /** "exerciseId:setIndex:analysisId:setType" — a video analysis saved for a set of this workout. */
    fun onLinked(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val analysisId = parts.getOrNull(2)?.toLongOrNull() ?: return
        val type = SetType.fromName(parts.getOrNull(3))
        scope.launch {
            loaded.await()
            // A set keeps one analysis: drop the one it had.
            val old = uiState.value.logOf(exerciseId)?.sets?.getOrNull(setIndex)?.analysisId
            uiState.update { state -> state.withSet(exerciseId, setIndex) { it.copy(analysisId = analysisId, setType = type) } }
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
