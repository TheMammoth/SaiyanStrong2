package com.saiyanstrong.util.barpath

import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

/**
 * 2D similarity transform (rotation + uniform scale + translation), the camera-motion model for a
 * hand-held phone filming a lift: x' = a·x − b·y + tx, y' = b·x + a·y + ty. Treating (a, b) as the
 * complex number a+ib makes compose/inverse one-liners. Pure — no Android/OpenCV — so it's unit-tested.
 */
data class SimilarityTransform(val a: Double, val b: Double, val tx: Double, val ty: Double) {

    fun apply(x: Double, y: Double): Pair<Double, Double> = (a * x - b * y + tx) to (b * x + a * y + ty)

    /** this ∘ [other]: apply [other] first, then this. */
    fun after(other: SimilarityTransform): SimilarityTransform {
        val (ntx, nty) = apply(other.tx, other.ty)
        return SimilarityTransform(a * other.a - b * other.b, a * other.b + b * other.a, ntx, nty)
    }

    /** Null if degenerate (zero scale). */
    fun inverse(): SimilarityTransform? {
        val d = a * a + b * b
        if (d < 1e-12) return null
        val ia = a / d
        val ib = -b / d
        return SimilarityTransform(ia, ib, -(ia * tx - ib * ty), -(ib * tx + ia * ty))
    }

    companion object {
        val IDENTITY = SimilarityTransform(1.0, 0.0, 0.0, 0.0)
    }
}

/**
 * Least-squares similarity mapping [src] onto [dst] (index-aligned point pairs). Closed form: centre
 * both sets, z = Σ conj(P)·Q / Σ|P|², t = q̄ − z·p̄. Null with < 2 pairs or all src points coincident.
 */
fun fitSimilarity(src: List<Pair<Double, Double>>, dst: List<Pair<Double, Double>>): SimilarityTransform? {
    val n = min(src.size, dst.size)
    if (n < 2) return null
    val pxMean = (0 until n).sumOf { src[it].first } / n
    val pyMean = (0 until n).sumOf { src[it].second } / n
    val qxMean = (0 until n).sumOf { dst[it].first } / n
    val qyMean = (0 until n).sumOf { dst[it].second } / n
    var dot = 0.0
    var cross = 0.0
    var norm = 0.0
    for (i in 0 until n) {
        val px = src[i].first - pxMean
        val py = src[i].second - pyMean
        val qx = dst[i].first - qxMean
        val qy = dst[i].second - qyMean
        dot += px * qx + py * qy
        cross += px * qy - py * qx
        norm += px * px + py * py
    }
    if (norm < 1e-9) return null
    val a = dot / norm
    val b = cross / norm
    return SimilarityTransform(a, b, qxMean - (a * pxMean - b * pyMean), qyMean - (b * pxMean + a * pyMean))
}

/**
 * RANSAC similarity fit: background feature tracks that land on the moving lifter/bar (or bad optical
 * flow) are outliers the camera-motion estimate must ignore. Minimal sample = 2 pairs; the winning
 * consensus set is refit by least squares. Null if no model reaches [minInliers]. Deterministic for a
 * given [random] (seeded by default) so tracking is repeatable.
 */
fun estimateSimilarityRansac(
    src: List<Pair<Double, Double>>,
    dst: List<Pair<Double, Double>>,
    thresholdPx: Double = 1.5,
    iterations: Int = 100,
    minInliers: Int = 6,
    random: Random = Random(7)
): SimilarityTransform? {
    val n = min(src.size, dst.size)
    if (n < maxOf(2, minInliers)) return null
    var best: List<Int> = emptyList()
    repeat(iterations) {
        val i = random.nextInt(n)
        val j = random.nextInt(n)
        if (i == j) return@repeat
        val model = fitSimilarity(listOf(src[i], src[j]), listOf(dst[i], dst[j])) ?: return@repeat
        val inliers = (0 until n).filter { k ->
            val (x, y) = model.apply(src[k].first, src[k].second)
            hypot(x - dst[k].first, y - dst[k].second) <= thresholdPx
        }
        if (inliers.size > best.size) best = inliers
    }
    if (best.size < minInliers) return null
    return fitSimilarity(best.map { src[it] }, best.map { dst[it] })
}

/**
 * Template search half-widths, widened while the plate is lost (each missed frame lets it travel
 * further from the prediction) up to 3× the base. Vertical is the bar's main axis, so its base is larger.
 */
fun searchRadii(baseX: Int, baseY: Int, missStreak: Int): Pair<Int, Int> {
    val factor = (1.0 + 0.5 * missStreak).coerceAtMost(3.0)
    return (baseX * factor).toInt() to (baseY * factor).toInt()
}
