package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import android.util.Log
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.util.barpath.BiggestPlate
import com.zudon.app.util.barpath.PlateFinder
import com.zudon.app.util.barpath.PlateFrame
import com.zudon.app.util.barpath.PlateFrameReader
import com.zudon.app.util.barpath.PlateHubTracker
import com.zudon.app.util.barpath.PlateLine
import com.zudon.app.util.barpath.PlateOutline
import com.zudon.app.util.barpath.PlateStack
import com.zudon.app.util.barpath.PlateTap
import com.zudon.app.util.barpath.PlateWarning
import com.zudon.app.util.barpath.plateFrame
import com.zudon.app.util.barpath.plateWarning
import com.zudon.app.util.barpath.stackTilt
import kotlin.math.hypot

/** A tap, its frame (the part around the plate) and the plate found there. All positions in video px. */
data class TappedPlate(val frame: PlateFrame, val tap: PlateTap, val outline: PlateOutline)

/** The plate that is followed through the clip: found at every tap, or drawn by hand. */
data class FollowedPlate(
    val tapped: List<TappedPlate>,
    val foundAtEveryTap: Boolean,
    /** Which tap tracking starts from. */
    val startAt: Int = 0,
    /** The outline was drawn by hand: it is the biggest plate, nothing is looked for around it. */
    val sizeByHand: Boolean = false,
) {
    val start: TappedPlate get() = tapped[startAt]
}

/** A picture of the clip with the biggest plate on it. */
data class PlatePicture(
    val atMs: Long, val image: Bitmap, val label: String, val outline: PlateOutline, val score: Double, val tap: PlateTap?,
    /** What was measured in place of [outline]: several plates seen at an angle. */
    val stack: PlateStack? = null,
) {
    /** The line the user sees, as the oval he gets when he drags it. */
    val line: PlateOutline get() = stack?.around ?: outline
}

/** "Is the line on the biggest plate?": what the app found, for the user to check. */
data class PlateCheckUi(
    val pictures: List<PlatePicture>,
    val followed: FollowedPlate,
    val plate: BiggestPlate,
    /** From the point that was tracked to the middle of the biggest plate, on every frame. */
    val line: PlateLine,
    /** Null = the app is sure. */
    val warning: PlateWarning?,
    /** The picture the app asks the user about ([SizeQuestion]); null = it doesn't ask, or not any more. */
    val askAtMs: Long? = null,
) {
    /** Px of the plate's real diameter: sets the scale. */
    val diameterPx: Double get() = plate.stack?.diameterPx ?: selection.longestVideo.toDouble()

    /** Camera angle for the numbers; null = square on, or not known. */
    val tilt: PlateTilt? get() = plate.stackTilt() ?: selection.tilt

    /** The oval around the plate: it sets the scale without a stack. */
    val selection: PlateSelectionUi
        get() = pictures.first().outline.toSelection(angleTrusted = plate.seenAllRound >= PlateFinder.SURE_SEEN)
}

/** "Not sure about the size": asked at most once per clip, and never on a picture the user has already tapped or drawn on. */
internal class SizeQuestion(val videoPath: String) {
    private val doneByUser = mutableSetOf<Long>()
    private var wasAsked = false

    /** The user tapped the picture at [atMs] or drew its line. */
    fun onDoneByUser(atMs: Long) {
        doneByUser += atMs
    }

    /**
     * The picture to ask about: the least clear one of [scores] (its time and how clear the plate is); null = don't ask.
     * A plate that isn't completely in the picture isn't helped by an answer.
     */
    fun next(warning: PlateWarning?, scores: Map<Long, Double>): Long? {
        if (wasAsked || warning == null || warning == PlateWarning.OUT_OF_PICTURE) return null
        return scores.filterKeys { it !in doneByUser }.minByOrNull { it.value }?.key?.also { wasAsked = true }
    }
}

/** Finds the biggest plate once a clip is tracked and puts it on the pictures the user checks. */
internal class PlateChecker(private val finder: PlateFinder, private val reader: PlateFrameReader) {

    /** A tracked clip. [frames] = the ones kept for the size. */
    class Clip(
        val videoPath: String, val widthPx: Int, val heightPx: Int,
        val samples: List<BarPathSample>, val frames: List<PlateFrame>,
        /** Original-video time of the file's t = 0. */
        val timeOffsetMs: Long = 0L,
        val firstLabel: String = "Your tap",
    ) {
        val good = samples.filter { !it.interpolated }
        private val byTime = good.associateBy { it.timestampMs }

        /** The tracked point; null where it was lost. */
        fun trackedAt(atMs: Long): BarPathSample? = byTime[atMs]
        fun fileMs(atMs: Long): Long = (atMs - timeOffsetMs).coerceAtLeast(0L)
    }

