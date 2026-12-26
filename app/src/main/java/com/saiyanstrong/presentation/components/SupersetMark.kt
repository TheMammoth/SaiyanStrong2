package com.saiyanstrong.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** A thick line on the left of a card that is part of a superset. */
@Composable
fun Modifier.supersetBar(isLinked: Boolean): Modifier {
    val color = LocalManga.current.ink
    return if (!isLinked) this else drawWithContent {
        drawContent()
        drawRect(color, size = Size(5.dp.toPx(), size.height))
    }
}

@Composable
fun SupersetLabel() = FitText("SUPERSET", SaiyanType.Title, LocalManga.current.ink)
