package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.FilmKind
import kotlin.math.abs
import kotlin.math.hypot

/** Why the points can't be used like this. */
enum class TapRefusal(val text: String) {
    OUTSIDE("Tap inside the picture."),
    ARM_TOO_SMALL("Your arm is too small in the picture. Film closer."),
    BELT_CUT_OFF("Your belt must be completely in the picture.")
}

/**
 * The arm as it's known from the body measurements. [rulerCm] = from tap to tap: shoulder to bar, for dips shoulder to wrist.
 * [isMeasured] = no part of it was estimated from the height.
 */
data class KnownArm(val body: BodyLengths, val rulerCm: Double, val isMeasured: Boolean) {
    companion object {
        fun of(profile: BodyProfile, kind: FilmKind): KnownArm {
            val body = BodyLengths.from(profile)
            if (kind == FilmKind.DIP) {
                // The knuckle height goes to the hand, so without it: upper arm + forearm + hand, and the hand off again.
                val parts = BodyLengths.from(profile.copy(knuckleHeightCm = null))
                return KnownArm(
                    body, rulerCm = parts.armCm - BodyLengths.GRIP * parts.heightCm,
                    isMeasured = listOf("upper arm", "forearm").none { it in parts.estimated }
                )
            }
            // Shoulder minus knuckles, or upper arm plus forearm: see [BodyLengths.from].
            val isHanging = profile.knuckleHeightCm?.let { abs(body.shoulderCm - it - body.armCm) < 0.01 } == true
            val parts = if (isHanging) listOf("shoulder height") else listOf("upper arm", "forearm")
            return KnownArm(body, rulerCm = body.armCm, isMeasured = parts.none { it in body.estimated })
        }
    }
}

/**
 * The scale of a video of a pull-up, a chin-up or a dip: the straight arm is the ruler (docs/body_points_spec.md). The points
 * are always in the order of the taps: hand, shoulder, belt, other hand. On a dip he's stacked on his wrist, so there the first
 * tap is the wrist and the arm ends there.
 */
object BodyScale {
    const val HAND = 0
    const val SHOULDER = 1
    const val BELT = 2
    const val OTHER_HAND = 3
    /** Hand, shoulder and belt; the other hand can be skipped. */
    const val NEEDED_POINTS = 3

    val ARM_RANGE_CM = 30.0..110.0
    /** The pattern around the belt that is followed: this far to each side. */
    const val PATTERN_CM = 6.0
    /** What the camera correction must not take for background: this far to each side of the belt. */
    const val MASK_CM = 22.0
    /** Hand to shoulder, as a share of the picture's height. */
    const val MIN_ARM_SHARE = 0.08
    /** Only for the size of the pattern, while the arm isn't known yet. */
    fun usualArmCm(kind: FilmKind): Double = 175 * if (kind == FilmKind.DIP) BodyLengths.UPPER_ARM + BodyLengths.FOREARM else 0.386

    fun pointCount(kind: FilmKind): Int = if (kind == FilmKind.PULL_UP) 4 else NEEDED_POINTS

    fun distancePx(from: BodyPoint, to: BodyPoint): Double = hypot(from.xPx - to.xPx, from.yPx - to.yPx)

    /**
     * What the camera sees of an arm. From behind all of it; from the side less, because with a wide grip it leans away.
     * [armCm] goes from tap to tap and can be typed for this video. The arm in [body] goes to the bar and only gives the share
     * that is lost: a straight arm looks shorter by the same share everywhere.
     */
    fun seenArmCm(armCm: Double, kind: FilmKind, gripCm: Double?, body: BodyLengths?): Double =
        if (kind != FilmKind.DIP || gripCm == null || body == null) armCm
        else armCm * (1 - GripRom.lostCm(gripCm, body) / body.armCm)

    fun metersPerPixel(points: List<BodyPoint>, seenArmCm: Double): Double =
        seenArmCm / 100 / distancePx(points[HAND], points[SHOULDER])

    /** Null without the tap on the other hand. */
    fun gripWidthCm(points: List<BodyPoint>, metersPerPixel: Double): Double? =
        points.getOrNull(OTHER_HAND)?.let { distancePx(points[HAND], it) * metersPerPixel * 100 }

    /** The first scale, only for the size of the pattern and of the mask. */
    fun firstPxPerCm(points: List<BodyPoint>, armCm: Double): Double = distancePx(points[HAND], points[SHOULDER]) / armCm

    /** What is wrong with [points] on a picture of [widthPx] × [heightPx]; null = nothing. [roomPx] = free px around the pattern. */
    fun refusal(points: List<BodyPoint>, widthPx: Int, heightPx: Int, armCm: Double, roomPx: Double = 2.0): TapRefusal? {
        if (points.any { it.xPx !in 0.0..widthPx.toDouble() || it.yPx !in 0.0..heightPx.toDouble() }) return TapRefusal.OUTSIDE
        if (points.size <= SHOULDER) return null
        if (distancePx(points[HAND], points[SHOULDER]) < MIN_ARM_SHARE * heightPx) return TapRefusal.ARM_TOO_SMALL
        val belt = points.getOrNull(BELT) ?: return null
        return if (isPatternInPicture(belt, firstPxPerCm(points, armCm), widthPx, heightPx, roomPx)) null else TapRefusal.BELT_CUT_OFF
    }

    fun isPatternInPicture(belt: BodyPoint, pxPerCm: Double, widthPx: Int, heightPx: Int, roomPx: Double = 2.0): Boolean {
        val half = PATTERN_CM * pxPerCm + roomPx
        return belt.xPx - half >= 0 && belt.yPx - half >= 0 && belt.xPx + half < widthPx && belt.yPx + half < heightPx
    }
}
