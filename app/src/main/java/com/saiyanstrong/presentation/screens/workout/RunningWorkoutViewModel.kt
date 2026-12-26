package com.saiyanstrong.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.repository.PendingClipRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.usecase.LoadRunningWorkoutUseCase
import com.saiyanstrong.presentation.screens.barpath.BarPathResultStore
import com.saiyanstrong.util.rest.RestTimerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** The unfinished workout, for the screens outside it. */
@HiltViewModel
class RunningWorkoutViewModel @Inject constructor(
    private val loadRunningWorkoutUseCase: LoadRunningWorkoutUseCase,
    private val workoutDraftRepository: WorkoutDraftRepository,
    private val barPathResultStore: BarPathResultStore,
    private val pendingClips: PendingClipRepository,
    private val restTimer: RestTimerController
) : ViewModel() {

    val running: StateFlow<WorkoutDraft?> = flow {
        // The app was closed during a rest: the timer goes on with the start of the app.
        restTimer.resume(loadRunningWorkoutUseCase.execute()?.rest)
        emitAll(workoutDraftRepository.running)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    suspend fun find(): WorkoutDraft? = loadRunningWorkoutUseCase.execute()

    /** Only after the user said yes: the workout and its videos are gone. */
    suspend fun throwAway(draft: WorkoutDraft) {
        restTimer.stop()
        workoutDraftRepository.delete(draft.startedMs)
        draft.analysisIds.forEach { barPathResultStore.delete(it) }
        draft.clips.forEach { pendingClips.delete(it.fileName) }
    }
}
