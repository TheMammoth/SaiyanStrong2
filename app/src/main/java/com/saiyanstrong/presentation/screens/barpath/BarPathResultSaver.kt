package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.LoggedSet
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisRecord
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.CheckSetPrUseCase
import com.saiyanstrong.domain.usecase.CreateVideoAnalysisSetUseCase
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.DEFAULT_VELOCITY_LOSS_TARGET_PCT
import com.saiyanstrong.domain.util.PrKind
import com.saiyanstrong.domain.util.VelocityLoss
import com.saiyanstrong.domain.util.freeTime
import com.saiyanstrong.util.SetAlertFeedback
import com.saiyanstrong.util.barpath.VideoFrames
import com.saiyanstrong.util.barpath.scaleLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Saves, reopens and deletes a result, and compares it with earlier sets (PR, speed loss, last time). */
internal class BarPathResultSaver(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val resultStore: BarPathResultStore,
    private val trackingRunner: BarPathTrackingRunner,
    private val videoFrames: VideoFrames,
    private val barPathRepository: BarPathRepository,
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val liftStyleRepository: com.saiyanstrong.domain.repository.LiftStyleRepository,
    private val createVideoAnalysisSetUseCase: CreateVideoAnalysisSetUseCase,
    private val checkSetPrUseCase: CheckSetPrUseCase,
    private val setAlertFeedback: SetAlertFeedback,
    private val recordingCache: com.saiyanstrong.util.barpath.RecordingCache,
    private val pendingClips: com.saiyanstrong.domain.repository.PendingClipRepository,
) {
    private val _uiState = session.uiState

    /**
     * Saves the analysis with its set: a saved set (History) directly; a workout set once the workout
     * is saved (the id goes back to the workout screen); a gallery video gets a new "Video analysis"
     * set. One rep is stored per set — the best (highest mean velocity); the reopened result
     * recomputes every rep from the saved track.
     */
    fun onSave() {
        val state = _uiState.value
        if (state.isSaved || state.isReopened || state.isChangingLift) return
        val reps = state.repResults
        val best = reps.maxByOrNull { it.analysis.meanConcentricVelocityMs }?.analysis ?: state.analysis ?: return
        val repCount = reps.size.coerceAtLeast(1)
        _uiState.update { it.copy(isSaved = true) }
        scope.launch {
          try {
            suspend fun createSet(dateMs: Long) = createVideoAnalysisSetUseCase.execute(
                exerciseId = session.exerciseId, weightKg = session.resultsMassKg, reps = repCount,
                setType = state.setType, styleId = session.styleIdFor(repCount), dateMs = dateMs
            )
            val targetSetId: Long? = when {
                session.isLoggedSet -> session.setLogId
                session.isStandalone && !session.isClip -> createSet(System.currentTimeMillis())
                else -> null
            }
            val trimEndUs = if (state.trimEndMs > 0) state.trimEndMs * 1000 else state.videoDurationMs * 1000
            val request = BarPathResultStore.SaveRequest(
                setLogId = targetSetId, exerciseId = session.exerciseId, sourceVideoPath = state.videoPath,
                trimStartUs = state.trimStartUs(), trimEndUs = trimEndUs,
                thumbnailAtUs = (best.metrics?.liftOffMs ?: state.trimStartMs) * 1000,
                samples = state.trackedSamples, reps = listOf(best), confidence = state.confidence,
                metersPerPixel = session.resultsMetersPerPixel, massKg = session.resultsMassKg,
                isPr = state.isPr, isGallery = session.isStandalone,
                velocityLoss = state.velocityLoss,
                rep1MeanVelocityMs = state.repResults.firstOrNull()?.analysis?.meanConcentricVelocityMs,
                createdAtMs = session.filmedMs
            )
            val analysisId = if (!session.isClip) resultStore.save(request) else resultStore.saveWhole(
                request,
                createSet = if (!session.isStandalone) null else ({
                    createSet(freeTime(session.filmedMs ?: System.currentTimeMillis()) { sessionRepository.getSessionIdByDate(it) != null })
                })
            )
            session.savedAnalysisId = analysisId
            if (session.isLoggedSet) sessionRepository.updateSetType(session.setLogId, state.setType)
            recordingCache.delete(state.videoPath) // the trimmed clip is kept
            // The running workout deletes it itself, once its file knows the analysis.
            session.clipFile?.takeIf { !session.isWorkoutSet }?.let { pendingClips.delete(it) }
            val others = if (session.isFromHome) runCatching { pendingClips.clips.first() }.getOrDefault(emptyList()) else emptyList()
            trackingRunner.clear() // set saved — release it so a new session starts clean
            _uiState.update {
                it.copy(
                    saveFinished = others.isEmpty(),
                    nextClip = others.maxByOrNull { clip -> clip.clip.filmedMs }?.let { clip -> NextClip(clip, others.size) },
                    workoutLink = if (session.isWorkoutSet) WorkoutAnalysisLink(session.exerciseId, session.workoutSetIndex, analysisId, it.setType, session.clipFile)
                    else null
                )
            }
          } catch (e: CancellationException) {
            throw e
          } catch (t: Throwable) {
            // Nothing saved — SAVE can be tapped again.
            _uiState.update { it.copy(isSaved = false, liftNotice = if (session.isClip) NOT_SAVED else it.liftNotice) }
          }
        }
    }

    /**
     * RESULTS — DELETE (confirmed on screen). Unsaved: [onDiscard]. Saved
     * (reopened): delete the analysis with its clip, thumbnail and track, then close.
     */
    fun onDeleteAnalysis(onDiscard: () -> Unit) {
        val id = session.savedAnalysisId
        if (id <= 0L) {
            onDiscard()
            return
        }
        scope.launch {
            runCatching { resultStore.delete(id) }
            _uiState.update { it.copy(saveFinished = true) }
        }
    }

    /** Opens a saved result: the kept clip, the saved track, every rep recomputed from it. Without them only the saved numbers. */
    fun openSavedAnalysis(runAnalysis: (AnalysisRequest, List<BarPathSample>) -> Unit, onNumbersShown: () -> Unit) {
        scope.launch {
            val loaded = resultStore.load(session.openAnalysisId)
            val record = loaded?.record
            val mPerPx = record?.metersPerPixel
            if (record != null && loaded.bestRep != null) {
                showNumbers(record, loaded.bestRep)
                onNumbersShown()
                return@launch
            }
            if (record == null || record.videoPath == null || mPerPx == null || loaded.samples.size < 2) {
                _uiState.update {
                    it.copy(
                        step = CaptureStep.ERROR,
                        errorMessage = "This analysis was saved before videos were kept with it, so it can't be opened."
                    )
                }
                return@launch
            }
            val prKind = readRecord(record)
            val (vw, vh) = runCatching { videoFrames.videoDimensions(record.videoPath) }.getOrDefault(0 to 0)
            _uiState.update {
                it.copy(
                    step = CaptureStep.PROCESSING, analysisPhase = AnalysisPhase.FINDING_REPS,
                    videoPath = record.videoPath, videoWidthPx = vw, videoHeightPx = vh,
                    trimStartMs = record.trimStartUs / 1000,
                    trimEndMs = if (record.trimEndUs == Long.MAX_VALUE) 0L else record.trimEndUs / 1000,
                    timeOffsetMs = record.videoStartUs / 1000,
                    isSaved = true, isReopened = true, isPr = record.isPr, prKind = prKind,
                    isInRunningWorkout = record.setLogId == null && !record.isGallery
                )
            }
            runAnalysis(AnalysisRequest(mPerPx, record.massKg ?: 0.0), loaded.samples)
        }
    }

    /** The lift and the set of a saved result; returns which PR it is by today's sets. */
    private suspend fun readRecord(record: VideoAnalysisRecord): PrKind? {
        session.exerciseId = record.exerciseId
        session.openedCreatedAtMs = record.createdAtMs
        session.openedSetId = record.setLogId
        val logged = readOpenedSet()
        if (logged == null || !record.isPr) return null
        return runCatching {
            checkSetPrUseCase.execute(record.exerciseId, logged.set.weightKg, logged.set.reps, setLogId = record.setLogId)
        }.getOrNull()
    }

    /** The video isn't on this phone. */
    private suspend fun showNumbers(record: VideoAnalysisRecord, bestRep: BarPathAnalysis) {
        val prKind = readRecord(record)
        session.resultsMassKg = record.massKg ?: 0.0
        session.resultsMetersPerPixel = record.metersPerPixel ?: 0.0
        _uiState.update {
            it.copy(
                step = CaptureStep.RESULTS, isVideoMissing = true, videoPath = null, analysis = bestRep,
                repResults = listOf(RepResult(1, bestRep, emptyList())), confidence = record.confidence,
                hasWeight = session.resultsMassKg > 0.0, scaleLabel = record.metersPerPixel?.let(::scaleLabel),
                isSaved = true, isReopened = true, isPr = record.isPr, prKind = prKind,
                isInRunningWorkout = record.setLogId == null && !record.isGallery
            )
        }
    }

    /** The set of a reopened result as it is now. */
    suspend fun readOpenedSet(): LoggedSet? {
        val logged = session.openedSetId?.let { sessionRepository.getLoggedSet(it) } ?: return null
        session.knownWeightKg = logged.set.weightKg
        session.knownReps = logged.set.reps
        session.knownStyleId = logged.set.styleId
        session.setNumber = logged.set.setNumber
        session.setCount = logged.setCount
        _uiState.update { it.copy(setType = logged.set.setType) }
        return logged
    }

    /** PR check for the set this analysis belongs to (gallery: the set it will create). */
    fun refreshPr() {
        scope.launch { checkPr() }
    }

    suspend fun checkPr() {
        val state = _uiState.value
        val weightKg = session.resultsMassKg
        val reps = if (session.isStandalone) state.repResults.size.coerceAtLeast(1) else session.knownReps
        if (weightKg <= 0.0 || reps <= 0) return
        val kind = if (state.setType == SetType.WARMUP) null else runCatching {
            checkSetPrUseCase.execute(
                session.exerciseId, weightKg, reps, setLogId = session.setLogId.takeIf { session.isLoggedSet },
                workoutSetIndex = session.workoutSetIndex.takeIf { session.isWorkoutSet }
            )
        }.getOrNull()
        _uiState.update { it.copy(isPr = kind != null, prKind = kind) }
    }

    /** Speed loss for the set; the first time a fresh result passes the lift's target: vibrate, tone,
     * banner. A reopened or corrected ([quiet]) result shows the number without alerting again. */
    suspend fun applyVelocityLoss(means: List<Double>, quiet: Boolean) {
        val loss = VelocityLoss.of(means)
        val target = runCatching { userRepository.getVelocityLossTargetPct(session.exerciseId).first() }
            .getOrDefault(DEFAULT_VELOCITY_LOSS_TARGET_PCT)
        val red = _uiState.value.confidence?.level == ConfidenceLevel.RED
        val alert = !red && !quiet && !_uiState.value.isReopened && VelocityLoss.passedTarget(loss, target)
        _uiState.update { it.copy(velocityLoss = loss, velocityLossTargetPct = target, velocityLossAlert = alert) }
        if (alert) setAlertFeedback.alert()
    }

    fun refreshChangeVsLastTime(rep1Ms: Double) {
        val mass = session.resultsMassKg
        if (mass <= 0.0 || session.exerciseId <= 0) return
        scope.launch {
            val reopened = _uiState.value.isReopened
            val repCount = _uiState.value.repResults.size.coerceAtLeast(1)
            val previous = runCatching {
                // Only sets done the same way; lifts without styles compare all sets.
                val styles = liftStyleRepository.getAll().first()[session.exerciseId].orEmpty()
                val styleIds = if (styles.isEmpty()) null else LiftStyle.sameSetupIds(styles, session.styleIdFor(repCount))
                barPathRepository.getPreviousSameWeight(
                    session.exerciseId, mass, excludeId = session.savedAnalysisId,
                    beforeMs = if (reopened) session.openedCreatedAtMs else session.filmedMs ?: System.currentTimeMillis(),
                    styleIds = styleIds
                )
            }.getOrNull() ?: return@launch
            val date = SimpleDateFormat("d MMM", Locale.US).format(Date(previous.createdAtMs))
            val delta = rep1Ms - previous.rep1MeanVelocityMs
            val text = (if (abs(delta) < 0.005) "±0.00" else (if (delta > 0) "+" else "−") + "%.2f".format(Locale.US, abs(delta))) + " m/s vs $date"
            _uiState.update { it.copy(changeVsLastTime = text) }
        }
    }

    fun onDismissVelocityLossAlert() {
        _uiState.update { it.copy(velocityLossAlert = false) }
    }

    /** DETAILS: target speed loss for this lift, 5–50% in 5% steps. */
    fun onChangeVelocityLossTarget(deltaPct: Int) {
        val target = (_uiState.value.velocityLossTargetPct + deltaPct).coerceIn(5, 50)
        _uiState.update { it.copy(velocityLossTargetPct = target) }
        if (session.exerciseId > 0) scope.launch { userRepository.setVelocityLossTargetPct(session.exerciseId, target) }
    }
}

private const val NOT_SAVED = "This couldn't be saved. Is the phone full? Nothing was changed, and your video is still there."
