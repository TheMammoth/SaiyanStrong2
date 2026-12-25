package com.saiyanstrong.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.usecase.LoadRunningWorkoutUseCase
import com.saiyanstrong.presentation.screens.barpath.BarPathResultStore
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
    private val barPathResultStore: BarPathResultStore
) : ViewModel() {

    val running: StateFlow<WorkoutDraft?> = flow {
        loadRunningWorkoutUseCase.execute()
        emitAll(workoutDraftRepository.running)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    suspend fun find(): WorkoutDraft? = loadRunningWorkoutUseCase.execute()

    /** Only after the user said yes: the workout and its videos are gone. */
    suspend fun throwAway(draft: WorkoutDraft) {
        workoutDraftRepository.delete(draft.startedMs)
        draft.analysisIds.forEach { barPathResultStore.delete(it) }
    }
}