    sealed interface Change {
        class Checked(val check: PlateCheckUi) : Change
        data object NothingThere : Change
        /** The tracker was on something else there: the clip must be tracked again. */
        class FollowedElsewhere(val plate: FollowedPlate) : Change
    }

    /** An outline drawn by hand on the picture at [atMs]. */
    private class HandOutline(val plate: BiggestPlate, val atMs: Long)

    /** Null when no picture can be read or nothing was tracked. */
    suspend fun check(clip: Clip, followed: FollowedPlate): PlateCheckUi? {
        val start = followed.start
        val hand = if (!followed.sizeByHand) null else HandOutline(
            BiggestPlate(0.0, 0.0, start.outline.a, start.outline.b, start.outline.rotation, seenAllRound = 1.0, partHidden = false),
            start.tap.timestampMs
        )
        return check(clip, followed, hand, emptyList())
    }

    /** The same clip with other [taps], the newest one last. */
    suspend fun retap(clip: Clip, check: PlateCheckUi, taps: List<PlateTap>, mayTrackAgain: Boolean): Change {
        val frames = taps.map { tap ->
            plateFrame(check.pictures.first { it.atMs == tap.timestampMs }.image, tap.timestampMs, clip.widthPx) to tap
        }
        val together = finder.clearestAt(frames)
        val used = if (together != null) frames else frames.takeLast(1)
        val found = together ?: finder.clearestAt(used) ?: return Change.NothingThere
        val tapped = used.mapIndexed { i, (frame, tap) -> tappedPlate(frame, tap, found.outlines[i]) }
        val elsewhere = tapped.indexOfFirst { t ->
            clip.trackedAt(t.tap.timestampMs)?.let { t.outline.isElsewhere(it.xPx, it.yPx) } == true
        }
        val plate = FollowedPlate(
            tapped, foundAtEveryTap = together != null && found.foundAtEveryTap,
            // Tracking goes on from every tap, so it starts at the first one in the clip.
            startAt = tapped.indices.minBy { tapped[it].tap.timestampMs }
        )
        if (mayTrackAgain && elsewhere >= 0) return Change.FollowedElsewhere(plate)
        return check(clip, plate, null, check.pictures)?.let { Change.Checked(it) } ?: Change.NothingThere
    }

    /** The outline dragged to [line] on the picture at [atMs]: its size counts from now on. */
    suspend fun byHand(clip: Clip, check: PlateCheckUi, atMs: Long, line: PlateOutline, mayTrackAgain: Boolean): Change {
        val picture = check.pictures.first { it.atMs == atMs }
        if (mayTrackAgain && line.isElsewhere(picture.line.x, picture.line.y)) {
            val tap = PlateTap(atMs, line.x, line.y)
            val tapped = tappedPlate(plateFrame(picture.image, atMs, clip.widthPx), tap, line)
            return Change.FollowedElsewhere(FollowedPlate(listOf(tapped), foundAtEveryTap = true, sizeByHand = true))
        }
        val (x, y) = Centres(clip, check.followed).at(atMs) ?: return Change.NothingThere
        return check(clip, check.followed, HandOutline(check.plate.drawnByHand(line, x, y), atMs), check.pictures)?.let { Change.Checked(it) } ?: Change.NothingThere
    }

