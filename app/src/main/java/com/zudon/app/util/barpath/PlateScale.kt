package com.zudon.app.util.barpath

import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.util.PlateTiltCalculator
import java.util.Locale
import kotlin.math.acos

/** Metres per source pixel from the plate's real diameter and its longest diameter in px. */
fun metersPerPixel(plateDiameterMeters: Double, diameterPx: Double): Double = plateDiameterMeters / diameterPx

/** Debug label for the scale, e.g. "1 px = 1.2 mm". */
fun scaleLabel(metersPerPixel: Double): String = String.format(Locale.US, "1 px = %.1f mm", metersPerPixel * 1000.0)

/**
 * The camera angle for a plate measured with its stack; null without one. The angle itself is the oval's (the stack's comes out
 * too big), how much shorter the height looks is the stack's.
 */
fun BiggestPlate.stackTilt(): PlateTilt? = stack?.let {
    val height = PlateTiltCalculator.compute(it.a, it.b, Math.toDegrees(it.rotation))?.verticalFactor ?: 1.0
    PlateTilt(Math.toDegrees(acos(centredAt(0.0 to 0.0).shortestToLongest)), height)
}

/** Why the app isn't sure about the plate. The numbers are then estimates. */
enum class PlateWarning { OUT_OF_PICTURE, HIDDEN, UNSURE }

/**
 * Null = sure. [outlines] = [plate] on every frame where it was followed, [shown] = on the pictures the user sees
 * (video px). An outline drawn [byHand] is right by definition, but a plate that leaves the picture isn't measured whole.
 * A stack fits all frames together, so the oval it replaced and the taps don't make its size unsure.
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
        plate.stack != null -> null
        plate.seenAllRound < PlateFinder.SURE_SEEN || !foundAtEveryTap -> PlateWarning.UNSURE
        else -> null
    }
}

/** A plate may touch the picture's edge on this share of the frames. */
private const val MAX_CUT_OFF = 0.1
