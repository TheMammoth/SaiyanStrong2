package com.saiyanstrong.domain.util

import kotlin.math.abs
import kotlin.math.roundToInt

private val MAIN_LENS_MM = 20.0..35.0
private const val USUAL_MAIN_LENS_MM = 24
private const val FULL_FRAME_WIDTH_MM = 36.0

/**
 * One lens on the back of the phone, as the phone describes it (0 = no value given).
 *
 * @param physicalId set when the lens sits inside the combined camera [cameraId]; null when [cameraId] is the lens itself.
 */
data class BackLens(val cameraId: String, val physicalId: String?, val focalMm: Double, val sensorWidthMm: Double) {

    /** The focal length as if the picture were 36 mm wide: about 24 = main camera, 13 = ultra-wide, 70 = zoom. */
    val equivalentMm: Double? get() = if (focalMm > 0 && sensorWidthMm > 0) FULL_FRAME_WIDTH_MM * focalMm / sensorWidthMm else null
}

/**
 * The lenses of [lenses] that can be the main one, best first: nearest to 24 mm, then the biggest sensor, then a lens
 * that is a camera of its own (nothing has to be fixed in place). Close-up and depth cameras can have a main camera's
 * angle too, but their sensor is tiny: under half the width of the widest one doesn't count.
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
                { it.physicalId != null },
            )
        )
}

/**
 * What the running camera says about itself; null = the phone doesn't tell.
 *
 * @param framesPerSecond measured on the frames that come in, so it drops in a dark gym.
 */
data class CameraInUse(val lens: BackLens?, val videoHeightPx: Int?, val framesPerSecond: Int?) {

    /** Null when the phone gives no lens values. */
    val isMainLens: Boolean? get() = lens?.equivalentMm?.let { it in MAIN_LENS_MM }

    /** "Main camera · 24 mm · 1080p · 60 fps" (what isn't known is left out), or what to do when it's another lens. */
    fun line(): String? = when (isMainLens) {
        false -> (if (lens!!.equivalentMm!! < MAIN_LENS_MM.start) "Wide camera." else "Zoom camera.") +
            " Better: record with your camera app and import the video."
        else -> listOfNotNull(
            "Main camera".takeIf { isMainLens == true },
            lens?.equivalentMm?.let { "${it.roundToInt()} mm" },
            videoHeightPx?.let { "${it}p" },
            framesPerSecond?.let { "$it fps" },
        ).joinToString(" · ").ifEmpty { null }
    }

    /** Everything known, for the log and the tracking report. */
    fun details(): String = listOfNotNull(
        when (isMainLens) { true -> "main"; false -> "not main"; null -> "lens unknown" },
        lens?.let { "camera ${it.cameraId}" + (it.physicalId?.let { id -> " lens $id" } ?: "") },
        lens?.equivalentMm?.let { "${it.roundToInt()} mm (focal ${lens.focalMm}, sensor ${lens.sensorWidthMm})" },
        videoHeightPx?.let { "${it}p" },
        framesPerSecond?.let { "$it fps" },
    ).joinToString(", ")
}
