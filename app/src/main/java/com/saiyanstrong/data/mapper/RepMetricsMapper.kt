package com.saiyanstrong.data.mapper

import com.saiyanstrong.data.local.entity.RepDetailColumns
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToLong

/** Column-wise series: one array per channel keeps the JSON compact (~25 bytes per sample). */
@Serializable
private data class SeriesJson(val t: List<Long>, val h: List<Double>, val v: List<Double>, val x: List<Double>)

private val json = Json { ignoreUnknownKeys = true }

/** 0.01 mm / 0.01 mm/s resolution — far below tracking accuracy, keeps the stored text short. */
private fun Double.compact(): Double = (this * 100_000).roundToLong() / 100_000.0

fun RepMetrics.toColumns() = RepDetailColumns(
    seriesJson = json.encodeToString(
        SeriesJson.serializer(),
        SeriesJson(
            t = series.map { it.tMs },
            h = series.map { it.heightM.compact() },
            v = series.map { it.velocityMs.compact() },
            x = series.map { it.xM.compact() },
        )
    ),
    liftOffMs = liftOffMs,
    concentricEndMs = concentricEndMs,
    fullLockoutCm = fullLockoutCm,
    peakVelocityHeightCm = peakVelocity.heightCm,
    stickingVelocityMs = stickingPoint?.velocityMs,
    stickingHeightCm = stickingPoint?.heightCm,
    secondPeakVelocityMs = secondPeak?.velocityMs,
    secondPeakHeightCm = secondPeak?.heightCm,
    driftMinCm = driftMinCm,
    driftMaxCm = driftMaxCm,
    eccentricDurationMs = eccentricDurationMs,
    peakEccentricVelocityMs = peakEccentricVelocityMs,
    eccentricStartMs = eccentricStartMs,
)

/** Rebuilds [RepMetrics]; the summary numbers stored in the main columns are passed in. Null when
 * the row predates v10 (no lift-off/series). */
fun RepDetailColumns.toRepMetrics(romCm: Double, meanConcentricVelocityMs: Double, peakVelocityMs: Double): RepMetrics? {
    val liftOff = liftOffMs ?: return null
    val concentricEnd = concentricEndMs ?: return null
    val series = seriesJson?.let { text ->
        runCatching { json.decodeFromString(SeriesJson.serializer(), text) }.getOrNull()
    }?.let { s ->
        s.t.indices.map { i -> SeriesPoint(s.t[i], s.h[i], s.v[i], s.x[i]) }
    }.orEmpty()
    // Marker times aren't stored: recover each marker's sample from the series — only inside the
    // concentric (where the markers were found), nearest in velocity + height — and take that
    // sample's own values, so the marker sits exactly on the plotted line.
    val concentric = series.filter { it.tMs in liftOff..concentricEnd }.ifEmpty { series }
    fun point(v: Double?, h: Double?): VelocityAtHeight? {
        if (v == null || h == null) return null
        val s = concentric.minByOrNull { abs(it.velocityMs - v) + abs(it.heightM * 100 - h) * 0.01 }
            ?: return VelocityAtHeight(v, h, -1)
        return VelocityAtHeight(s.velocityMs, s.heightM * 100, s.tMs)
    }
    return RepMetrics(
        liftOffMs = liftOff,
        concentricEndMs = concentricEnd,
        romCm = romCm,
        fullLockoutCm = fullLockoutCm ?: romCm,
        meanConcentricVelocityMs = meanConcentricVelocityMs,
        peakVelocity = point(peakVelocityMs, peakVelocityHeightCm ?: 0.0)!!,
        stickingPoint = point(stickingVelocityMs, stickingHeightCm),
        secondPeak = point(secondPeakVelocityMs, secondPeakHeightCm),
        driftMinCm = driftMinCm ?: 0.0,
        driftMaxCm = driftMaxCm ?: 0.0,
        eccentricDurationMs = eccentricDurationMs,
        peakEccentricVelocityMs = peakEccentricVelocityMs,
        series = series,
        eccentricStartMs = eccentricStartMs,
    )
}
