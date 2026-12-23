package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.presentation.screens.history.relativeSessionDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExerciseChartsTest {
    private val day = 86_400_000L

    @Test fun `range keeps only points inside the window`() {
        val now = 1_000 * day
        val pts = listOf(ChartPoint(now - 400 * day, 1.0), ChartPoint(now - 100 * day, 2.0), ChartPoint(now - 10 * day, 3.0))
        assertEquals(listOf(3.0), filterRange(pts, ChartRange.THREE_MONTHS, now).map { it.value })
        assertEquals(listOf(2.0, 3.0), filterRange(pts, ChartRange.YEAR, now).map { it.value })
        assertEquals(pts, filterRange(pts, ChartRange.ALL, now))
    }

    @Test fun `tap picks the closest point`() {
        assertEquals(1, nearestPointIndex(listOf(0f, 50f, 100f), 60f))
        assertEquals(2, nearestPointIndex(listOf(0f, 50f, 100f), 99f))
        assertNull(nearestPointIndex(emptyList(), 10f))
    }

    @Test fun `session dates read today, yesterday, then the day`() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 23, 20, 0) }.timeInMillis
        val today = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 23, 18, 30) }.timeInMillis
        val yesterday = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 22, 7, 10) }.timeInMillis
        val older = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 15, 18, 30) }.timeInMillis
        assertEquals("Today · 18:30", relativeSessionDate(today, now))
        assertEquals("Yesterday · 07:10", relativeSessionDate(yesterday, now))
        assertTrue(relativeSessionDate(older, now).endsWith("15 Dec · 18:30"))
    }
}
