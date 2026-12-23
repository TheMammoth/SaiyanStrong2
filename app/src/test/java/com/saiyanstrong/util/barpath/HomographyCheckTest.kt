package com.saiyanstrong.util.barpath

import org.junit.Assert.assertFalse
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
    fun `limits grow with each rejected frame, up to three times`() {
        fun ok(tx: Double, rejected: Int) = homographyAcceptable(id, similarity(tx = tx), 200, 400, w, h, rejected)
        assertFalse(ok(90.0, rejected = 0))
        assertTrue(ok(90.0, rejected = 1))
        assertTrue(ok(140.0, rejected = 2))
        assertFalse(ok(160.0, rejected = 50))
    }

    @Test
    fun `compared with the previous good homography, not the reference`() {
        val previous = similarity(tx = 120.0)
        assertTrue(homographyAcceptable(previous, similarity(tx = 150.0), 200, 400, w, h))
        assertFalse(homographyAcceptable(previous, id, 200, 400, w, h))
    }
}
