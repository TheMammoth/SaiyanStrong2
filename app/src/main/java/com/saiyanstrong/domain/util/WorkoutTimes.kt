package com.saiyanstrong.domain.util

import java.time.Instant
import java.time.ZoneId

/** Why a time can't be saved. */
enum class TimeProblem(val text: String) {
    START_IN_FUTURE("The start can't be in the future."),
    START_AFTER_FIRST_SET("The start can't be after your first set."),
    START_TOO_EARLY("That's more than 12 hours too early."),
    END_IN_FUTURE("The end can't be in the future."),
    END_BEFORE_START("The end can't be before the start."),
    TOO_LONG("The workout would be longer than 12 hours.")
}

/** Start and end of a workout, typed as hour and minute. Pure. */
object WorkoutTimes {
    private const val HOUR_MS = 60 * 60 * 1000L
    private const val MINUTE_MS = 60 * 1000L
    const val MAX_MS = 12 * HOUR_MS

    /**
     * The moment the user means with [hour]:[minute] as the start: just after midnight "23:50" is yesterday. [latestMs] = the start can't
     * be later. The seconds stay those of [oldMs]; in the minute of [latestMs] they can't make it too late.
     */
    fun startAt(hour: Int, minute: Int, oldMs: Long, latestMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val picked = firstAfter(latestMs - 18 * HOUR_MS, hour, minute, oldMs, zone)
        return if (isSameMinute(picked, latestMs)) minOf(picked, latestMs) else picked
    }

    /** The same for the end of a workout that began at [startMs]. */
    fun endAt(hour: Int, minute: Int, oldMs: Long, startMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val picked = firstAfter(startMs - 6 * HOUR_MS, hour, minute, oldMs, zone)
        return when {
            isSameMinute(picked, startMs) -> maxOf(picked, startMs)
            isSameMinute(picked, nowMs) -> minOf(picked, nowMs)
            else -> picked
        }
    }

    /** [firstSetMs] null = no set is ticked. [endMs] null = the workout is still running. */
    fun startProblem(startMs: Long, firstSetMs: Long?, endMs: Long?, nowMs: Long): TimeProblem? = when {
        startMs > nowMs -> TimeProblem.START_IN_FUTURE
        firstSetMs != null && startMs > firstSetMs -> TimeProblem.START_AFTER_FIRST_SET
        endMs == null -> if (startMs < (firstSetMs ?: nowMs) - MAX_MS) TimeProblem.START_TOO_EARLY else null
        startMs > endMs -> TimeProblem.END_BEFORE_START
        endMs - startMs > MAX_MS -> TimeProblem.TOO_LONG
        else -> null
    }

    fun endProblem(endMs: Long, startMs: Long, nowMs: Long): TimeProblem? = when {
        endMs < startMs -> TimeProblem.END_BEFORE_START
        endMs > nowMs -> TimeProblem.END_IN_FUTURE
        endMs - startMs > MAX_MS -> TimeProblem.TOO_LONG
        else -> null
    }

    private fun firstAfter(fromMs: Long, hour: Int, minute: Int, oldMs: Long, zone: ZoneId): Long {
        val old = Instant.ofEpochMilli(oldMs).atZone(zone)
        val day = Instant.ofEpochMilli(fromMs).atZone(zone).toLocalDate()
        return (0L..2L).map { days ->
            day.plusDays(days).atTime(hour, minute, old.second, old.nano).atZone(zone).toInstant().toEpochMilli()
        }.first { it > fromMs }
    }

    private fun isSameMinute(oneMs: Long, otherMs: Long) = oneMs / MINUTE_MS == otherMs / MINUTE_MS
}

/** [ms], or the first millisecond after it that no other workout has: a workout is found by the time it started. */
suspend fun freeTime(ms: Long, isTaken: suspend (Long) -> Boolean): Long {
    var free = ms
    while (isTaken(free)) free++
    return free
}
