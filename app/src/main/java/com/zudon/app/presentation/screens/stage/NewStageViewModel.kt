package com.zudon.app.presentation.screens.stage

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.util.DropPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred

/** The hit of a new level comes once: remembered in the saved state, so not again after turning the phone or a restart. */
@HiltViewModel
class NewStageViewModel @Inject constructor(private val savedStateHandle: SavedStateHandle, private val dropPlayer: DropPlayer) : ViewModel() {
    private val landed = CompletableDeferred<Unit>()

    val isHitDone: Boolean get() = savedStateHandle[HIT_DONE] ?: false

    /** Gets the sound ready; it plays at [onLanded]. */
    fun onOpen(stage: ZudonStage) {
        if (isHitDone) return
        savedStateHandle[HIT_DONE] = true
        dropPlayer.playLevel(stage) { landed.await() }
    }

    /** Safe to call again. */
    fun onLanded() {
        landed.complete(Unit)
    }

    fun onLeave() = dropPlayer.fadeOut()

    private companion object {
        const val HIT_DONE = "hit_done"
    }
}
