package com.zudon.app.presentation.components

import com.zudon.app.domain.util.Animal

// The animals of docs/fixes/preview.html: feet at y 0, looking right. Change a drawing here; the weights are in `LiftedAnimal.kt`.

internal sealed interface AnimalStroke {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float) : AnimalStroke
    data class Oval(val x: Float, val y: Float, val radiusX: Float, val radiusY: Float) : AnimalStroke
    /** Only its line, a little turned. */
    data class Ring(val x: Float, val y: Float, val radiusX: Float, val radiusY: Float) : AnimalStroke
    data class Curve(val path: String) : AnimalStroke
    /** [isLight] = in the colour of the paper, like a tusk. */
    data class Corners(val points: List<Pair<Float, Float>>, val isLight: Boolean = false) : AnimalStroke
}

/** [details] are drawn on top of the [body], in the other colour. The shift puts his weight over the lifter's hands. */
internal class AnimalDrawing(val body: List<AnimalStroke>, val details: List<AnimalStroke>, val shiftX: Float = 0f, val shiftY: Float = 0f)

internal fun drawingOf(animal: Animal): AnimalDrawing = when (animal) {
    Animal.POLAR_BEAR -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Line(-30f, -34f, -32f, -9f, 21f), AnimalStroke.Line(-10f, -30f, -10f, -9f, 19f),
            AnimalStroke.Line(24f, -34f, 24f, -9f, 20f), AnimalStroke.Line(40f, -32f, 42f, -9f, 18f), AnimalStroke.Oval(-6f, -48f, 46f, 26f),
            AnimalStroke.Oval(24f, -52f, 28f, 25f), AnimalStroke.Line(38f, -56f, 58f, -60f, 26f), AnimalStroke.Oval(60f, -61f, 15f, 13f),
            AnimalStroke.Line(66f, -58f, 77f, -56f, 11f), AnimalStroke.Oval(52f, -74f, 5f, 5f), AnimalStroke.Oval(-50f, -52f, 6f, 5f)
        ),
        details = listOf(
            AnimalStroke.Oval(81f, -58f, 4f, 3.4f), AnimalStroke.Oval(66f, -64f, 2.2f, 2.2f)
        )
    )
    Animal.HORSE -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Line(-30f, -60f, -38f, -34f, 13f), AnimalStroke.Line(-38f, -34f, -34f, -4f, 7f),
            AnimalStroke.Line(-22f, -56f, -20f, -30f, 11f), AnimalStroke.Line(-20f, -30f, -22f, -4f, 7f),
            AnimalStroke.Line(22f, -56f, 20f, -30f, 10f), AnimalStroke.Line(20f, -30f, 20f, -4f, 7f),
            AnimalStroke.Line(30f, -58f, 40f, -34f, 9f), AnimalStroke.Line(40f, -34f, 36f, -10f, 7f), AnimalStroke.Oval(-26f, -68f, 18f, 18f),
            AnimalStroke.Oval(0f, -66f, 34f, 17f), AnimalStroke.Oval(24f, -69f, 15f, 17f), AnimalStroke.Line(28f, -76f, 48f, -104f, 19f),
            AnimalStroke.Line(48f, -107f, 70f, -92f, 14f), AnimalStroke.Line(45f, -112f, 43f, -122f, 5f),
            AnimalStroke.Line(52f, -112f, 52f, -121f, 5f), AnimalStroke.Line(-42f, -74f, -56f, -50f, 9f),
            AnimalStroke.Line(-56f, -50f, -56f, -26f, 7f)
        ),
        details = listOf(
            AnimalStroke.Line(36f, -108f, 18f, -82f, 3f), AnimalStroke.Oval(57f, -103f, 2f, 2f)
        )
    )
    Animal.GIRAFFE -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Line(-28f, -68f, -33f, -36f, 11f), AnimalStroke.Line(-33f, -36f, -30f, -4f, 7f),
            AnimalStroke.Line(-18f, -66f, -17f, -34f, 9f), AnimalStroke.Line(-17f, -34f, -18f, -4f, 7f),
            AnimalStroke.Line(16f, -68f, 17f, -36f, 9f), AnimalStroke.Line(17f, -36f, 16f, -4f, 7f),
            AnimalStroke.Line(24f, -70f, 29f, -36f, 9f), AnimalStroke.Line(29f, -36f, 28f, -4f, 7f), AnimalStroke.Oval(-12f, -74f, 24f, 16f),
            AnimalStroke.Oval(10f, -79f, 20f, 18f), AnimalStroke.Line(18f, -86f, 38f, -146f, 16f),
            AnimalStroke.Line(38f, -150f, 58f, -142f, 12f), AnimalStroke.Line(36f, -154f, 34f, -165f, 4f),
            AnimalStroke.Line(42f, -155f, 42f, -166f, 4f), AnimalStroke.Line(-34f, -80f, -44f, -54f, 4f)
        ),
        details = listOf(
            AnimalStroke.Oval(-20f, -76f, 6f, 5f), AnimalStroke.Oval(-5f, -81f, 6f, 5f), AnimalStroke.Oval(-6f, -68f, 5f, 4f),
            AnimalStroke.Oval(10f, -86f, 6f, 5f), AnimalStroke.Oval(10f, -72f, 5f, 5f), AnimalStroke.Oval(23f, -94f, 4.5f, 5.5f),
            AnimalStroke.Oval(26f, -108f, 3.6f, 5f), AnimalStroke.Oval(32f, -121f, 3.4f, 4.6f), AnimalStroke.Oval(36f, -134f, 2.8f, 4f),
            AnimalStroke.Oval(45f, -150f, 1.9f, 1.9f)
        )
    )
    Animal.RHINOCEROS -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Line(-36f, -34f, -38f, -9f, 20f), AnimalStroke.Line(-16f, -30f, -14f, -9f, 18f),
            AnimalStroke.Line(22f, -34f, 20f, -9f, 19f), AnimalStroke.Line(36f, -32f, 40f, -9f, 18f), AnimalStroke.Oval(-20f, -52f, 38f, 29f),
            AnimalStroke.Oval(18f, -54f, 34f, 30f), AnimalStroke.Line(44f, -52f, 72f, -36f, 27f), AnimalStroke.Line(72f, -36f, 82f, -33f, 18f),
            AnimalStroke.Line(44f, -72f, 42f, -84f, 8f), AnimalStroke.Corners(listOf(72f to -46f, 84f to -46f, 92f to -72f)),
            AnimalStroke.Corners(listOf(60f to -54f, 70f to -52f, 69f to -68f)), AnimalStroke.Line(-56f, -58f, -62f, -40f, 4f)
        ),
        details = listOf(
            AnimalStroke.Oval(66f, -46f, 2.2f, 2.2f), AnimalStroke.Line(32f, -78f, 38f, -34f, 2f)
        )
    )
    Animal.ELEPHANT -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Line(-38f, -46f, -38f, -10f, 23f), AnimalStroke.Line(-14f, -42f, -14f, -10f, 21f),
            AnimalStroke.Line(18f, -46f, 18f, -10f, 22f), AnimalStroke.Line(38f, -44f, 40f, -10f, 20f),
            AnimalStroke.Oval(-12f, -72f, 47f, 36f), AnimalStroke.Oval(18f, -74f, 36f, 34f), AnimalStroke.Oval(50f, -90f, 25f, 25f),
            AnimalStroke.Line(68f, -84f, 80f, -54f, 17f), AnimalStroke.Line(80f, -54f, 80f, -28f, 12f),
            AnimalStroke.Line(80f, -28f, 92f, -22f, 8f), AnimalStroke.Line(-56f, -80f, -64f, -48f, 5f),
            AnimalStroke.Corners(listOf(78f to -70f, 82f to -74f, 104f to -70f, 103f to -66f), isLight = true)
        ),
        details = listOf(
            AnimalStroke.Ring(34f, -86f, 17f, 24f), AnimalStroke.Oval(62f, -95f, 2.4f, 2.4f)
        )
    )
    Animal.T_REX -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Line(-10f, -62f, 8f, -38f, 25f), AnimalStroke.Line(8f, -38f, -6f, -20f, 13f),
            AnimalStroke.Line(-6f, -20f, 2f, -5f, 11f), AnimalStroke.Line(2f, -4f, 18f, -4f, 8f),
            AnimalStroke.Line(-16f, -62f, -22f, -36f, 20f), AnimalStroke.Line(-22f, -36f, -34f, -20f, 11f),
            AnimalStroke.Line(-34f, -20f, -28f, -5f, 10f), AnimalStroke.Line(-28f, -4f, -14f, -4f, 7f), AnimalStroke.Oval(-4f, -76f, 32f, 19f),
            AnimalStroke.Line(-24f, -76f, -62f, -84f, 22f), AnimalStroke.Line(-62f, -84f, -92f, -78f, 12f),
            AnimalStroke.Line(-92f, -78f, -112f, -66f, 6f), AnimalStroke.Line(18f, -82f, 36f, -108f, 24f),
            AnimalStroke.Line(36f, -118f, 66f, -116f, 24f), AnimalStroke.Line(38f, -104f, 62f, -102f, 10f),
            AnimalStroke.Line(24f, -72f, 34f, -64f, 6f), AnimalStroke.Line(34f, -64f, 40f, -68f, 4f)
        ),
        details = listOf(
            AnimalStroke.Line(46f, -106f, 76f, -106f, 2.6f), AnimalStroke.Oval(46f, -122f, 2.6f, 2.6f)
        ),
        shiftX = 14f
    )
    Animal.HUMPBACK_WHALE -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Curve("M-104-52Q-62-86 10-86Q84-84 104-52Q88-22 26-22Q-50-24-104-52Z"),
            AnimalStroke.Curve("M-98-52Q-122-66-140-84Q-122-88-112-76Q-104-88-90-90Q-94-66-96-52Z"),
            AnimalStroke.Curve("M40-34Q24-14 0-13Q8-26 20-38Z"), AnimalStroke.Curve("M-26-82Q-32-94-42-94Q-38-84-38-78Z")
        ),
        details = listOf(
            AnimalStroke.Line(56f, -28f, 98f, -46f, 2f), AnimalStroke.Line(46f, -26f, 88f, -36f, 2f), AnimalStroke.Oval(80f, -58f, 2.6f, 2.6f)
        ),
        shiftY = 22f
    )
    Animal.BLUE_WHALE -> AnimalDrawing(
        body = listOf(
            AnimalStroke.Curve("M-112-48Q-60-74 20-76Q100-76 118-48Q100-24 24-22Q-60-26-112-48Z"),
            AnimalStroke.Curve("M-106-48Q-128-60-146-76Q-126-82-118-70Q-110-82-96-84Q-100-60-102-48Z"),
            AnimalStroke.Curve("M44-32Q34-10 16-6Q22-20 26-34Z"), AnimalStroke.Curve("M-60-64Q-66-72-72-72Q-70-66-70-60Z")
        ),
        details = listOf(
            AnimalStroke.Line(62f, -26f, 112f, -42f, 2f), AnimalStroke.Line(52f, -24f, 104f, -34f, 2f),
            AnimalStroke.Line(58f, -30f, 114f, -48f, 2f), AnimalStroke.Oval(88f, -54f, 2.4f, 2.4f)
        ),
        shiftY = 20f
    )
}
