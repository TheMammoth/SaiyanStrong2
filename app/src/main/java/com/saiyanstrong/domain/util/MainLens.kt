package com.saiyanstrong.domain.util

import kotlin.math.abs
import kotlin.math.roundToInt

private val MAIN_LENS_MM = 20.0..35.0
private const val USUAL_MAIN_LENS_MM = 24
private const val FULL_FRAME_WIDTH_MM = 36.0

/** A camera on the back of the phone, as the phone describes it (0 = no value given). */
data class BackLens(val cameraId: String, val focalMm: Double, val sensorWidthMm: Double) {

    /** The focal length as if the picture were 36 mm wide: about 24 = main camera, 13 = ultra-wide, 70 = zoom. */
    val equivalentMm: Double? get() = if (focalMm > 0 && sensorWidthMm > 0) FULL_FRAME_WIDTH_MM * focalMm / sensorWidthMm else null
}

/**
 * The lenses of [lenses] that can be the main one, best first: nearest to 24 mm, then the biggest sensor. Close-up and
 * depth cameras can have a main camera's angle too, but their sensor is tiny: under half the width of the widest one
 * doesn't count.
 */
fun mainLenses(lenses: List<BackLens>): List<BackLens> {
    val candidates = lenses.filter { lens -> lens.equivalentMm?.let { it in MAIN_LENS_MM } == true }
    val widestSensorMm = candidates.maxOfOrNull { it.sensorWidthMm } ?: return emptyList()
    return candidates
        .filter { it.sensorWidthMm >= widestSensorMm / 2 }
        .sortedWith(
            compareBy(
                { abs(it.equivalentMm!!.roundToInt() - USUAL_MAIN_LENS_MM) },
                { -it.sensorWidthMm },
            )
        )
}

/** The camera to take in place of [default]; null = keep it: it is a main camera, it gives no values, or none of [lenses] is better. */
fun betterThanDefault(default: BackLens?, lenses: List<BackLens>): BackLens? {
    val defaultMm = default?.equivalentMm ?: return null
    return if (defaultMm in MAIN_LENS_MM) null else mainLenses(lenses).firstOrNull()
}

/**
 * What the running camera says about itself; null = the phone doesn't tell.
 *
 * @param maxFramesPerSecond what was asked for; in a dark gym the camera may go slower.
 */
data class CameraInUse(val lens: BackLens?, val videoHeightPx: Int?, val maxFramesPerSecond: Int?) {

    /** Null when the phone gives no lens values. */
    val isMainLens: Boolean? get() = lens?.equivalentMm?.let { it in MAIN_LENS_MM }

    /** "Main camera · 24 mm · 1080p · up to 60 fps" (what isn't known is left out), or what to do when it's another lens. */
    fun line(): String? = when (isMainLens) {
        false -> (if (lens!!.equivalentMm!! < MAIN_LENS_MM.start) "Wide camera." else "Zoom camera.") +
            " Better: record with your camera app and import the video."
        else -> listOfNotNull(
            "Main camera".takeIf { isMainLens == true },
            lens?.equivalentMm?.let { "${it.roundToInt()} mm" },
            videoHeightPx?.let { "${it}p" },
            maxFramesPerSecond?.let { "up to $it fps" },
        ).joinToString(" · ").ifEmpty { null }
    }

    /** Everything known, for the log and the tracking report. */
    fun details(): String = listOfNotNull(
        when (isMainLens) { true -> "main"; false -> "not main"; null -> "lens unknown" },
        lens?.let { "camera ${it.cameraId}" },
        lens?.equivalentMm?.let { "${it.roundToInt()} mm (focal ${lens.focalMm}, sensor ${lens.sensorWidthMm})" },
        videoHeightPx?.let { "${it}p" },
        maxFramesPerSecond?.let { "up to $it fps" },
    ).joinToString(", ")
}
