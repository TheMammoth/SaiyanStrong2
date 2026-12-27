package com.zudon.app.presentation.screens.recaps.opening

import com.zudon.app.domain.model.OpeningWall
import kotlin.math.min

/**
 * The sizes of an opening on a screen, a share picture or a video of [widthPx] × [heightPx]. Everything is drawn in units: the short side
 * is 720, as in docs/opening/preview.html. A panel takes nearly the whole short side and two thirds of the long one.
 */
class OpeningLayout(val widthPx: Int, val heightPx: Int) {
    val isWide = widthPx > heightPx
    /** Pixels per unit. */
    val scale = min(widthPx, heightPx) / SHORT_SIDE
    val width = widthPx / scale
    val height = heightPx / scale

    val panelWidth = if (isWide) width * PANEL_LONG_SHARE else PANEL_SHORT_SIDE
    val panelHeight = if (isWide) PANEL_SHORT_SIDE else height * PANEL_LONG_SHARE
    val panelRatio = panelHeight / panelWidth

    /** The page with the letters has units of its own and stands in the middle: ZU over DON, or ZUDON on one line. */
    private val titleWidth = if (isWide) 1_520f else 720f
    private val titleHeight = if (isWide) 860f else 1_280f
    val titleScale = min(width / titleWidth, height / titleHeight)
    val titleLeft = (width - titleWidth * titleScale) / 2
    val titleTop = (height - titleHeight * titleScale) / 2
    val titleMiddle = titleWidth / 2

    fun cellWidth(wall: OpeningWall) = width / wall.columns * CELL_OVERLAP

    companion object {
        private const val SHORT_SIDE = 720f
        private const val PANEL_SHORT_SIDE = 560f
        private const val PANEL_LONG_SHARE = 700f / 1_280f
        private const val CELL_OVERLAP = 1.02f
    }
}
