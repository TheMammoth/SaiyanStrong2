package com.saiyanstrong.presentation.theme

import androidx.compose.ui.graphics.toArgb
import com.saiyanstrong.domain.model.SaiyanStage
import org.junit.Assert.assertEquals
import org.junit.Test

/** A saved video must look the same whatever happens to the app's theme. */
class VideoColorsTest {
    private fun hex(argb: Int) = "%08X".format(argb)

    @Test
    fun `the colours over a video never change`() {
        assertEquals("FF14080B", hex(VideoColors.Dark.toArgb()))
        assertEquals("FFF7EDE4", hex(VideoColors.Light.toArgb()))
        assertEquals("FFB59A92", hex(VideoColors.Muted.toArgb()))
        assertEquals("FFFFC83D", hex(VideoColors.Gold.toArgb()))
        assertEquals("FFFF7A1A", hex(VideoColors.Orange.toArgb()))
        assertEquals("FF5CFF8A", hex(VideoColors.Green.toArgb()))
        assertEquals("FFFF4D4D", hex(VideoColors.Red.toArgb()))
    }

    @Test
    fun `the dot follows the stage`() {
        val expected = mapOf(
            SaiyanStage.BASE to "FFCFE3FF", SaiyanStage.SSJ1 to "FFFFC83D", SaiyanStage.SSJ2 to "FFFFC83D",
            SaiyanStage.SSJ3 to "FFFFC83D", SaiyanStage.SSJ_GOD to "FFFF3D5A", SaiyanStage.ULTRA to "FFD9DDE6"
        )
        SaiyanStage.entries.forEach { assertEquals(expected[it], hex(VideoColors.accentFor(it).toArgb())) }
    }
}
