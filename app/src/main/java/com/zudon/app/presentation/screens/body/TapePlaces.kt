package com.zudon.app.presentation.screens.body

import androidx.compose.ui.geometry.Offset
import com.zudon.app.domain.util.BodyField
import com.zudon.app.presentation.components.HeroStroke

// Where the tape goes for each measurement, from docs/fixes/preview.html. The floor is y 0, up is minus; he is 189 high.
// Change places here; how they are drawn is in `TapePainter.kt`.

/** The part of the drawing that is shown: its middle, and how much of the height. */
internal data class TapeView(val x: Float, val y: Float, val height: Float)

internal sealed interface TapeMark {
    /** From the floor up to [point], with the tape next to him. */
    data class FromFloor(val point: Offset, val tapeX: Float = 74f) : TapeMark
    /** Along the arm, from one point to the other. */
    data class AlongArm(val from: Offset, val to: Offset) : TapeMark
    /** From the side: he goes down first, then from the floor to the hip. */
    data class SquatDepth(val tapeX: Float) : TapeMark
    /** From the side: he goes down first, then from the ankle to the knee along the floor. */
    data class KneeTravel(val tapeY: Float) : TapeMark
    /** The heel at its lowest and highest, the ball of the foot on a step. */
    data class CalfRange(val lowY: Float, val highY: Float, val tapeX: Float) : TapeMark
    data class FootLever(val heelX: Float, val toeX: Float, val tapeY: Float) : TapeMark
    /** The hand with the arm hanging, then bent. */
    data class CurlRange(val tapeX: Float) : TapeMark
}

internal data class TapePlace(val mark: TapeMark, val view: TapeView)

private val WholeBody = TapeView(14f, -96f, 214f)
/** He stands before he squats, so his head needs its room too. */
private val ManFromTheSide = TapeView(4f, -94f, 214f)
private val Shoulder = Offset(39f, -145f)
private val Elbow = Offset(49f, -107f)
private val Wrist = Offset(50f, -79f)

/** Null = nothing to measure with a tape. */
internal fun tapePlaceOf(field: BodyField): TapePlace? = when (field) {
    BodyField.HEIGHT -> TapePlace(TapeMark.FromFloor(Offset(0f, -189f)), WholeBody)
    BodyField.BODYWEIGHT -> null
    BodyField.KNEE_HEIGHT -> TapePlace(TapeMark.FromFloor(Offset(25f, -46f)), WholeBody)
    BodyField.HIP_HEIGHT -> TapePlace(TapeMark.FromFloor(Offset(23f, -88f)), WholeBody)
    BodyField.SQUAT_HIP -> TapePlace(TapeMark.SquatDepth(tapeX = -58f), ManFromTheSide)
    BodyField.KNEE_TRAVEL -> TapePlace(TapeMark.KneeTravel(tapeY = -1f), ManFromTheSide)
    BodyField.KNUCKLE_HEIGHT -> TapePlace(TapeMark.FromFloor(Offset(45f, -68f)), WholeBody)
    BodyField.SHOULDER_HEIGHT -> TapePlace(TapeMark.FromFloor(Offset(37f, -146f)), WholeBody)
    BodyField.UPPER_ARM -> TapePlace(TapeMark.AlongArm(Shoulder, Elbow), TapeView(34f, -112f, 92f))
    BodyField.FOREARM -> TapePlace(TapeMark.AlongArm(Elbow, Wrist), TapeView(42f, -92f, 84f))
    BodyField.CALF_RANGE -> TapePlace(TapeMark.CalfRange(lowY = 7f, highY = -24f, tapeX = -40f), TapeView(2f, -34f, 104f))
    BodyField.FOOT_LEVER -> TapePlace(TapeMark.FootLever(heelX = -13.5f, toeX = 23f, tapeY = 8f), TapeView(7f, -16f, 66f))
    BodyField.CURL_RANGE -> TapePlace(TapeMark.CurlRange(tapeX = 50f), TapeView(8f, -104f, 170f))
}

/** He stands with hanging arms, seen from the front. */
internal val FrontFigure = listOf(
    HeroStroke.Line(11f, -84f, 17f, -46f, 24f), HeroStroke.Line(17f, -46f, 19f, -8f, 15f), HeroStroke.Line(19f, -4f, 29f, -3f, 9f),
    HeroStroke.Line(-11f, -84f, -17f, -46f, 24f), HeroStroke.Line(-17f, -46f, -19f, -8f, 15f), HeroStroke.Line(-19f, -4f, -29f, -3f, 9f),
    HeroStroke.Line(31f, -138f, 42f, -106f, 17f), HeroStroke.Line(42f, -106f, 45f, -78f, 12f), HeroStroke.Oval(45f, -70f, 7f, 8f),
    HeroStroke.Line(-31f, -138f, -42f, -106f, 17f), HeroStroke.Line(-42f, -106f, -45f, -78f, 12f), HeroStroke.Oval(-45f, -70f, 7f, 8f),
    HeroStroke.Shape("M-37-141Q-34-152-12-155L-8-164H8L12-155Q34-152 37-141L30-116Q24-100 21-84H-21Q-24-100-30-116Z"),
    HeroStroke.Oval(0f, -174f, 12.5f, 15f)
)

/** The lower leg and the foot for the foot lever, from the side. */
internal val FootFigure = listOf(
    HeroStroke.Line(0f, -14f, 2f, -70f, 17f), HeroStroke.Line(-7f, -6f, 0f, -14f, 12f), HeroStroke.Line(-7f, -6f, 22f, -6f, 11f),
    HeroStroke.Line(0f, -14f, 22f, -7f, 12f), HeroStroke.Line(22f, -5f, 34f, -4f, 8f)
)

/** Seen from the side: how far each part leans forward from straight up, in radians. */
internal data class SidePose(val shin: Float, val thigh: Float, val back: Float, val upperArm: Float, val forearm: Float) {
    /** The pose on the way to [other]: 0 = this one, 1 = the other. */
    fun towards(other: SidePose, share: Float) = SidePose(
        mix(shin, other.shin, share), mix(thigh, other.thigh, share), mix(back, other.back, share),
        mix(upperArm, other.upperArm, share), mix(forearm, other.forearm, share)
    )
}

internal val ArmHanging = SidePose(0f, 0f, 0f, 3.14f, 3.05f)
internal val ArmBent = SidePose(0f, 0f, 0f, 3f, 0.45f)
internal val BeforeSquat = SidePose(0f, 0f, 0.05f, 3.5f, 0.35f)
internal val SquatBottom = SidePose(0.52f, -1.42f, 0.66f, 3.5f, 0.35f)

internal fun mix(from: Float, to: Float, share: Float) = from + (to - from) * share
