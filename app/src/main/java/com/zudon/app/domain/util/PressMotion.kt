package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.RomResult
import kotlin.math.roundToInt

/** [body] doing a press. Without a [figure] (its file is broken) there's no man, only the page. [appWay] = the distance the app uses, for "Me". */
fun pressMotion(body: BodyLengths, lift: LiftType, figure: PressFigure?, gripCm: Double? = null, appWay: RomResult? = null) = BodyMotion(
    barTravelCm = null, ticks = TurnedMan.ticks(lift), press = figure?.let { PressMan(it, body.pressLengths(gripCm)) }, appWay = appWay
)

/** These lengths next to the drawn man's. Each one is brought to its slider's range, only for the drawing. */
internal fun BodyLengths.pressLengths(gripCm: Double? = null) = PressLengths(
    thigh = Limb.THIGH.drawn(thighCm / heightCm), shin = Limb.SHIN.drawn(shinCm / heightCm), torso = Limb.BACK.drawn(torsoCm / heightCm),
    upperArm = Limb.UPPER_ARM.drawn(upperArmCm / heightCm), forearm = Limb.FOREARM.drawn(forearmCm / heightCm),
    shoulder = Limb.SHOULDER_WIDTH.drawn(shoulderHalf), hip = Limb.HIP_WIDTH.drawn(hipHalf), foot = Limb.FOOT.drawn(footShare * Limb.FOOT.balanced),
    heightCm = heightCm, gripCm = gripCm
)

/** The three numbers under a press. */
data class PressNumbers(
    val wayCm: Double, val isWayEstimated: Boolean,
    val gripCm: Double, val isGripEstimated: Boolean,
    /** In the shown moment, always an estimate. */
    val barToShoulderCm: Int
)

/** Null when no man is there. */
fun BodyMotion.pressNumbers(frame: Int): PressNumbers? = press?.let { man ->
    PressNumbers(
        wayCm = appWay?.romCm ?: man.wayCm.roundToInt().toDouble(), isWayEstimated = appWay?.estimated ?: true,
        gripCm = man.lengths.gripCm ?: man.gripCm.roundToInt().toDouble(), isGripEstimated = man.lengths.gripCm == null,
        barToShoulderCm = man.barToShoulderCm(frame).roundToInt()
    )
}
