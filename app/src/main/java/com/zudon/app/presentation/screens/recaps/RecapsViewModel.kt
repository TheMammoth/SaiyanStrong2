package com.zudon.app.presentation.screens.recaps

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.MilestoneStatus
import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.GetOpeningUseCase
import com.zudon.app.domain.usecase.GetRecapsUseCase
import com.zudon.app.domain.usecase.RecapSummary
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoContent
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoRunner
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoState
import com.zudon.app.util.SessionShareImageSaver
import com.zudon.app.util.VideoGallerySaver
import android.graphics.Bitmap
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class RecapsUiState(
    val weekly: List<RecapSummary> = emptyList(),
    val monthly: List<RecapSummary> = emptyList(),
    val milestones: List<MilestoneStatus> = emptyList(),
    val loading: Boolean = true,
)

@HiltViewModel
class RecapsViewModel @Inject constructor(
    private val getRecapsUseCase: GetRecapsUseCase,
    private val userRepository: UserRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(RecapsUiState())
    val uiState: StateFlow<RecapsUiState> = _uiState.asStateFlow()

    val notificationsOn: StateFlow<Boolean> = userRepository.getRecapNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    init {
        viewModelScope.launch {
            val weekly = runCatching { getRecapsUseCase.summaries(RecapKind.WEEK) }.getOrDefault(emptyList())
            val monthly = runCatching { getRecapsUseCase.summaries(RecapKind.MONTH) }.getOrDefault(emptyList())
            val milestones = runCatching { getRecapsUseCase.milestones() }.getOrDefault(emptyList())
            _uiState.value = RecapsUiState(weekly, monthly, milestones, loading = false)
        }
    }
}

@HiltViewModel
class RecapViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getRecapsUseCase: GetRecapsUseCase,
    private val getOpeningUseCase: GetOpeningUseCase,
    private val shareImageSaver: SessionShareImageSaver,
    private val videoRunner: OpeningVideoRunner,
    private val gallerySaver: VideoGallerySaver,
) : ViewModel() {
    private val kind = RecapKind.entries.firstOrNull { it.name == savedStateHandle.get<String>("kind") } ?: RecapKind.WEEK
    private val startMs: Long = savedStateHandle.get<Long>("startMs") ?: 0L

    private val _recap = MutableStateFlow<Recap?>(null)
    val recap: StateFlow<Recap?> = _recap.asStateFlow()
    private val _missing = MutableStateFlow(false)
    val missing: StateFlow<Boolean> = _missing.asStateFlow()

    private val videoContent = MutableStateFlow<OpeningVideoContent?>(null)
    private val save = MutableStateFlow<GallerySave>(GallerySave.NotYet)
    /** null = this period has no opening, so there's no video of it. */
    val video: StateFlow<RecapVideo?> = combine(videoContent, videoRunner.state, save, ::recapVideo)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val opening = async { runCatching { getOpeningUseCase.execute(kind, startMs) }.getOrNull() }
            val r = runCatching { getRecapsUseCase.recap(kind, startMs) }.getOrNull()
            // Before the page is there, so "Share recap" knows if it has to ask.
            videoContent.value = videoContentOf(r, opening.await())
            videoRunner.forgetIfGone()
            _recap.value = r
            _missing.value = r == null
        }
    }

    fun onShare(bitmap: Bitmap) {
        viewModelScope.launch { runCatching { shareImageSaver.share(bitmap, "zudon-recap.png") } }
    }

    fun onOpenShare() = videoRunner.forgetIfGone()

    /** [card] = the share picture for the end of the video; null = it couldn't be drawn. */
    fun onMakeVideo(card: Bitmap?) {
        save.value = GallerySave.NotYet
        videoRunner.start(videoContent.value ?: return, card)
    }

    fun onCancelVideo() = videoRunner.cancel()

    fun onShareVideo() {
        videoFile()?.let { file -> runCatching { shareImageSaver.shareFile(file, "video/mp4", "Share your recap") } }
    }

    fun onSaveVideo() {
        if (!VideoGallerySaver.isSupported || save.value is GallerySave.Saving) return
        val file = videoFile() ?: return
        save.value = GallerySave.Saving
        viewModelScope.launch {
            save.value = try {
                GallerySave.Saved(gallerySaver.save(file).toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                GallerySave.Failed
            }
        }
    }

    /** The finished video of this recap; null when it's gone, and then the sheet offers to make it again. */
    private fun videoFile(): File? {
        videoRunner.forgetIfGone()
        return videoRunner.state.value?.takeIf { it.content == videoContent.value }?.let { (it.step as? OpeningVideoState.Step.Done)?.file }
    }
}
