package com.saiyanstrong.domain.util

import kotlin.math.abs

/** Gravity along the phone's axes during an in-app recording, by device-uptime time (ns). Pure. */
class GravityTimeline {
    private class Reading(val timeNs: Long, val x: Double, val y: Double, val z: Double)

    private val readings = ArrayList<Reading>()

    fun add(timeNs: Long, x: Double, y: Double, z: Double) {
        readings += Reading(timeNs, x, y, z)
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
