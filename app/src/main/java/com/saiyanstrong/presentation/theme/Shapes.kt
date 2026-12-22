package com.saiyanstrong.presentation.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Cards: top-right and bottom-left corners clipped, like an armor plate or a scouter lens. */
val ArmorShape = CutCornerShape(topStart = 0.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 14.dp)
/** Smaller armor cut for tiles inside a card. */
val ArmorShapeSmall = CutCornerShape(topStart = 0.dp, topEnd = 8.dp, bottomEnd = 0.dp, bottomStart = 8.dp)
/** Buttons. */
val ButtonShape = RoundedCornerShape(10.dp)
/** Chips, inputs, small tags. */
val ChipShape = RoundedCornerShape(8.dp)

val SaiyanShapes = Shapes(
    extraSmall = ChipShape,
    small = ChipShape,
    medium = ArmorShapeSmall,
    large = ArmorShape,
    extraLarge = RoundedCornerShape(20.dp),
)
