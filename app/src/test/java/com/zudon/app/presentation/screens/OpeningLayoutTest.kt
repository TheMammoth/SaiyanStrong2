package com.zudon.app.presentation.screens

import com.zudon.app.domain.model.OpeningWall
import com.zudon.app.presentation.screens.recaps.opening.OpeningLayout
import com.zudon.app.presentation.screens.recaps.opening.countedKg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningLayoutTest {
    @Test
    fun `at the size of the preview everything has the sizes of the preview`() {
        val layout = OpeningLayout(720, 1280)
        assertEquals(1f, layout.scale, 0f)
        assertEquals(560f, layout.panelWidth, 0.01f)
        assertEquals(700f, layout.panelHeight, 0.01f)
        assertEquals(1f, layout.titleScale, 0f)
        assertEquals(0f, layout.titleTop, 0f)
    }

    @Test
    fun `the wall fills the height on every phone, upright and on its side`() {
        for ((width, height) in listOf(720 to 1280, 1080 to 2400, 1344 to 2992, 1600 to 2000)) {
            for (isWide in listOf(false, true)) {
                val layout = if (isWide) OpeningLayout(height, width) else OpeningLayout(width, height)
                val wall = if (isWide) OpeningWall(7, 5, emptyList()) else OpeningWall(5, 7, emptyList())
                val cellWidth = layout.cellWidth(wall)
                assertTrue(cellWidth * wall.columns >= layout.width)
                assertTrue(cellWidth * layout.panelRatio * wall.rows >= layout.height)
                assertTrue(layout.titleTop >= -0.01f && layout.titleLeft >= -0.01f)
            }
        }
    }

    @Test
    fun `the number runs up in round steps and ends on the real one`() {
        assertEquals(0.0, countedKg(24_530.0, 0f), 0.0)
        assertEquals(0.0, countedKg(24_530.0, 0.4f) % 100, 0.0)
        assertEquals(24_530.0, countedKg(24_530.0, 1f), 0.0)
        assertTrue(countedKg(45.0, 0.5f) in 1.0..45.0)
    }
}