    private suspend fun check(clip: Clip, followed: FollowedPlate, hand: HandOutline?, known: List<PlatePicture>): PlateCheckUi? {
        if (clip.good.isEmpty()) return null
        val centres = Centres(clip, followed)
        val (frames, places) = (followed.tapped.map { it.frame } + clip.frames).distinctBy { it.timestampMs }
            .mapNotNull { frame -> centres.at(frame.timestampMs)?.let { frame to it } }.unzip()
        val outline = followed.start.outline
        val plate = hand?.plate
            ?: finder.biggestAround(outline, frames, places, followed.tapped.map { it.tap }, log = { Log.i(PlateHubTracker.TAG, it) }) ?: return null
        val measured = finder.lineTo(plate, outline, frames, places)
        // An outline drawn by hand is right on its own picture.
        val fromFollowed = hand?.let { centres.at(it.atMs) }?.let { at -> measured.through(at, at.first + plate.offsetX to at.second + plate.offsetY) }
            ?: measured

        val pictures = readPictures(clip, followed, known).map { (atMs, label, image) ->
            val (x, y) = centres.at(atMs) ?: return null
            val expected = plate.centredAt(fromFollowed.at(x, y))
            val frame = plateFrame(image, atMs, clip.widthPx)
            val fit = finder.fitPosition(frame, expected, reach = PICTURE_PLAY * expected.radius, sideCovered = plate.sideCovered)
            val stack = plate.stackAt(expected.x to expected.y)
            val stackFit = stack?.let { finder.fitPosition(frame, it.plate, reach = PICTURE_PLAY * it.b, length = it.length) }
            PlatePicture(
                atMs, image, label, if (atMs == hand?.atMs) expected else fit.outline, (stackFit ?: fit).score,
                followed.tapped.firstOrNull { it.tap.timestampMs == atMs }?.tap,
                stackFit?.let { stack.copy(x = it.outline.x, y = it.outline.y) }
            )
        }.ifEmpty { return null }
        val line = fromFollowed.afterMove(centres.moveX, centres.moveY)
        val warning = plateWarning(
            plate, clip.good.map { line.at(it.xPx, it.yPx) }.map { plate.stackAt(it)?.around ?: plate.centredAt(it) },
            pictures.map { it.line }, clip.widthPx, clip.heightPx, followed.foundAtEveryTap, byHand = hand != null
        )
        return PlateCheckUi(pictures, followed, plate, line, warning)
    }

    /** Every tap, the lowest and the highest point of the clip: time, label and picture. */
    private fun readPictures(clip: Clip, followed: FollowedPlate, known: List<PlatePicture>): List<Triple<Long, String, Bitmap>> {
        val labels = LinkedHashMap<Long, String>()
        followed.tapped.forEachIndexed { i, t -> labels[t.tap.timestampMs] = if (followed.tapped.size == 1) clip.firstLabel else "Tap ${i + 1}" }
        labels.putIfAbsent(clip.good.maxBy { it.stableYPx ?: it.yPx }.timestampMs, "Lowest point")
        labels.putIfAbsent(clip.good.minBy { it.stableYPx ?: it.yPx }.timestampMs, "Highest point")
        val images = known.associate { it.atMs to it.image }.toMutableMap()
        val missing = labels.keys.filter { it !in images }.associateBy { clip.fileMs(it) }
        if (missing.isNotEmpty()) {
            reader.pictures(clip.videoPath, missing.keys.toList()) { fileMs, image -> images[missing.getValue(fileMs)] = image }
        }
        return labels.mapNotNull { (atMs, label) -> images[atMs]?.let { Triple(atMs, label, it) } }
    }

    /** Where the followed plate's centre was. */
    private class Centres(private val clip: Clip, followed: FollowedPlate) {
        private val atTaps = followed.tapped.associate { it.tap.timestampMs to (it.outline.x to it.outline.y) }

        // From the tracked point to that centre: 0, unless the user tapped again later or the clip was tracked from the tap itself.
        private val moves = atTaps.mapNotNull { (atMs, centre) -> clip.trackedAt(atMs)?.let { centre.first - it.xPx to centre.second - it.yPx } }
        val moveX = if (moves.isEmpty()) 0.0 else moves.map { it.first }.average()
        val moveY = if (moves.isEmpty()) 0.0 else moves.map { it.second }.average()

        fun at(atMs: Long): Pair<Double, Double>? = atTaps[atMs] ?: clip.trackedAt(atMs)?.let { it.xPx + moveX to it.yPx + moveY }
    }

    companion object {
        /** Share of the plate's radius. */
        private const val PICTURE_PLAY = 0.15

        fun tappedPlate(frame: PlateFrame, tap: PlateTap, outline: PlateOutline) =
            TappedPlate(frame.around(outline.x * frame.scale, outline.y * frame.scale), tap, outline)
    }
}

/** Share of the plate's radius. In a stack the front and the back plate can be over a quarter apart, and it's still the same bar. */
private const val OTHER_PLACE = 0.45

/** This plate isn't the one that was followed at ([followedX], [followedY]): the clip must be tracked again. */
internal fun PlateOutline.isElsewhere(followedX: Double, followedY: Double): Boolean =
    hypot(x - followedX, y - followedY) > OTHER_PLACE * radius
