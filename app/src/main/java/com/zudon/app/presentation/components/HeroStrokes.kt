package com.zudon.app.presentation.components

// The drawings of docs/manga/hero/*.svg. Units: 240 wide (x from -120), 255 high (y from -250).

internal sealed interface HeroStroke {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float) : HeroStroke
    /** [detail] = drawn in the outline colour on top of the figure (the rings on a plate). [strokeWidth] 0 = filled. */
    data class Oval(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val strokeWidth: Float = 0f, val detail: Boolean = false) : HeroStroke
    data class Shape(val path: String) : HeroStroke
}

/** For an exercise without a drawing: a plate, seen from the side. */
internal val PlateStrokes = listOf(
    HeroStroke.Oval(0f, -122f, 92f, 92f),
    HeroStroke.Oval(0f, -122f, 76f, 76f, strokeWidth = 4f, detail = true),
    HeroStroke.Oval(0f, -122f, 34f, 34f, strokeWidth = 4f, detail = true),
    HeroStroke.Oval(0f, -122f, 11f, 11f, detail = true),
)
