package com.zudon.app.presentation.screens

import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.util.OpeningExample
import com.zudon.app.domain.util.OpeningPlanner
import com.zudon.app.domain.util.RecapCalculator
import com.zudon.app.presentation.screens.recaps.GallerySave
import com.zudon.app.presentation.screens.recaps.RecapVideo
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoState
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoState.Step
import com.zudon.app.presentation.screens.recaps.recapVideo
import com.zudon.app.presentation.screens.recaps.videoContentOf
import com.zudon.app.presentation.screens.recaps.videoText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecapVideoTest {
    private fun plan(kind: RecapKind = RecapKind.WEEK) = OpeningPlanner.plan(OpeningExample.of(kind), soundWords = true)
    private fun recap(startMs: Long = 0, sets: Int = 20, volumeKg: Double = 5_000.0) = Recap(
        RecapPeriod(RecapKind.WEEK, startMs, startMs + 604_800_000), sessions = 3, sets = sets, volumeKg = volumeKg, prCount = 1, liftBests = emptyList(),
        avgSpeedLoss = null, speedLossSets = 0, fastestReps = emptyList(), power = RecapCalculator.powerProgress(0, 100), milestones = emptyList()
    )
    private val content = videoContentOf(recap(), plan())!!
    private val file = File("video.mp4")

    @Test
    fun `without sets there is no question`() {
        assertNull(videoContentOf(recap(sets = 0), plan()))
        assertNull(videoContentOf(recap(), null))
        assertNull(videoContentOf(null, plan()))
        assertNull(recapVideo(null, OpeningVideoState(content, Step.Making(10), 1), GallerySave.NotYet))
        assertNotNull(recapVideo(content, null, GallerySave.NotYet))
    }

    @Test
    fun `it says what is in it and how long it is`() {
        assertEquals("Your exercises, kg and PRs of this week, with sound. About 11 seconds.", videoText(plan()))
        assertEquals("Your exercises, kg and PRs of this month, with sound. About 16 seconds.", videoText(plan(RecapKind.MONTH)))
    }

    @Test
    fun `the same recap is made again only when its file is gone, it failed, or a number changed`() {
        val same = videoContentOf(recap(), plan())!!
        val done = OpeningVideoState(content, Step.Done(file), 1)
        assertTrue(done.canServe(same) { true })
        assertFalse(done.canServe(same) { false })
        assertTrue(OpeningVideoState(content, Step.Making(40), 1).canServe(same) { false })
        assertFalse(OpeningVideoState(content, Step.Failed, 1).canServe(same) { true })
        assertFalse(done.canServe(videoContentOf(recap(volumeKg = 5_100.0), plan())!!) { true })
    }

    @Test
    fun `another recap never shows this video`() {
        val other = videoContentOf(recap(startMs = 604_800_000), plan())!!
        assertEquals(RecapVideo.Offer(videoText(plan()), null), recapVideo(other, OpeningVideoState(content, Step.Done(file), 1), GallerySave.NotYet))
        val whileMaking = recapVideo(other, OpeningVideoState(content, Step.Making(40), 1), GallerySave.NotYet) as RecapVideo.Offer
        assertNotNull(whileMaking.otherLabel)
        assertEquals(RecapVideo.Making(40), recapVideo(content, OpeningVideoState(content, Step.Making(40), 1), GallerySave.NotYet))
    }
}
