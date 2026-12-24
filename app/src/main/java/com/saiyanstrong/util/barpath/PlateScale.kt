package com.saiyanstrong.util.barpath

import java.util.Locale

/** Metres per source pixel from the plate's real diameter and its longest diameter in px. */
fun metersPerPixel(plateDiameterMeters: Double, diameterPx: Double): Double = plateDiameterMeters / diameterPx

/** Debug label for the scale, e.g. "1 px = 1.2 mm". */
fun scaleLabel(metersPerPixel: Double): String = String.format(Locale.US, "1 px = %.1f mm", metersPerPixel * 1000.0)

/** Why the app isn't sure about the plate. The numbers are then estimates. */
enum class PlateWarning { OUT_OF_PICTURE, HIDDEN, UNSURE }

/**
 * Null = sure. [outlines] = [plate] on every frame where it was followed, [shown] = on the pictures the user sees
 * (video px). An outline drawn [byHand] is right by definition, but a plate that leaves the picture isn't measured whole.
 */
fun plateWarning(
    plate: BiggestPlate, outlines: List<PlateOutline>, shown: List<PlateOutline>, widthPx: Int, heightPx: Int,
    foundAtEveryTap: Boolean, byHand: Boolean = false,
): PlateWarning? {
    val cutOff = outlines.count { it.leavesPicture(widthPx, heightPx) }
    return when {
        cutOff > MAX_CUT_OFF * outlines.size || shown.any { it.leavesPicture(widthPx, heightPx) } -> PlateWarning.OUT_OF_PICTURE
        byHand -> null
        plate.partHidden -> PlateWarning.HIDDEN
        plate.seenAllRound < PlateFinder.SURE_SEEN || !foundAtEveryTap -> PlateWarning.UNSURE
        else -> null
    }
}

/** A plate may touch the picture's edge on this share of the frames. */
private const val MAX_CUT_OFF = 0.1
