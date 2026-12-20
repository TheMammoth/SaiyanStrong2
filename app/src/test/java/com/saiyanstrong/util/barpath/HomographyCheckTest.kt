package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** The camera-homography sanity checks and the in-rep stability warning (pure). */
class HomographyCheckTest {
    private val w = 1000
    private val h = 1800
    private val id = Homography.IDENTITY

    /** Similarity: rotate [deg] and scale [s] about the frame centre, then shift by (tx, ty). */
    private fun similarity(deg: Double = 0.0, s: Double = 1.0, tx: Double = 0.0, ty: Double = 0.0): DoubleArray {
        val a = Math.toRadians(deg)
        val c = s * cos(a)
        val n = s * sin(a)
        val cx = w / 2.0
        val cy = h / 2.0
        return doubleArrayOf(c, -n, cx - c * cx + n * cy + tx, n, c, cy - n * cx - c * cy + ty, 0.0, 0.0, 1.0)
    }

    private fun ok(next: DoubleArray, inliers: Int = 200, matches: Int = 400) =
        homographyAcceptable(id, next, inliers, matches, w, h)

    @Test
    fun `small shake passes`() = assertTrue(ok(similarity(deg = 1.0, s = 1.02, tx = 30.0, ty = -20.0)))

    @Test
    fun `moving the image more than 5 percent of the width is rejected`() {
        assertTrue(ok(similarity(tx = 45.0)))
        assertFalse(ok(similarity(tx = 55.0)))
    }

    @Test
    fun `scaling more than 3 percent is rejected`() {
        assertTrue(ok(similarity(s = 1.025)))
        assertFalse(ok(similarity(s = 1.04)))
        assertFalse(ok(similarity(s = 0.96)))
    }

    @Test
    fun `rotating more than 2 degrees is rejected`() {
        assertTrue(ok(similarity(deg = 1.8)))
        assertFalse(ok(similarity(deg = 2.5)))
        assertFalse(ok(similarity(deg = -2.5)))
    }

    @Test
    fun `fewer than 25 percent inliers is rejected`() {
        assertTrue(ok(id, inliers = 100, matches = 400))
        assertFalse(ok(id, inliers = 99, matches = 400))
        assertFalse(ok(id, inliers = 0, matches = 0))
    }

    @Test
    fun `compared with the previous good homography, not the reference`() {
        val previous = similarity(tx = 120.0)
        assertTrue(homographyAcceptable(previous, similarity(tx = 150.0), 200, 400, w, h))
        assertFalse(homographyAcceptable(previous, id, 200, 400, w, h))
    }

    private fun rep(liftOff: Long, end: Long) = RepMetrics(
        liftOffMs = liftOff, concentricEndMs = end, romCm = 50.0, fullLockoutCm = 50.0, meanConcentricVelocityMs = 0.3,
        peakVelocity = VelocityAtHeight(0.4, 20.0, liftOff + 100), stickingPoint = null, secondPeak = null,
        driftMinCm = 0.0, driftMaxCm = 0.0, eccentricDurationMs = 800, peakEccentricVelocityMs = 0.8,
        series = emptyList(), eccentricStartMs = end + 500,
    )

    @Test
    fun `camera warning counts only frames inside the rep, not the setup`() {
        // 0–6 s setup: every frame low stability. 7–10.3 s rep incl. lowering: all stable.
        val samples = (0 until 330).map { i ->
            BarPathSample(i * 33L, 0.0, 0.0, lowStability = i * 33L < 6000)
        }
        val reps = listOf(rep(liftOff = 7000, end = 9000))
        assertNull(cameraStabilityWarning(samples, reps))
        val shaky = samples.map { it.copy(lowStability = it.timestampMs in 7000..8000) }
        assertEquals(CAMERA_MOVED_WARNING, cameraStabilityWarning(shaky, reps))
    }

    @Test
    fun `camera warning ignores frames before lift-off even when the lowering comes first`() {
        // Squat/bench: the lowering (5.5–7 s) is before lift-off (7 s); shake there doesn't count.
        val r = rep(liftOff = 7000, end = 9000).copy(eccentricStartMs = 5500, eccentricDurationMs = 1500)
        val samples = (0 until 330).map { i -> BarPathSample(i * 33L, 0.0, 0.0, lowStability = i * 33L < 7000) }
        assertNull(cameraStabilityWarning(samples, listOf(r)))
    }
}
