package com.saiyanstrong.presentation.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType

/** A coloured bar on the left of a card that is part of a superset. */
@Composable
fun Modifier.supersetBar(isLinked: Boolean): Modifier {
    val color = LocalSaiyanAccent.current
    return if (!isLinked) this else drawWithContent {
        drawContent()
        drawRect(color, size = Size(5.dp.toPx(), size.height))
    }
}

@Composable
fun SupersetLabel() = Text("Superset", style = SaiyanType.Small, color = LocalSaiyanAccent.current)
