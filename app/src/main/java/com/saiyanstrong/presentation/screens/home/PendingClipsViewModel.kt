package com.saiyanstrong.presentation.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.PendingClip
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.PendingClipRepository
import com.saiyanstrong.domain.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A video in the list on Home. [set] null = its set is gone. */
data class ClipRow(val clip: PendingClip, val exerciseName: String?, val set: SetLog?, val sizeBytes: Long)

/** The videos of finished workouts that aren't analysed yet. Those of a running workout are still in its file. */
@HiltViewModel
class PendingClipsViewModel @Inject constructor(
    private val pendingClipRepository: PendingClipRepository,
    sessionRepository: SessionRepository,
    exerciseRepository: ExerciseRepository
) : ViewModel() {

    /** Newest first. */
    val rows: StateFlow<List<ClipRow>> = combine(
        pendingClipRepository.clips, sessionRepository.getAllSessions(), exerciseRepository.getAllExercises()
    ) { clips, sessions, exercises ->
        val names = exercises.associate { it.id to it.name }
        val sets = if (clips.isEmpty()) emptyMap() else sessions.flatMap { it.exerciseLogs }.flatMap { it.sets }.associateBy { it.id }
        clips.sortedByDescending { it.clip.filmedMs }
            .map { ClipRow(it, names[it.exerciseId], sets[it.setLogId], pendingClipRepository.sizeBytes(it.clip.fileName)) }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** "Keep them": the app asks again in 14 days. */
    fun onKeep(clips: List<PendingClip>) {
        viewModelScope.launch { pendingClipRepository.askLater(clips.map { it.clip.fileName }, System.currentTimeMillis()) }
    }

    /** The user said yes. */
    fun onDelete(clips: List<PendingClip>) {
        viewModelScope.launch { clips.forEach { pendingClipRepository.delete(it.clip.fileName) } }
    }
}
