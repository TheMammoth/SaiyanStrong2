package com.saiyanstrong.util.barpath

/**
 * Fill nulls (frames the tracker missed) by linear interpolation between the nearest detected
 * neighbours; leading/trailing nulls clamp to the nearest detection. All-null → empty. Pure/tested.
 */
internal fun fillGaps(points: List<Pair<Double, Double>?>): List<Pair<Double, Double>> {
    val firstKnown = points.indexOfFirst { it != null }
    if (firstKnown < 0) return emptyList()
    val lastKnown = points.indexOfLast { it != null }
    val n = points.size
    val out = arrayOfNulls<Pair<Double, Double>>(n)
    for (i in points.indices) out[i] = points[i]
    for (i in 0 until firstKnown) out[i] = points[firstKnown]
    for (i in lastKnown + 1 until n) out[i] = points[lastKnown]
    var i = firstKnown
    while (i <= lastKnown) {
        if (out[i] != null) { i++; continue }
        val start = i - 1 // known (i > firstKnown here)
        var j = i
        while (out[j] == null) j++ // out[j] known — guaranteed at or before lastKnown
        val p0 = out[start]!!; val p1 = out[j]!!
        val gapLen = (j - start).toDouble()
        for (k in i until j) {
            val f = (k - start) / gapLen
            out[k] = (p0.first + (p1.first - p0.first) * f) to (p0.second + (p1.second - p0.second) * f)
        }
        i = j
    }
    return out.map { it!! }
}
