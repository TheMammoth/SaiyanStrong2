package com.zudon.app.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.WorkoutDraft
import com.zudon.app.domain.repository.PendingClipRepository
import com.zudon.app.domain.repository.WorkoutDraftRepository
import com.zudon.app.domain.usecase.LoadRunningWorkoutUseCase
import com.zudon.app.presentation.screens.barpath.BarPathResultStore
import com.zudon.app.util.rest.RestState
import com.zudon.app.util.rest.RestTimerController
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

    val rest: StateFlow<RestState> = restTimer.state
    val restSeconds: StateFlow<Int?> = restTimer.seconds

    suspend fun find(): WorkoutDraft? = loadRunningWorkoutUseCase.execute()

    /** Only after the user said yes: the workout and its videos are gone. */
    suspend fun throwAway(draft: WorkoutDraft) {
        restTimer.stop()
        workoutDraftRepository.delete(draft.startedMs)
        draft.analysisIds.forEach { barPathResultStore.delete(it) }
        draft.clips.forEach { pendingClips.delete(it.fileName) }
    }
}
