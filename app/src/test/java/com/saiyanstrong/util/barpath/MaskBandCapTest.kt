package com.saiyanstrong.util.barpath

import org.junit.Assert.assertEquals
import org.junit.Test

class MaskBandCapTest {
    @Test
    fun `big plate band is capped so background stays usable`() {
        // 45 cm plate ≈ 34% of a 1000 px frame → radius 170 → 3 diameters would be 1020 px.
        assertEquals(200 to 800, maskBand(1000, 500.0, 170.0))
    }
}
