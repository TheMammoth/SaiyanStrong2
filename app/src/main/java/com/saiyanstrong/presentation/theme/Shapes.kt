package com.saiyanstrong.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Manga panels have straight corners. */
private val Square = RoundedCornerShape(0.dp)
val ArmorShape = Square
val ArmorShapeSmall = Square
val ButtonShape = Square
val ChipShape = Square

/** Which end of a panel's top edge is higher. */
enum class Slant { RIGHT, LEFT, NONE }

/** The top edge drops this much, whatever the height of the panel. The content starts below it. */
val SlantDrop = 10.dp

/** A panel with a slanted top edge. Sides and bottom stay straight. */
data class SlantShape(val slant: Slant) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val drop = with(density) { SlantDrop.toPx() }.coerceAtMost(size.height)
        return Outline.Generic(Path().apply {
            moveTo(0f, if (slant == Slant.RIGHT) drop else 0f)
            lineTo(size.width, if (slant == Slant.LEFT) drop else 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        })
    }
}

val SaiyanShapes = Shapes(extraSmall = Square, small = Square, medium = Square, large = Square, extraLarge = Square)
