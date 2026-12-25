package com.saiyanstrong.domain.util

import java.time.Instant
import java.time.ZoneId

/** "Evening workout", for a workout without a name. It's never saved, so it follows when the start changes. */
fun automaticName(startMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    when (Instant.ofEpochMilli(startMs).atZone(zone).hour) {
        in 0..4 -> "Night workout"
        in 5..11 -> "Morning workout"
        in 12..16 -> "Afternoon workout"
        else -> "Evening workout"
    }
