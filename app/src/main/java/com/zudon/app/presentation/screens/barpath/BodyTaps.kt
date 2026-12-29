package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.domain.util.GripRom
import com.zudon.app.domain.util.KnownArm
import com.zudon.app.domain.util.PhoneTilt
import kotlin.math.roundToInt

/** The still picture with straight arms, and the taps on it: hand (dips: wrist), shoulder, belt, other hand (the order of [BodyScale]). */
data class BodyTaps(
    val picture: Bitmap?,
    val atMs: Long,
    /** How the phone was held on this frame (in-app recordings only). */
    val phoneLean: PhoneTilt? = null,
    val points: List<BodyPoint> = emptyList()
)

/** "Is this right?" of a body lift. */
data class BodyCheckUi(
    /** Null = his height isn't known. */
    val known: KnownArm? = null,
    /** Shoulder to bar, for dips shoulder to wrist (cm), for this video. */
    val armInput: String = "",
    /** The bodyweight the app filled in; it doesn't belong to a lift with a plate. */
    val filledInKg: String? = null,
    /** All styles of the exercise, removed ones too: an old set may have one. */
    val styles: List<LiftStyle> = emptyList()
) {
    val armCm: Double? get() = armInput.replace(',', '.').toDoubleOrNull()?.takeIf { it in BodyScale.ARM_RANGE_CM }

    /** The field still has the length from the body measurements. */
    val isArmFromMeasurements: Boolean get() = known != null && armInput == known.shownCm

    /** [known] is there now; a length he typed stays. */
    fun with(known: KnownArm?) = copy(known = known, armInput = if (armInput.isBlank() || isArmFromMeasurements) known?.shownCm.orEmpty() else armInput)

    private val KnownArm.shownCm: String get() = formatCm(Math.round(rulerCm * 10) / 10.0)
}

/** For the size of the pattern on the belt, before he confirmed the length of his arm. */
internal val BarPathCaptureUiState.firstArmCm: Double
    get() = bodyCheck.known?.rulerCm ?: BodyScale.usualArmCm(filmKind ?: FilmKind.PULL_UP)

/** The scale of [taps] for an arm of [armCm] and the grip of [style]. */
internal fun bodyMetersPerPixel(taps: BodyTaps, kind: FilmKind, armCm: Double, style: LiftStyle?, known: KnownArm?): Double =
    BodyScale.metersPerPixel(taps.points, BodyScale.seenArmCm(armCm, kind, style?.gripWidthCm, known?.body))

/** Whole cm between the hands of a pull-up or chin-up; null = not tapped, no arm length, or it can't be a grip. */
internal fun BarPathCaptureUiState.tappedGripCm(): Int? {
    val taps = bodyTaps?.takeIf { filmKind == FilmKind.PULL_UP && it.points.size > BodyScale.OTHER_HAND } ?: return null
    val armCm = bodyCheck.armCm ?: return null
    val widthCm = BodyScale.gripWidthCm(taps.points, bodyMetersPerPixel(taps, FilmKind.PULL_UP, armCm, style = null, known = null))
    return widthCm?.takeIf { it in GripRom.WIDTHS_CM }?.roundToInt()
}

/** Is what was tapped for a lift filmed as [from] useless for [to]? A plate isn't a belt, and the arm of a dip ends at the wrist, not at the hand. */
internal fun isOtherTrack(from: FilmKind?, to: FilmKind): Boolean = (from ?: FilmKind.PLATE) != to

/**
 * To the first tap of a lift filmed as [kind]. The video, its trim, the weight and the RPE stay. [straightArms] = the picture of
 * another body lift: it's good for this one too, only its taps mean something else.
 */
internal fun BarPathCaptureUiState.startedOver(kind: FilmKind, straightArms: BodyTaps? = null) = withoutResult().copy(
    step = if (straightArms == null) CaptureStep.PLAYER else CaptureStep.TAPS, filmKind = kind,
    bodyTaps = straightArms?.copy(points = emptyList()), analysisPhase = null, framesProcessed = 0, framesTotal = 0,
    // The bodyweight that was filled in is no weight for a barbell.
    weightKgInput = if (!kind.isBody && weightKgInput == bodyCheck.filledInKg) "" else weightKgInput,
    // An arm to the wrist is no arm to the bar, also when he typed it.
    bodyCheck = (if (kind == filmKind) bodyCheck else bodyCheck.copy(known = null, armInput = ""))
        .let { if (kind.isBody) it else it.copy(filledInKg = null) }
)
