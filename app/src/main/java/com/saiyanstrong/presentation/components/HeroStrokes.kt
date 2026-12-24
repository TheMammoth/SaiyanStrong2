package com.saiyanstrong.presentation.components

import com.saiyanstrong.domain.util.HeroPose

// The drawings of docs/manga/hero/*.svg. Units: 240 wide (x from -120), 255 high (y from -250).

internal sealed interface HeroStroke {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float) : HeroStroke
    /** [detail] = drawn in the outline colour on top of the figure (the rings on a plate). [strokeWidth] 0 = filled. */
    data class Oval(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val strokeWidth: Float = 0f, val detail: Boolean = false) : HeroStroke
    data class Box(val x: Float, val y: Float, val width: Float, val height: Float) : HeroStroke
    data class Shape(val path: String) : HeroStroke
}

private val SQUAT = listOf(
    HeroStroke.Line(15f, -60f, 50f, -66f, 27f),
    HeroStroke.Line(50f, -64f, 38f, -10f, 17f),
    HeroStroke.Line(38f, -5f, 52f, -4f, 10f),
    HeroStroke.Line(31f, -130f, 52f, -108f, 18f),
    HeroStroke.Line(52f, -108f, 52f, -140f, 13f),
    HeroStroke.Line(-15f, -60f, -50f, -66f, 27f),
    HeroStroke.Line(-50f, -64f, -38f, -10f, 17f),
    HeroStroke.Line(-38f, -5f, -52f, -4f, 10f),
    HeroStroke.Line(-31f, -130f, -52f, -108f, 18f),
    HeroStroke.Line(-52f, -108f, -52f, -140f, 13f),
    HeroStroke.Shape("M-39-132Q-36-144-13-147L-8-156H8L13-147Q36-144 39-132L31-104Q25-84 24-62H-24Q-25-84-31-104Z"),
    HeroStroke.Oval(0f, -166f, 12.5f, 15f),
    HeroStroke.Line(-112f, -143f, 112f, -143f, 5f),
    HeroStroke.Box(74f, -175f, 8f, 64f),
    HeroStroke.Box(84f, -175f, 8f, 64f),
    HeroStroke.Box(94f, -165f, 8f, 44f),
    HeroStroke.Box(-82f, -175f, 8f, 64f),
    HeroStroke.Box(-92f, -175f, 8f, 64f),
    HeroStroke.Box(-102f, -165f, 8f, 44f),
)

private val BENCH = listOf(
    HeroStroke.Line(-72f, -52f, 56f, -52f, 13f),
    HeroStroke.Line(-56f, -50f, -56f, -3f, 7f),
    HeroStroke.Line(38f, -50f, 38f, -3f, 7f),
    HeroStroke.Line(-70f, -3f, -42f, -3f, 6f),
    HeroStroke.Line(24f, -3f, 52f, -3f, 6f),
    HeroStroke.Oval(46f, -186f, 8f, 27f),
    HeroStroke.Oval(38f, -184f, 9f, 30f),
    HeroStroke.Line(56f, -188f, -78f, -150f, 5f),
    HeroStroke.Line(-14f, -84f, 4f, -172f, 16f),
    HeroStroke.Line(34f, -76f, 76f, -92f, 23f),
    HeroStroke.Line(76f, -92f, 82f, -10f, 15f),
    HeroStroke.Line(82f, -5f, 98f, -4f, 10f),
    HeroStroke.Shape("M-52-66Q-50-104-18-104Q18-100 44-86L42-66Z"),
    HeroStroke.Oval(-70f, -75f, 15f, 12.5f),
    HeroStroke.Line(-32f, -86f, -46f, -158f, 20f),
    HeroStroke.Oval(-70f, -152f, 14f, 46f),
    HeroStroke.Oval(-70f, -152f, 10f, 37f, strokeWidth = 2f, detail = true),
    HeroStroke.Oval(-84f, -148f, 14f, 46f),
    HeroStroke.Oval(-84f, -148f, 14f, 46f, strokeWidth = 2.5f, detail = true),
    HeroStroke.Oval(-84f, -148f, 9.5f, 34f, strokeWidth = 2f, detail = true),
    HeroStroke.Oval(-84f, -148f, 4f, 10f, detail = true),
)

