package com.saiyanstrong.data.repository

import com.saiyanstrong.domain.model.CoachSummaryRequest
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachSummaryPayloadTest {

    private fun metrics(series: List<SeriesPoint> = listOf(SeriesPoint(0, 0.0, 0.0, 0.0))) = RepMetrics(
        liftOffMs = 1000, concentricEndMs = 2500, romCm = 57.0, fullLockoutCm = 58.0,
        meanConcentricVelocityMs = 0.28, peakVelocity = VelocityAtHeight(0.39, 19.0, 1400),
        stickingPoint = VelocityAtHeight(0.21, 34.0, 1900), secondPeak = null,
        driftMinCm = -2.0, driftMaxCm = 3.5, eccentricDurationMs = null, peakEccentricVelocityMs = null,
        series = series
    )

    private fun request(rpe: Float? = 8.5f, metrics: RepMetrics = metrics()) =
        CoachSummaryRequest("Deadlift (Barbell)", 180.0, rpe, lifterFacesRight = true, metrics = metrics)

    @Test
    fun `payload carries numbers only, no time series or video timestamps`() {
        val text = coachSummaryPayload(request()).toString()
        assertFalse(text.contains("series"))
        assertFalse(text.contains("liftOffMs"))
        assertTrue(text.contains("\"concentricDurationMs\":1500"))
        assertTrue(text.contains("\"loadKg\":180.0"))
        assertTrue(text.contains("\"rpe\":8.5"))
    }

    @Test
    fun `missing rpe and sticking point are sent as null`() {
        val payload = coachSummaryPayload(request(rpe = null, metrics = metrics().copy(stickingPoint = null)))
        assertEquals(JsonNull, payload["rpe"])
        assertEquals(JsonNull, payload["metrics"]!!.jsonObject["stickingPoint"])
    }

    @Test
    fun `same rep hashes the same, even with a different stored series`() {
        val a = requestHash(coachSummaryPayload(request()))
        val b = requestHash(coachSummaryPayload(request(metrics = metrics(series = emptyList()))))
        assertEquals(a, b)
        assertEquals(64, a.length)
    }

    @Test
    fun `a different rpe or rep is a different cache key`() {
        val base = requestHash(coachSummaryPayload(request()))
        assertNotEquals(base, requestHash(coachSummaryPayload(request(rpe = 9f))))
        assertNotEquals(base, requestHash(coachSummaryPayload(request(metrics = metrics().copy(romCm = 55.0)))))
    }
}
