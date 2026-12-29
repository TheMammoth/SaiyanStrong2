package com.zudon.app.presentation.screens.exercises

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.repository.ExerciseDrawingRepository
import com.zudon.app.domain.util.MotionSizes
import com.zudon.app.presentation.components.MotionScene
import com.zudon.app.presentation.components.readFrameSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The moving picture of the open exercise. */
@HiltViewModel
class ExerciseMotionViewModel @Inject constructor(savedStateHandle: SavedStateHandle, private val repository: ExerciseDrawingRepository) : ViewModel() {
    private val exerciseId: Int = checkNotNull(savedStateHandle["exerciseId"])

    /** Null = still loading, or something is missing or broken. 9 to 14 MB, so it's let go soon after the page closes. */
    val scene: StateFlow<MotionScene?> = flow { emit(load()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), null)

    private suspend fun load(): MotionScene? {
        val name = repository.get()?.exercises?.get(exerciseId) ?: return null
        val motions = repository.getMotions() ?: return null
        val motion = motions.motions[name]?.takeIf { it.frames > 0 && motions.columns > 0 } ?: return null
        val file = repository.getMotionPicture(name) ?: return null
        // Broken or no memory left = no picture, and the still one stays.
        if (motions.size != MotionSizes.VIEW.toInt()) return null
        return readFrameSheet(file, motions.columns, motions.size, motion.frames)?.let { MotionScene(motion, it) }
    }
}