private val DEADLIFT = listOf(
    HeroStroke.Line(11f, -84f, 21f, -46f, 25f),
    HeroStroke.Line(21f, -46f, 25f, -8f, 16f),
    HeroStroke.Line(25f, -4f, 34f, -3f, 9f),
    HeroStroke.Line(31f, -137f, 39f, -106f, 18f),
    HeroStroke.Line(39f, -106f, 36f, -74f, 13f),
    HeroStroke.Line(-11f, -84f, -21f, -46f, 25f),
    HeroStroke.Line(-21f, -46f, -25f, -8f, 16f),
    HeroStroke.Line(-25f, -4f, -34f, -3f, 9f),
    HeroStroke.Line(-31f, -137f, -39f, -106f, 18f),
    HeroStroke.Line(-39f, -106f, -36f, -74f, 13f),
    HeroStroke.Shape("M-37-141Q-34-152-12-155L-8-164H8L12-155Q34-152 37-141L30-116Q24-100 21-84H-21Q-24-100-30-116Z"),
    HeroStroke.Oval(0f, -174f, 12.5f, 15f),
    HeroStroke.Line(-112f, -70f, 112f, -70f, 5f),
    HeroStroke.Box(74f, -102f, 8f, 64f),
    HeroStroke.Box(84f, -102f, 8f, 64f),
    HeroStroke.Box(94f, -92f, 8f, 44f),
    HeroStroke.Box(-82f, -102f, 8f, 64f),
    HeroStroke.Box(-92f, -102f, 8f, 64f),
    HeroStroke.Box(-102f, -92f, 8f, 44f),
)

private val OVERHEAD_PRESS = listOf(
    HeroStroke.Line(10f, -84f, 17f, -46f, 25f),
    HeroStroke.Line(17f, -46f, 19f, -8f, 16f),
    HeroStroke.Line(19f, -4f, 28f, -3f, 9f),
    HeroStroke.Line(30f, -138f, 54f, -150f, 18f),
    HeroStroke.Line(54f, -150f, 43f, -192f, 13f),
    HeroStroke.Line(-10f, -84f, -17f, -46f, 25f),
    HeroStroke.Line(-17f, -46f, -19f, -8f, 16f),
    HeroStroke.Line(-19f, -4f, -28f, -3f, 9f),
    HeroStroke.Line(-30f, -138f, -54f, -150f, 18f),
    HeroStroke.Line(-54f, -150f, -43f, -192f, 13f),
    HeroStroke.Shape("M-37-141Q-34-152-12-155L-8-164H8L12-155Q34-152 37-141L30-116Q24-100 21-84H-21Q-24-100-30-116Z"),
    HeroStroke.Oval(0f, -173f, 12.5f, 14f),
    HeroStroke.Line(-112f, -197f, 112f, -197f, 5f),
    HeroStroke.Box(74f, -229f, 8f, 64f),
    HeroStroke.Box(84f, -229f, 8f, 64f),
    HeroStroke.Box(94f, -219f, 8f, 44f),
    HeroStroke.Box(-82f, -229f, 8f, 64f),
    HeroStroke.Box(-92f, -229f, 8f, 64f),
    HeroStroke.Box(-102f, -219f, 8f, 44f),
)

private val PRESS = listOf(
    HeroStroke.Line(11f, -84f, 21f, -46f, 25f),
    HeroStroke.Line(21f, -46f, 25f, -8f, 16f),
    HeroStroke.Line(25f, -4f, 34f, -3f, 9f),
    HeroStroke.Line(29f, -139f, 47f, -166f, 18f),
    HeroStroke.Line(47f, -166f, 43f, -204f, 13f),
    HeroStroke.Line(-11f, -84f, -21f, -46f, 25f),
    HeroStroke.Line(-21f, -46f, -25f, -8f, 16f),
    HeroStroke.Line(-25f, -4f, -34f, -3f, 9f),
    HeroStroke.Line(-29f, -139f, -47f, -166f, 18f),
    HeroStroke.Line(-47f, -166f, -43f, -204f, 13f),
    HeroStroke.Shape("M-37-141Q-34-152-12-155L-8-164H8L12-155Q34-152 37-141L30-116Q24-100 21-84H-21Q-24-100-30-116Z"),
    HeroStroke.Oval(0f, -174f, 12.5f, 15f),
    HeroStroke.Line(-112f, -208f, 112f, -208f, 5f),
    HeroStroke.Box(74f, -240f, 8f, 64f),
    HeroStroke.Box(84f, -240f, 8f, 64f),
    HeroStroke.Box(94f, -230f, 8f, 44f),
    HeroStroke.Box(-82f, -240f, 8f, 64f),
    HeroStroke.Box(-92f, -240f, 8f, 64f),
    HeroStroke.Box(-102f, -230f, 8f, 44f),
)

/** For every other exercise (rows, curls, pushdowns): a plate, seen from the side. */
private val PLATE = listOf(
    HeroStroke.Oval(0f, -122f, 92f, 92f),
    HeroStroke.Oval(0f, -122f, 76f, 76f, strokeWidth = 4f, detail = true),
    HeroStroke.Oval(0f, -122f, 34f, 34f, strokeWidth = 4f, detail = true),
    HeroStroke.Oval(0f, -122f, 11f, 11f, detail = true),
)

internal fun strokesOf(pose: HeroPose): List<HeroStroke> = when (pose) {
    HeroPose.SQUAT -> SQUAT
    HeroPose.BENCH -> BENCH
    HeroPose.DEADLIFT -> DEADLIFT
    HeroPose.OVERHEAD_PRESS -> OVERHEAD_PRESS
    HeroPose.PRESS -> PRESS
    HeroPose.PLATE -> PLATE
}
