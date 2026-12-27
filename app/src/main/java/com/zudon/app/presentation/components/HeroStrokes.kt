package com.zudon.app.presentation.components

// The drawings of docs/manga/hero/*.svg. Units: 240 wide (x from -120), 255 high (y from -250).

internal sealed interface HeroStroke {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float) : HeroStroke
    /** [detail] = drawn in the outline colour on top of the figure (the rings on a plate). [strokeWidth] 0 = filled. */
    data class Oval(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val strokeWidth: Float = 0f, val detail: Boolean = false) : HeroStroke
    data class Box(val x: Float, val y: Float, val width: Float, val height: Float) : HeroStroke
    data class Shape(val path: String) : HeroStroke
}

/** The lifter of the eight levels, bar locked out. */
internal val PressFigure = listOf(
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

/** For an exercise without a drawing: a plate, seen from the side. */
internal val PlateStrokes = listOf(
    HeroStroke.Oval(0f, -122f, 92f, 92f),
    HeroStroke.Oval(0f, -122f, 76f, 76f, strokeWidth = 4f, detail = true),
    HeroStroke.Oval(0f, -122f, 34f, 34f, strokeWidth = 4f, detail = true),
    HeroStroke.Oval(0f, -122f, 11f, 11f, detail = true),
)
