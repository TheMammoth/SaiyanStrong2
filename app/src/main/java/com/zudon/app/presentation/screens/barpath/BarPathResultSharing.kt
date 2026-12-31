package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.CoachSummaryRequest
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import com.zudon.app.domain.usecase.GetCoachSummaryUseCase
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.isPowerWeight
import com.zudon.app.util.SessionShareImageSaver
import com.zudon.app.util.barpath.metersPerPixel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Takes a result out of the screen: problem report, CSV, rep card, Coach summary and Duo mode. */
internal class BarPathResultSharing(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    private val trackingReportBuilder: com.zudon.app.util.barpath.TrackingReportBuilder,
    private val sessionShareImageSaver: SessionShareImageSaver,
    private val exerciseRepository: ExerciseRepository,
    private val barPathRepository: BarPathRepository,
    private val getCoachSummaryUseCase: GetCoachSummaryUseCase,
    private val duoSource: DuoSource,
) {
    private val _uiState = session.uiState

    /** RESULTS (debug builds) — shares every tracked frame as a CSV file. */
    /**
     * "Report a tracking problem": zip of frames.csv, analysis.json (settings, tap point, scale,
     * confidence, metrics), device.txt and — only when [includeClip] — the trimmed clip; then the
     * share sheet. Nothing leaves the phone unless the user sends it.
     */
    fun onReportProblem(includeClip: Boolean) {
        val st = _uiState.value
        val mPerPx = session.resultsMetersPerPixel
        if (st.trackedSamples.isEmpty() || mPerPx <= 0.0 || st.isBuildingReport) return
        _uiState.update { it.copy(isBuildingReport = true) }
        scope.launch(Dispatchers.Default) {
            runCatching {
                val csv = analyzeVideoSetUseCase.frameCsv(st.trackedSamples, mPerPx)
                val clip = st.videoPath?.takeIf { includeClip }?.let { path ->
                    val endMs = if (st.trimEndMs > 0) st.trimEndMs else st.videoDurationMs
                    com.zudon.app.util.barpath.TrackingReportBuilder.Clip(
                        sourcePath = path, startUs = st.trimStartMs * 1000, endUs = endMs * 1000,
                        alreadyTrimmed = st.isReopened
                    )
                }
                val zip = trackingReportBuilder.build(csv, reportJson(st, mPerPx), clip)
                sessionShareImageSaver.shareFile(zip, "application/zip", "ZUDON tracking report")
            }.onFailure { if (it is CancellationException) throw it }
            _uiState.update { it.copy(isBuildingReport = false) }
        }
    }

    private fun reportJson(st: BarPathCaptureUiState, mPerPx: Double): String {
        val obj = kotlinx.serialization.json.buildJsonObject {
            put("exerciseId", kotlinx.serialization.json.JsonPrimitive(session.exerciseId))
            put("trimStartMs", kotlinx.serialization.json.JsonPrimitive(st.trimStartMs))
            put("trimEndMs", kotlinx.serialization.json.JsonPrimitive(st.trimEndMs))
            put("videoWidthPx", kotlinx.serialization.json.JsonPrimitive(st.videoWidthPx))
            put("videoHeightPx", kotlinx.serialization.json.JsonPrimitive(st.videoHeightPx))
            st.recordedWith?.let { put("camera", kotlinx.serialization.json.JsonPrimitive(it.details())) }
            averageFps(st.trackedSamples)?.let { put("videoFps", kotlinx.serialization.json.JsonPrimitive(it)) }
            st.currentMarks.firstOrNull()?.let { m ->
                put("tap", kotlinx.serialization.json.buildJsonObject {
                    put("xPx", kotlinx.serialization.json.JsonPrimitive(m.tap.xPx))
                    put("yPx", kotlinx.serialization.json.JsonPrimitive(m.tap.yPx))
                    put("atMs", kotlinx.serialization.json.JsonPrimitive(m.atMs))
                })
            }
            st.plateCheck?.let { check ->
                put("plateSeenAllRound", kotlinx.serialization.json.JsonPrimitive(check.plate.seenAllRound))
                put("plateSideCovered", kotlinx.serialization.json.JsonPrimitive(check.plate.sideCovered))
                put("biggestPlateMoves", kotlinx.serialization.json.JsonPrimitive(check.line.slope))
                check.warning?.let { put("plateWarning", kotlinx.serialization.json.JsonPrimitive(it.name)) }
                check.plate.stack?.let { stack ->
                    put("plateStack", kotlinx.serialization.json.buildJsonObject {
                        put("halfWidthPx", kotlinx.serialization.json.JsonPrimitive(stack.a))
                        put("halfHeightPx", kotlinx.serialization.json.JsonPrimitive(stack.b))
                        put("lengthPx", kotlinx.serialization.json.JsonPrimitive(stack.length))
                        put("rotationDeg", kotlinx.serialization.json.JsonPrimitive(Math.toDegrees(stack.rotation)))
                    })
                }
                val c = check.selection
                put("plateOutline", kotlinx.serialization.json.buildJsonObject {
                    put("centerXPx", kotlinx.serialization.json.JsonPrimitive(c.centerXVideo))
                    put("centerYPx", kotlinx.serialization.json.JsonPrimitive(c.centerYVideo))
                    put("widthPx", kotlinx.serialization.json.JsonPrimitive(c.diameterVideo))
                    put("heightPx", kotlinx.serialization.json.JsonPrimitive(c.heightVideo))
                    put("rotationDeg", kotlinx.serialization.json.JsonPrimitive(c.rotationDeg))
                })
            }
            st.trackedSamples.mapNotNull { it.edgeScore }.sorted().takeIf { it.isNotEmpty() }?.let { scores ->
                put("followedBy", kotlinx.serialization.json.JsonPrimitive(if (st.trackedSamples.any { it.byEdge }) "edge" else "pattern"))
                put("usualEdgeScore", kotlinx.serialization.json.JsonPrimitive(scores[scores.size / 2]))
            }
            if (st.msPerFrame.isNotEmpty()) {
                put("msPerFrame", kotlinx.serialization.json.buildJsonObject {
                    st.msPerFrame.forEach { (stage, ms) -> put(stage, kotlinx.serialization.json.JsonPrimitive(ms)) }
                })
            }
            put("metersPerPixel", kotlinx.serialization.json.JsonPrimitive(mPerPx))
            val ruler = st.trackedSamples.firstOrNull()?.ruler
            if (ruler == null) put("plateDiameterCm", kotlinx.serialization.json.JsonPrimitive(st.plateDiameterCm))
            else {
                put("lift", kotlinx.serialization.json.JsonPrimitive(st.liftName))
                put("armCm", kotlinx.serialization.json.JsonPrimitive(ruler.armCm))
                put("powerKg", kotlinx.serialization.json.JsonPrimitive(ruler.powerKg))
                // A saved result has no taps any more.
                st.bodyTaps?.let { taps ->
                    put("pictureAtMs", kotlinx.serialization.json.JsonPrimitive(taps.atMs))
                    val kind = st.filmKind ?: FilmKind.PULL_UP
                    put("armTo", kotlinx.serialization.json.JsonPrimitive(if (kind == FilmKind.DIP) "wrist" else "bar"))
                    put("bodyPoints", kotlinx.serialization.json.buildJsonArray {
                        taps.points.forEachIndexed { index, point ->
                            add(kotlinx.serialization.json.buildJsonObject {
                                put("point", kotlinx.serialization.json.JsonPrimitive(BodyWords.pointName(index, kind)))
                                put("xPx", kotlinx.serialization.json.JsonPrimitive(point.xPx))
                                put("yPx", kotlinx.serialization.json.JsonPrimitive(point.yPx))
                            })
                        }
                    })
                }
            }
            put("weightKg", kotlinx.serialization.json.JsonPrimitive(session.resultsMassKg))
            put("lifterFacesRight", kotlinx.serialization.json.JsonPrimitive(st.lifterFacesRight))
            st.confidence?.let { c ->
                put("confidence", kotlinx.serialization.json.buildJsonObject {
                    put("level", kotlinx.serialization.json.JsonPrimitive(c.level.name))
                    c.tiltDeg?.let { put("cameraAngleDeg", kotlinx.serialization.json.JsonPrimitive(it)) }
                    c.phoneLean?.let {
                        put("phoneSidewaysDeg", kotlinx.serialization.json.JsonPrimitive(it.sidewaysDeg))
                        put("phoneUpDownDeg", kotlinx.serialization.json.JsonPrimitive(it.upDownDeg))
                    }
                    put("camShiftPct", kotlinx.serialization.json.JsonPrimitive(c.camShiftPct))
                    put("rejectedFrac", kotlinx.serialization.json.JsonPrimitive(c.rejectedFrac))
                    put("medianInliers", kotlinx.serialization.json.JsonPrimitive(c.medianInliers))
                    put("waysDiffer", kotlinx.serialization.json.JsonPrimitive(c.waysDiffer))
                })
            }
            put("reps", kotlinx.serialization.json.buildJsonArray {
                st.repResults.forEach { r ->
                    val m = r.analysis.metrics
                    add(kotlinx.serialization.json.buildJsonObject {
                        put("index", kotlinx.serialization.json.JsonPrimitive(r.index))
                        put("meanVelocityMs", kotlinx.serialization.json.JsonPrimitive(r.analysis.meanConcentricVelocityMs))
                        put("peakVelocityMs", kotlinx.serialization.json.JsonPrimitive(r.analysis.peakVelocityMs))
                        put("romCm", kotlinx.serialization.json.JsonPrimitive(r.analysis.rangeOfMotionCm))
                        if (m != null) {
                            put("liftOffMs", kotlinx.serialization.json.JsonPrimitive(m.liftOffMs))
                            put("concentricEndMs", kotlinx.serialization.json.JsonPrimitive(m.concentricEndMs))
                            put("peakVelocityHeightCm", kotlinx.serialization.json.JsonPrimitive(m.peakVelocity.heightCm))
                            m.stickingPoint?.let { put("stickingHeightCm", kotlinx.serialization.json.JsonPrimitive(it.heightCm)) }
                            put("driftMinCm", kotlinx.serialization.json.JsonPrimitive(m.driftMinCm))
                            put("driftMaxCm", kotlinx.serialization.json.JsonPrimitive(m.driftMaxCm))
                            m.eccentricDurationMs?.let { put("eccentricDurationMs", kotlinx.serialization.json.JsonPrimitive(it)) }
                        }
                    })
                }
            })
            st.velocityLoss?.let { put("velocityLoss", kotlinx.serialization.json.JsonPrimitive(it)) }
        }
        return kotlinx.serialization.json.Json { prettyPrint = true }.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), obj)
    }

    fun onExportCsv() {
        val samples = _uiState.value.trackedSamples
        val mPerPx = session.resultsMetersPerPixel
        if (samples.isEmpty() || mPerPx <= 0.0) return
        scope.launch(Dispatchers.Default) {
            runCatching {
                val csv = analyzeVideoSetUseCase.frameCsv(samples, mPerPx)
                sessionShareImageSaver.shareText(csv, "zudon-track.csv", "text/csv")
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        }
    }

    /**
     * RESULTS — the rep whose details are on screen. Coach tier only: fetches (or reads from the Room
     * cache) a short coaching summary for it. Any failure just leaves the card hidden.
     */
    fun onCoachSummaryNeeded(repIndex: Int) {
        val state = _uiState.value
        // No coaching read-out on numbers we don't trust.
        if (state.confidence?.level == ConfidenceLevel.RED) return
        if (!session.coachSummaryRequested.add(repIndex)) return
        val metrics = state.repResults.firstOrNull { it.index == repIndex }?.analysis?.metrics
            ?: state.analysis?.metrics?.takeIf { state.repResults.isEmpty() }
            ?: return
        val facesRight = state.lifterFacesRight
        val pickedRpe = state.rpe
        _uiState.update { it.copy(coachSummaryLoading = true) }
        scope.launch {
            val summary = runCatching {
                val lift = exerciseRepository.getExerciseById(session.exerciseId).firstOrNull()?.name ?: return@launch
                val rpe = if (session.isStandalone) pickedRpe else session.knownRpe
                getCoachSummaryUseCase.execute(
                    CoachSummaryRequest(lift, session.resultsMassKg, rpe, facesRight, metrics)
                )
            }.getOrNull()
            if (summary == null) {
                session.coachSummaryRequested.remove(repIndex) // the button can be tapped again
                _uiState.update { it.copy(coachSummaryLoading = false) }
                return@launch
            }
            _uiState.update {
                // Drop a late answer for a facing the user has since flipped away from.
                if (it.lifterFacesRight != facesRight) it.copy(coachSummaryLoading = false)
                else it.copy(coachSummaries = it.coachSummaries + (repIndex to summary), coachSummaryLoading = false)
            }
        }
    }

    /** Puts the card of the rep chosen in Details in the state ([selectedIndex] null = the best one). The screen lays it out and gives the picture to [onRepCardMade]. */
    fun onShareRep(selectedIndex: Int?) {
        val state = _uiState.value
        if (state.repCard != null) return // the picture is being made
        val rep = shownRep(state.repResults, selectedIndex) ?: return
        val analysis = rep.analysis
        val frames = rep.trackedFrames
        if (frames.isEmpty()) return
        val weightKg = if (session.isStandalone) state.weightKgInput.toDoubleOrNull() ?: 0.0 else session.knownWeightKg
        scope.launch(Dispatchers.Default) {
            val exerciseName = runCatching {
                exerciseRepository.getExerciseById(session.exerciseId).firstOrNull()?.name
            }.getOrNull() ?: ""
            val metrics = analysis.metrics
            val tutSeconds = metrics?.let { (it.concentricEndMs - it.liftOffMs) / 1000.0 }
                ?: ((frames.last().timestampMs - frames.first().timestampMs) / 1000.0)
            // A saved video keeps its own date.
            val savedMs = session.openedCreatedAtMs.takeIf { state.isReopened && it != Long.MAX_VALUE }
            _uiState.update {
                it.copy(repCard = RepCardData(
                    frames = frames,
                    exerciseName = exerciseName,
                    weightKg = weightKg,
                    meanVelocityMps = analysis.meanConcentricVelocityMs,
                    peakVelocityMps = analysis.peakVelocityMs,
                    romMeters = analysis.rangeOfMotionCm / 100.0,
                    tutSeconds = tutSeconds,
                    dateMs = savedMs ?: System.currentTimeMillis(),
                    metrics = metrics,
                    confidenceLevel = state.confidence?.level ?: ConfidenceLevel.GREEN,
                    colorBySpeed = state.pathColorBySpeed,
                    // Only with the weight on the card: a set can have another one by now.
                    meanPowerWatts = analysis.meanPowerWatts.takeIf {
                        state.hasWeight && (weightKg <= 0.0 || isPowerWeight(session.resultsMassKg, weightKg))
                    },
                    repNumber = rep.index.takeIf { state.repResults.size >= 2 }
                ))
            }
        }
    }

    /** null = the picture couldn't be made. */
    fun onRepCardMade(picture: Bitmap?) {
        _uiState.update { it.copy(repCard = null) }
        if (picture != null) scope.launch { sessionShareImageSaver.share(picture, "zudon-rep.png") }
    }

    /** Duo: opens "compare with…" — other saved analyses of this lift, newest first (not this one). */
    fun onOpenDuoPicker() {
        val currentId = session.savedAnalysisId
        _uiState.update { it.copy(showDuoPicker = true, duoCanCompareOthers = currentId > 0L) }
        if (currentId <= 0L || session.exerciseId <= 0) return
        scope.launch {
            val list = runCatching { barPathRepository.getDuoCandidates(session.exerciseId).first() }.getOrDefault(emptyList())
            _uiState.update { it.copy(duoCandidates = list.filter { c -> c.id != currentId }) }
        }
    }

    fun onDismissDuoPicker() {
        _uiState.update { it.copy(showDuoPicker = false) }
    }

    /** Hands this result's clip to the Duo screen (as clip A). False when there's nothing to compare. */
    fun prepareDuo(): Boolean {
        val st = _uiState.value
        val path = st.videoPath ?: return false
        val reps = st.repResults.mapNotNull { it.analysis.metrics }
        if (reps.isEmpty() || session.resultsMetersPerPixel <= 0.0) return false
        duoSource.current = DuoClip(
            label = st.resultLabel ?: "This set", videoPath = path, timeOffsetMs = st.timeOffsetMs,
            widthPx = st.videoWidthPx, heightPx = st.videoHeightPx, samples = st.trackedSamples, reps = reps,
            metersPerPixel = session.resultsMetersPerPixel, level = st.confidence?.level ?: ConfidenceLevel.GREEN
        )
        _uiState.update { it.copy(showDuoPicker = false) }
        return true
    }
}

/** The real frame rate of the analysed part, from the frames' own times; null with under 2 frames. */
internal fun averageFps(samples: List<BarPathSample>): Double? {
    val times = samples.map { it.timestampMs }
    val spanMs = (times.maxOrNull() ?: return null) - times.min()
    return if (spanMs > 0) Math.round((times.size - 1) * 10_000.0 / spanMs) / 10.0 else null
}
