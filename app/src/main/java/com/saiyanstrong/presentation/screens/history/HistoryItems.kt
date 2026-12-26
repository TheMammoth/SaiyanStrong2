package com.saiyanstrong.presentation.screens.history

import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.domain.util.SessionPrs
import com.saiyanstrong.domain.util.SetPr
import com.saiyanstrong.domain.util.artFor
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

sealed interface HistoryItem {
    /** [volume] = the place of the month among the months with a workout, from 1. */
    data class MonthHeader(val month: YearMonth, val volume: Int, val count: Int, val volumeKg: Double) : HistoryItem

    /** [chapter] = the place of the workout in time, from 1. */
    data class SessionCard(
        val session: WorkoutSession,
        val chapter: Int,
        val prCount: Int = 0,
        /** The lift with a PR, or else the first one; the plate for a workout without exercises. */
        val art: LiftArt = LiftArt(null, HeroPose.PLATE),
        val hasVideo: Boolean = false,
        /** Its sets with a video, and how many of those videos aren't analysed yet. */
        val videoCount: Int = 0,
        val toAnalyse: Int = 0,
        val programDay: String? = null
    ) : HistoryItem
}

/** The list, newest first, a header above every month. [programDays]: program day id → its label. */
internal fun buildHistoryItems(
    sessions: List<WorkoutSession>, withVideo: Set<Long>, programDays: Map<Long, String>, zone: ZoneId = ZoneId.systemDefault(),
    /** Sets with a video, analysed or not, and with one that isn't analysed yet. */
    setsWithVideo: Set<Long> = emptySet(), setsToAnalyse: Set<Long> = emptySet()
): List<HistoryItem> {
    val prs = SessionPrs.bySession(sessions)
    val oldestFirst = sessions.sortedBy { it.dateMs }
    val chapters = oldestFirst.withIndex().associate { (i, session) -> session.id to i + 1 }
    val months = oldestFirst.groupBy { YearMonth.from(Instant.ofEpochMilli(it.dateMs).atZone(zone)) }.entries.toList()
    return months.withIndex().reversed().flatMap { (i, entry) ->
        val (month, inMonth) = entry
        listOf(HistoryItem.MonthHeader(month, volume = i + 1, count = inMonth.size, volumeKg = inMonth.sumOf { it.totalVolumeKg })) +
            inMonth.reversed().map { session ->
                val setIds = session.exerciseLogs.flatMap { log -> log.sets.map { it.id } }
                val sessionPrs = prs[session.id].orEmpty()
                HistoryItem.SessionCard(
                    session = session, chapter = chapters.getValue(session.id), prCount = sessionPrs.size, art = artOf(session, sessionPrs),
                    hasVideo = session.id in withVideo,
                    videoCount = setIds.count { it in setsWithVideo }, toAnalyse = setIds.count { it in setsToAnalyse }, programDay = session.programDayId?.let(programDays::get)
                )
            }
    }
}

private fun artOf(session: WorkoutSession, prs: List<SetPr>): LiftArt =
    (prs.firstOrNull()?.exercise ?: session.exerciseLogs.minByOrNull { it.orderIndex }?.exercise)?.let(::artFor) ?: LiftArt(null, HeroPose.PLATE)
