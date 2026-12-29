package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.usecase.GetBodyFilmUseCase
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.presentation.screens.workout.kgText
import com.zudon.app.util.barpath.PlateFrameReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pull-ups, chin-ups and dips: from the picture with straight arms to the taps on it. What [BarPathPlatePicker] is for a plate. */
internal class BodyPointPicker(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val reader: PlateFrameReader,
    private val getBodyFilm: GetBodyFilmUseCase,
) {
    private val _uiState = session.uiState
    private var job: Job? = null

    suspend fun kindOf(exerciseId: Int): FilmKind = try {
        getBodyFilm.kindOf(exerciseId)
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        FilmKind.PLATE
    }

    /** How the lift on screen is filmed, and what is known about his body. */
    suspend fun load() {
        val exerciseId = session.exerciseId
        val kind = kindOf(exerciseId)
        val arm = if (kind.isBody) getBodyFilm.arm() else null
        val styles = if (kind.isBody) getBodyFilm.stylesOf(exerciseId) else emptyList()
        val bodyweight = if (kind.isBody && session.isStandalone) getBodyFilm.lastBodyweightKg()?.takeIf { it > 0 }?.kgText() else null
        if (exerciseId != session.exerciseId) return // another one was picked meanwhile
        _uiState.update {
            val filledIn = bodyweight.takeIf { _ -> it.weightKgInput.isBlank() }
            it.copy(
                filmKind = kind, weightKgInput = filledIn ?: it.weightKgInput,
                bodyCheck = it.bodyCheck.with(arm).copy(styles = styles, filledInKg = filledIn ?: it.bodyCheck.filledInKg)
            )
        }
    }

    /** PLAYER: he paused at [pausedAtMs] with straight arms. */
    fun onUsePicture(pausedAtMs: Long) {
        val state = _uiState.value
        val videoPath = state.videoPath ?: return
        if (state.isReadingPicture) return
        val atMs = pausedAtMs.coerceIn(state.trimStartMs, if (state.trimEndMs > 0) state.trimEndMs else Long.MAX_VALUE)
        _uiState.update { it.copy(isReadingPicture = true, errorMessage = null) }
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            val taps = try {
                // The time of the frame the follower will read, so both work on the same one.
                val frameMs = reader.tapped(videoPath, atMs, state.trimStartMs).timestampMs
                reader.pictures(videoPath, listOf(frameMs)) { _, image -> image }.firstOrNull()?.let { BodyTaps(it, frameMs, state.phoneLeanAt(frameMs)) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                null
            }
            // Reading can't be stopped halfway: after [reset] the picture is thrown away here.
            _uiState.update {
                when {
                    !it.isReadingPicture || it.videoPath != videoPath -> it
                    taps == null -> it.copy(isReadingPicture = false, errorMessage = "Couldn't read that picture. Try another one.")
                    else -> it.copy(isReadingPicture = false, step = CaptureStep.TAPS, bodyTaps = taps)
                }
            }
        }
    }

    /** TAPS: a new point, or number [index] was dragged there (video px). */
    fun onPoint(index: Int?, point: BodyPoint) = _uiState.update { state ->
        val taps = state.bodyTaps?.takeIf { state.step == CaptureStep.TAPS } ?: return@update state
        val kind = state.filmKind ?: return@update state
        val points = when {
            index != null && index in taps.points.indices -> taps.points.toMutableList().also { it[index] = point }
            index == null && taps.points.size < BodyScale.pointCount(kind) -> taps.points + point
            else -> return@update state
        }
        val refusal = BodyScale.refusal(points, state.videoWidthPx, state.videoHeightPx, state.bodyCheck.known?.body?.armCm)
        if (refusal != null) state.copy(errorMessage = refusal.text)
        else state.copy(errorMessage = null, bodyTaps = taps.copy(points = points))
    }

    /** The last point goes away; before the first one it's back to the video. */
    fun onUndo() = _uiState.update { state ->
        val taps = state.bodyTaps ?: return@update state
        if (taps.points.isEmpty()) state.copy(step = CaptureStep.PLAYER, bodyTaps = null, errorMessage = null)
        else state.copy(bodyTaps = taps.copy(points = taps.points.dropLast(1)), errorMessage = null)
    }

    /** Forgets the picture and its taps (back to the video, another video, another range). */
    fun reset() {
        job?.cancel()
        _uiState.update { it.copy(isReadingPicture = false, bodyTaps = null) }
    }
}
