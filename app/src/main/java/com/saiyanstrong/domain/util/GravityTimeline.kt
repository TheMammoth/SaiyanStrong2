package com.saiyanstrong.domain.util

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class GravityReading(val timeNs: Long, val x: Double, val y: Double, val z: Double)

/** Gravity along the phone's axes during an in-app recording, by device-uptime time (ns). Pure. */
class GravityTimeline(saved: List<GravityReading> = emptyList()) {
    private val readings = ArrayList(saved)

    /** Everything measured so far, to keep it with a video. */
    fun all(): List<GravityReading> = readings.toList()

    fun add(timeNs: Long, x: Double, y: Double, z: Double) {
        readings += GravityReading(timeNs, x, y, z)
    }

    /** How the phone was held around [timeNs] (average of ±0.25 s, so a small shake doesn't count); null when
     * nothing was measured then. */
    fun tiltAt(timeNs: Long): PhoneTilt? {
        val near = readings.filter { abs(it.timeNs - timeNs) <= WINDOW_NS }
        if (near.isEmpty()) return null
        return PhoneTilt.fromGravity(near.sumOf { it.x } / near.size, near.sumOf { it.y } / near.size, near.sumOf { it.z } / near.size)
    }

    private companion object {
        const val WINDOW_NS = 250_000_000L
    }
}
