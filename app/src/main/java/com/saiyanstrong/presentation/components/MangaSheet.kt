package com.saiyanstrong.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.OnPage

private const val SHEET_LINE_DP = 4f

/** A bottom sheet with a hand-cut top edge. The sides and the bottom are flush with the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaSheet(
    seed: String,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) = OnPage {
    val colors = LocalManga.current
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState, containerColor = colors.panel, shape = SheetShape(seed),
        dragHandle = {
            Box(
                Modifier.fillMaxWidth().height(32.dp).drawWithCache {
                    val line = topEdge(size.width, density, seed).let { (left, right, innerRight, innerLeft) ->
                        Path().apply {
                            moveTo(0f, left.y)
                            lineTo(size.width, right.y)
                            lineTo(size.width, innerRight.y)
                            lineTo(0f, innerLeft.y)
                            close()
                        }
                    }
                    onDrawBehind { drawPath(line, colors.ink) }
                },
                contentAlignment = Alignment.Center
            ) { Box(Modifier.size(width = 54.dp, height = 5.dp).background(colors.ink)) }
        },
        content = content
    )
}

/** Outer left, outer right, inner right, inner left. Only the heights are used. */
private fun topEdge(width: Float, density: Float, seed: String): List<Corner> {
    val box = cutBox(width, 400 * density, density, seed, SHEET_LINE_DP * density)
    return listOf(box.outer[0], box.outer[1], box.inner[1], box.inner[0])
}

private data class SheetShape(val seed: String) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        val (left, right) = topEdge(size.width, density.density, seed)
        return Outline.Generic(Path().apply {
            moveTo(0f, left.y)
            lineTo(size.width, right.y)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        })
    }
}
