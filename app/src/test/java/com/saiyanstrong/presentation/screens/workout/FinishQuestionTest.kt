package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.util.oldClipsQuestion
import com.saiyanstrong.domain.util.toAnalyseText
import com.saiyanstrong.domain.util.videosText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinishQuestionTest {

    @Test
    fun `nothing open, nothing to ask`() = assertNull(finishQuestion(emptyList(), hasOpenVideo = false))

    @Test
    fun `a row with a video asks, because the video goes`() {
        assertTrue(finishQuestion(emptyList(), hasOpenVideo = true)!!.message.contains("the set and its video are gone"))
        val both = finishQuestion(listOf("Squat, set 3: 100 kg × 5"), hasOpenVideo = true)!!.message
        assertTrue(both.contains("Squat, set 3") && both.contains("video"))
    }

    @Test
    fun `how many videos`() {
        assertNull(videosText(0, 0))
        assertEquals("1 video", videosText(1, 0))
        assertEquals("1 video, not analysed yet", videosText(1, 1))
        assertEquals("2 videos, 1 not analysed yet", videosText(2, 1))
        assertEquals("3 videos, not analysed yet", videosText(3, 3))
        assertEquals("1 video to analyse", toAnalyseText(1))
        assertEquals("3 videos to analyse", toAnalyseText(3))
    }

    @Test
    fun `old videos`() {
        assertEquals("1 video is older than 14 days (40 MB). Delete it?", oldClipsQuestion(1, "40 MB"))
        assertEquals("2 videos are older than 14 days (80 MB). Delete them?", oldClipsQuestion(2, "80 MB"))
    }
}
