package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.util.barpath.LiveTrackEvent
import com.zudon.app.util.barpath.PlateFinder
import com.zudon.app.util.barpath.PlateFrameReader
import com.zudon.app.util.barpath.PlateHubTracker
import com.zudon.app.util.barpath.PlateOutline
import com.zudon.app.util.barpath.PlateTap
import com.zudon.app.util.barpath.plateFrame
import kotlin.math.hypot
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * From the tap on the plate to the pictures with the biggest plate on them: finds the plate at the tap, has it
 * followed through the clip, then finds the biggest one. A tap only says "this bar"; the app finds the centre.
 */
internal class BarPathPlatePicker(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val finder: PlateFinder,
    private val reader: PlateFrameReader,
    private val trackingRunner: BarPathTrackingRunner,
) {
    private val _uiState = session.uiState
    private val checker = PlateChecker(finder, reader)
    private var job: Job? = null

    /** The clip behind the check on screen. */
    private var clip: PlateChecker.Clip? = null

    /** Kept as long as it's the same video, also when the clip is tracked again. */
    private var question: SizeQuestion? = null

    /** The track the plate was checked on, still at the followed point (see [PlateCheckUi.line]). */
    val trackedSamples: List<BarPathSample> get() = clip?.samples.orEmpty()

    /** PLAYER: the user paused and tapped the plate at ([videoX],[videoY]) (video px). Finds it and starts following it. */
    fun onSegmentTap(videoX: Float, videoY: Float, tappedAtMs: Long) {
        val state = _uiState.value
        val videoPath = state.videoPath ?: return
        if (state.isFindingPlate) return
        val atMs = tappedAtMs.coerceIn(state.trimStartMs, if (state.trimEndMs > 0) state.trimEndMs else Long.MAX_VALUE)
        _uiState.update { it.copy(isFindingPlate = true, errorMessage = null) }
        work(onFailure = { say("Couldn't read that frame. Try another one.") }) {
            val frame = reader.tapped(videoPath, atMs, state.trimStartMs)
            val tap = PlateTap(frame.timestampMs, videoX.toDouble(), videoY.toDouble())
            val outline = finder.clearestAt(listOf(frame to tap))?.outlines?.first()
            if (outline == null) say("$NOTHING_THERE\n$TOO_FAR_OFF")
            else follow(FollowedPlate(listOf(PlateChecker.tappedPlate(frame, tap, outline)), foundAtEveryTap = true))
        }
    }

    /** Tracks the clip again from [plate]'s start. */
    private suspend fun follow(plate: FollowedPlate) {
        val state = _uiState.value
        val videoPath = state.videoPath ?: return
        val (_, tap, outline) = plate.start
        if (!outline.fitsTracker(state.videoWidthPx, state.videoHeightPx)) {
            say("The whole plate must be in the picture. Tap it on a frame where you see all of it.")
            return
        }
        // Only a first guess, for the part of the picture that is kept out of the camera correction.
        val biggest = finder.biggestAround(
            outline, plate.tapped.map { it.frame }, plate.tapped.map { it.outline.x to it.outline.y }, plate.tapped.map { it.tap }
        )
        val picture = reader.pictures(videoPath, listOf(tap.timestampMs)) { _, image -> image }.firstOrNull()
        if (!_uiState.value.isLooking) return // left the screen meanwhile
        val mark = PlateMark(TapPoint(tap.xPx.toFloat(), tap.yPx.toFloat()), tap.timestampMs, state.phoneLeanAt(tap.timestampMs))
        clip = null
        _uiState.update {
            it.copy(
                step = CaptureStep.PROCESSING, isFindingPlate = false, isCheckingPlate = false, plateCheck = null, errorMessage = null,
                analysisPhase = null
            )
        }
        trackingRunner.startClip(
            videoPath, state.videoWidthPx, state.videoHeightPx, mark, picture, plate,
            maskRadiusPx = biggest?.let { maxOf(it.a, it.b) + hypot(it.offsetX, it.offsetY) }, state.trimStartUs(), state.trimEndUs(),
            session.changedLift
        )
    }

    /** The plate was lost and the user tapped it on that frame (video px): the same plate is looked for around the tap. */
    fun onRetapLost(videoX: Float, videoY: Float) {
        val st = trackingRunner.state.value
        val lost = st.lostFrame ?: return
        val start = st.plate?.start ?: return
        scope.launch(Dispatchers.Default) {
            val frame = plateFrame(lost, st.lostAtMs, st.videoWidthPx)
            val atTap = start.outline.copy(x = videoX.toDouble(), y = videoY.toDouble())
            val reach = TAP_REACH * atTap.radius
            val near = finder.fitPosition(frame, atTap, reach, within = reach)
            val usual = finder.fitPosition(start.frame, start.outline, reach = 0.0)
            val found = near.score >= SEEN_AGAIN * usual.score
            val tap = PlateTap(st.lostAtMs, atTap.x, atTap.y)
            trackingRunner.retap(PlateChecker.tappedPlate(frame, tap, if (found) near.outline else atTap), found)
        }
    }

    /** The clip is tracked: finds the biggest plate, then shows the pictures. */
    fun check(st: SetTrackState) {
        val videoPath = st.videoPath ?: return
        val plate = st.plate ?: return
        val tracked = PlateChecker.Clip(videoPath, st.videoWidthPx, st.videoHeightPx, st.samples, st.frames)
        _uiState.update { it.copy(step = CaptureStep.PROCESSING, isCheckingPlate = true, errorMessage = null) }
        work(onFailure = { backToPlayer("Couldn't check the plate. Tap it again.") }) {
            val check = checker.check(tracked, plate)
            if (check == null) return@work backToPlayer("Couldn't check the plate. Tap it again.")
            clip = tracked
            show(check, CaptureStep.SCALE)
        }
    }

    /**
     * "Fix plate size" on a saved result: the plate at the tracked point [at], the size from frames of the saved
     * clip. [knownRadiusPx] = the size the result has now, used when no plate is found there.
     */
    fun checkSaved(at: BarPathSample, knownRadiusPx: Double) {
        val state = _uiState.value
        val videoPath = state.videoPath ?: return
        _uiState.update { it.copy(isCheckingPlate = true) }
        work(onFailure = { say(NO_PICTURE) }) {
            fun fileMs(sample: BarPathSample) = (sample.timestampMs - state.timeOffsetMs).coerceAtLeast(0L)
            val tapFrame = reader.pictures(videoPath, listOf(fileMs(at))) { _, image -> plateFrame(image, at.timestampMs, state.videoWidthPx) }
                .firstOrNull() ?: return@work say(NO_PICTURE)
            val tap = PlateTap(at.timestampMs, at.xPx, at.yPx)
            val found = finder.clearestAt(listOf(tapFrame to tap))?.outlines?.first()
            val outline = found ?: PlateOutline(at.xPx, at.yPx, knownRadiusPx, knownRadiusPx)

            val good = state.trackedSamples.filter { !it.interpolated }
            val spread = List(LiveTrackEvent.SIZE_FRAMES) { good[it * (good.size - 1) / (LiveTrackEvent.SIZE_FRAMES - 1)] }.associateBy(::fileMs)
            val frames = reader.pictures(videoPath, spread.keys.toList()) { atMs, image ->
                val sample = spread.getValue(atMs)
                val frame = plateFrame(image, sample.timestampMs, state.videoWidthPx)
                frame.around((sample.xPx + outline.x - at.xPx) * frame.scale, (sample.yPx + outline.y - at.yPx) * frame.scale)
            }
            val saved = PlateChecker.Clip(
                videoPath, state.videoWidthPx, state.videoHeightPx, state.trackedSamples, frames, state.timeOffsetMs, firstLabel = "Start"
            )
            val plate = FollowedPlate(listOf(PlateChecker.tappedPlate(tapFrame, tap, outline)), foundAtEveryTap = found != null)
            val check = checker.check(saved, plate) ?: return@work say(NO_PICTURE)
            clip = saved
            show(check, CaptureStep.FIX_SCALE)
        }
    }

    /** A tap on the picture at [atMs] (video px). It takes the place of an earlier one on the same picture. */
    fun onPictureTap(atMs: Long, videoX: Float, videoY: Float) = change { clip, check, mayTrackAgain ->
        question?.onDoneByUser(atMs)
        val others = check.followed.tapped.map { it.tap }.filter { it.timestampMs != atMs }
        checker.retap(clip, check, others + PlateTap(atMs, videoX.toDouble(), videoY.toDouble()), mayTrackAgain)
    }

    fun onRemoveTap(atMs: Long) {
        if ((_uiState.value.plateCheck?.followed?.tapped?.size ?: 0) < 2) return
        change { clip, check, mayTrackAgain ->
            checker.retap(clip, check, check.followed.tapped.map { it.tap }.filter { it.timestampMs != atMs }, mayTrackAgain)
        }
    }

    /** The outline was dragged on the picture at [atMs]. */
    fun onOutlineByHand(atMs: Long, line: PlateSelectionUi) = change { clip, check, mayTrackAgain ->
        question?.onDoneByUser(atMs)
        checker.byHand(clip, check, atMs, line.toOutline(), mayTrackAgain)
    }

    /** "The line is right": the app stops asking. It still wasn't sure itself, so the numbers stay estimates. */
    fun onLineIsRight() = _uiState.update { it.copy(plateCheck = it.plateCheck?.copy(askAtMs = null)) }

    private fun change(newCheck: suspend (PlateChecker.Clip, PlateCheckUi, mayTrackAgain: Boolean) -> PlateChecker.Change) {
        val state = _uiState.value
        val from = clip ?: return
        val check = state.plateCheck ?: return
        if (state.isCheckingPlate || state.isFixingScale) return
        _uiState.update { it.copy(isCheckingPlate = true, errorMessage = null) }
        work(onFailure = { say("Couldn't check the plate. Try again.") }) {
            // A result keeps its track, only the plate changes.
            when (val change = newCheck(from, check, state.step == CaptureStep.SCALE)) {
                is PlateChecker.Change.Checked -> show(change.check, state.step)
                PlateChecker.Change.NothingThere -> say("$NOTHING_THERE\n$TOO_FAR_OFF")
                is PlateChecker.Change.FollowedElsewhere -> follow(change.plate)
            }
        }
    }

    /** Stops looking and forgets the clip (another tap, another video, another range). */
    fun reset() {
        cancel()
        clip = null
        _uiState.update {
            it.copy(plateCheck = null, calibrationFrame = null, followedOutline = null, currentMarks = emptyList(), errorMessage = null)
        }
    }

    fun cancel() {
        job?.cancel()
        _uiState.update { it.copy(isFindingPlate = false, isCheckingPlate = false) }
    }

    private fun work(onFailure: () -> Unit, block: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                onFailure()
            }
        }
    }

    // Reading pictures can't be stopped halfway, so a result that comes after [cancel] is thrown away here.
    private val BarPathCaptureUiState.isLooking: Boolean get() = isFindingPlate || isCheckingPlate

    private fun show(check: PlateCheckUi, step: CaptureStep) {
        val state = _uiState.value
        val videoPath = state.videoPath
        if (!state.isLooking || videoPath == null) return
        val asks = question?.takeIf { it.videoPath == videoPath } ?: SizeQuestion(videoPath).also { question = it }
        val askAtMs = asks.next(check.warning, check.pictures.filter { it.tap == null }.associate { it.atMs to it.score })
        _uiState.update {
            if (it.isLooking) it.copy(step = step, isCheckingPlate = false, plateCheck = check.copy(askAtMs = askAtMs)) else it
        }
    }

    private fun say(message: String) =
        _uiState.update { if (it.isLooking) it.copy(isFindingPlate = false, isCheckingPlate = false, errorMessage = message) else it }

    private fun backToPlayer(message: String) =
        _uiState.update { if (it.isLooking) it.copy(step = CaptureStep.PLAYER, isCheckingPlate = false, errorMessage = message) else it }

    /** The tracker's template around the centre is completely in the picture. */
    private fun PlateOutline.fitsTracker(widthPx: Int, heightPx: Int): Boolean {
        val room = PlateHubTracker.TEMPLATE_RADIUS_FACTOR * min(a, b) + 2
        return x - room >= 0 && y - room >= 0 && x + room < widthPx && y + room < heightPx
    }

    private companion object {
        const val NOTHING_THERE = "I can't find a plate there. Tap on the plate."
        const val TOO_FAR_OFF = "Is the camera more than 45° off the side? Then film more from the side."
        const val NO_PICTURE = "Couldn't read a picture from this video."
        /** How far from the tap the centre of a lost plate can be, as a share of its radius. */
        const val TAP_REACH = 0.9
        /** It's the same plate when its edge is at least this clear, compared with the first tap. */
        const val SEEN_AGAIN = 0.6
    }
}
