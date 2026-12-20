package com.saiyanstrong.util.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class CameraMotionTest {

    private val eps = 1e-6
    private val grid = (0 until 5).flatMap { i -> (0 until 4).map { j -> (i * 40.0 + 10) to (j * 35.0 + 5) } }

    private fun rotScaleShift(deg: Double, scale: Double, tx: Double, ty: Double): SimilarityTransform {
        val r = Math.toRadians(deg)
        return SimilarityTransform(scale * cos(r), scale * sin(r), tx, ty)
    }

    private fun assertTransform(expected: SimilarityTransform, actual: SimilarityTransform?, tol: Double = eps) {
        assertNotNull(actual)
        assertEquals(expected.a, actual!!.a, tol)
        assertEquals(expected.b, actual.b, tol)
        assertEquals(expected.tx, actual.tx, tol * 100)
        assertEquals(expected.ty, actual.ty, tol * 100)
    }

    @Test
    fun `fit recovers an exact rotation scale and shift`() {
        val truth = rotScaleShift(3.0, 1.02, 4.5, -2.0)
        val dst = grid.map { truth.apply(it.first, it.second) }
        assertTransform(truth, fitSimilarity(grid, dst))
    }

    @Test
    fun `fit needs two distinct points`() {
        assertNull(fitSimilarity(listOf(1.0 to 1.0), listOf(2.0 to 2.0)))
        assertNull(fitSimilarity(listOf(1.0 to 1.0, 1.0 to 1.0), listOf(2.0 to 2.0, 3.0 to 3.0)))
    }

    @Test
    fun `compose then inverse is identity`() {
        val t = rotScaleShift(-7.0, 0.97, 12.0, 3.0)
        val roundTrip = t.inverse()!!.after(t)
        assertTransform(SimilarityTransform.IDENTITY, roundTrip)
    }

    @Test
    fun `after applies the right-hand transform first`() {
        val shift = SimilarityTransform(1.0, 0.0, 10.0, 0.0)
        val doubleScale = SimilarityTransform(2.0, 0.0, 0.0, 0.0)
        val (x, _) = doubleScale.after(shift).apply(1.0, 0.0) // (1+10)*2
        assertEquals(22.0, x, eps)
    }

    @Test
    fun `ransac ignores tracks on the moving lifter`() {
        val camera = rotScaleShift(1.0, 1.0, 3.0, 1.5)
        val dst = grid.map { camera.apply(it.first, it.second) }.toMutableList()
        // 6 of 20 tracks follow the bar instead of the background: a big upward move.
        for (k in 0 until 6) dst[k] = dst[k].first to dst[k].second - 40.0
        assertTransform(camera, estimateSimilarityRansac(grid, dst), tol = 1e-4)
    }

    @Test
    fun `ransac gives up when there is no consensus`() {
        val dst = grid.mapIndexed { i, p -> (p.first + i * 13.0) to (p.second - i * 7.0 * (i % 3)) }
        assertNull(estimateSimilarityRansac(grid, dst, minInliers = 15))
    }

    @Test
    fun `stabilising undoes a camera pan between frames`() {
        // Bar fixed in the world at (100, 200) of frame 0; camera pans so it appears shifted in frame 1.
        val pan = SimilarityTransform(1.0, 0.0, -8.0, 5.0) // frame0 -> frame1
        val seenInFrame1 = pan.apply(100.0, 200.0)
        val toRef = SimilarityTransform.IDENTITY.after(pan.inverse()!!)
        val (x, y) = toRef.apply(seenInFrame1.first, seenInFrame1.second)
        assertEquals(100.0, x, eps)
        assertEquals(200.0, y, eps)
    }

    @Test
    fun `search radii grow while lost and cap at three times`() {
        assertEquals(20 to 50, searchRadii(20, 50, 0))
        assertEquals(30 to 75, searchRadii(20, 50, 1))
        assertEquals(60 to 150, searchRadii(20, 50, 10))
    }
}
