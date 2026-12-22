package com.saiyanstrong.presentation.screens.barpath

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.usecase.AnalyzeVideoSetUseCase
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import com.saiyanstrong.util.WeightFormatter
import com.saiyanstrong.util.barpath.BarPathFrameTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Hands the result screen's clip (saved or not) to the Duo screen as clip A. */
@Singleton
class DuoSource @Inject constructor() {
    @Volatile var current: DuoClip? = null
}

/** Loads a saved analysis as a [DuoClip]: kept clip + track, reps recomputed like a reopened result. */
class DuoClipLoader @Inject constructor(
    private val resultStore: BarPathResultStore,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    private val frameTracker: BarPathFrameTracker,
    private val exerciseRepository: ExerciseRepository,
) {
    suspend fun load(id: Long): DuoClip? = withContext(Dispatchers.Default) {
        val loaded = resultStore.load(id) ?: return@withContext null
        val record = loaded.record
        val path = record.videoPath ?: return@withContext null
        val mPerPx = record.metersPerPixel ?: return@withContext null
        if (loaded.samples.size < 2) return@withContext null
        val mass = record.massKg ?: 0.0
        val samples = runCatching { analyzeVideoSetUseCase.cleanTrack(loaded.samples, mPerPx) }.getOrDefault(loaded.samples)
        val reps = runCatching {
            analyzeVideoSetUseCase.execute(samples, metersPerPixel = mPerPx, massKg = mass).mapNotNull { it.analysis.metrics }
        }.getOrNull().orEmpty()
        if (reps.isEmpty()) return@withContext null
        val (w, h) = runCatching { frameTracker.videoDimensions(path) }.getOrDefault(0 to 0)
        val lift = runCatching { exerciseRepository.getExerciseById(record.exerciseId).firstOrNull()?.name }.getOrNull() ?: "Lift"
        val date = record.createdAtMs.takeIf { it > 0 }?.let { SimpleDateFormat("d MMM", Locale.US).format(Date(it)) }
        val label = listOfNotNull(lift, mass.takeIf { it > 0 }?.let { WeightFormatter.format(it) }, date).joinToString(" · ")
        DuoClip(
            label = label, videoPath = path, timeOffsetMs = record.videoStartUs / 1000, widthPx = w, heightPx = h,
            samples = samples, reps = reps, metersPerPixel = mPerPx,
            level = MeasurementConfidenceCalculator.compute(samples, reps, w, h).level
        )
    }
}

/** [index] when valid, else (e.g. -1) the rep with the highest mean velocity — the one a set stores. */
internal fun repIndexOrBest(index: Int, clip: DuoClip): Int =
    if (index in clip.reps.indices) index
    else clip.reps.indices.maxByOrNull { clip.reps[it].meanConcentricVelocityMs } ?: 0

data class DuoUiState(
    val a: DuoClip? = null,
    val b: DuoClip? = null,
    val repA: Int = 0,
    val repB: Int = 0,
    val error: String? = null,
)

/**
 * Duo mode: clip A is the result screen's clip ([DuoSource]); clip B is a saved analysis
 * (`analysisB`) or the same clip again (`analysisB` = -1, rep vs rep of one set).
 */
@HiltViewModel
class DuoCompareViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    source: DuoSource,
    private val loader: DuoClipLoader,
) : ViewModel() {
    private val analysisB: Long = savedStateHandle.get<Long>("analysisB") ?: -1L
    private val _uiState = MutableStateFlow(
        DuoUiState(repA = savedStateHandle.get<Int>("repA") ?: 0, repB = savedStateHandle.get<Int>("repB") ?: 0)
    )
    val uiState: StateFlow<DuoUiState> = _uiState.asStateFlow()

    init {
        val a = source.current
        if (a == null) {
            _uiState.value = _uiState.value.copy(error = "Open the result again to compare.")
        } else viewModelScope.launch {
            val b = if (analysisB <= 0L) a else loader.load(analysisB)
            _uiState.value = if (b == null) {
                _uiState.value.copy(a = a, error = "That analysis can't be opened (it was saved before videos were kept).")
            } else {
                _uiState.value.copy(
                    a = a, b = b,
                    repA = repIndexOrBest(_uiState.value.repA, a),
                    repB = repIndexOrBest(_uiState.value.repB, b)
                )
            }
        }
    }
}
