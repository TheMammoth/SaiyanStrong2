package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.util.FilterRep
import com.zudon.app.domain.util.FilterRow
import com.zudon.app.domain.util.FilterTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterTableTextTest {
    private val rep = FilterRep(
        1, 1020.0, 1980.4,
        listOf(FilterRow("SG today", 0.4871, 0.7812, 50.04, 1020.0, 1980.4), FilterRow("auto 6.0 Hz*", null, null, null, null, null)),
        hasGap = true, isStartHidden = true, isEndHidden = false
    )

    @Test
    fun `columns line up and a missing number is a dash`() {
        val lines = repTable(rep).lines()
        assertEquals(3, lines.size)
        assertEquals(1, lines.map { it.length }.distinct().size)
        assertEquals(listOf("SG", "today", "0.487", "0.781", "50.0", "1.020", "1.980", "1.020", "1.980"), lines[1].split(Regex(" +")))
        assertTrue(lines[2].endsWith("-"))
    }

    @Test
    fun `the copied text has everything`() {
        val text = filterTableText(FilterTable(listOf(rep), null, 59.94, 1, 430.0), "Deadlift · 250 kg × 1", "0.170.2")
        listOf(
            "Deadlift · 250 kg × 1", "Rep 1, estimated", "A gap hides the start", "no still part", "59.9 fps", "Gaps over 0.2 s: 1", "Longest gap: 0.43 s", "* the automatic"
        ).forEach { assertTrue(it, text.contains(it)) }
    }
}
