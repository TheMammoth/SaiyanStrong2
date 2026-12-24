package com.saiyanstrong.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Manga panels have straight corners. */
private val Square = RoundedCornerShape(0.dp)
val ArmorShape = Square
val ArmorShapeSmall = Square
val ButtonShape = Square
val ChipShape = Square

/** Which end of a panel's top edge is higher. The box itself is drawn by `Modifier.cutBox`. */
enum class Slant { RIGHT, LEFT, NONE }

val SaiyanShapes = Shapes(extraSmall = Square, small = Square, medium = Square, large = Square, extraLarge = Square)
