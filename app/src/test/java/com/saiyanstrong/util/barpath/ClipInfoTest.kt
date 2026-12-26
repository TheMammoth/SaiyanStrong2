package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.ClipCamera
import com.saiyanstrong.domain.model.ClipInfo
import com.saiyanstrong.domain.util.GravityTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The small file next to a video. */
class ClipInfoTest {

    @get:Rule
    val temporary = TemporaryFolder()
    private val folder get() = File(temporary.root, "clips")
    private val recordings get() = File(temporary.root, "recordings").apply { mkdirs() }

    /** A new one, as after the app or the phone started again: nothing is remembered but the files. */
    private fun files() = PendingClipFiles(folder, recordings)
    private fun recording(name: String = "rec_1.mp4") = File(recordings, name).apply { writeText("video") }

    private val gravity = GravityTimeline().apply { repeat(20) { add(5_000_000_000L + it * 100_000_000L, 0.4 + it * 0.01, 9.7, 0.9) } }
    private val info = ClipInfo(
        exerciseId = 2, weightKg = 202.5, reps = 3, setMs = 9_000, filmedMs = 9_000, gravity = gravity.all(), videoStartUptimeNs = 5_000_000_000L,
        camera = ClipCamera("0", 6.3, 9.8, 1080, 60), plateDiameterCm = 45.0, lifterFacesRight = false
    )

    @Test
    fun `how the phone was held is the same after saving and reading`() {
        val fileName = files().moveIn(recording(), info)!!
        val read = files().readInfo(fileName)!!
        assertEquals(info, read)
        val saved = GravityTimeline(read.gravity)
        (0..19).map { info.videoStartUptimeNs + it * 100_000_000L }.forEach {
            assertNotNull(gravity.tiltAt(it))
            assertEquals(gravity.tiltAt(it), saved.tiltAt(it))
        }
    }

    @Test
    fun `the recording is moved, not copied, and moved back for analyse now`() {
        val recording = recording()
        val fileName = files().moveIn(recording, info)!!
        assertFalse(recording.exists())
        assertEquals("video", files().video(fileName).readText())
        val back = files().moveOut(fileName)!!
        assertEquals(recordings, back.parentFile)
        assertEquals("video", back.readText())
        assertEquals(emptyList<String>(), folder.list()?.toList())
    }

    @Test
    fun `when it can't be kept nothing changes`() {
        assertNull(files().moveIn(File(recordings, "gone.mp4"), info))
        assertEquals(emptyList<String>(), folder.list()?.toList())
    }

    @Test
    fun `a video whose small file is broken is still in the list`() {
        val fileName = files().moveIn(recording(), info)!!
        File(folder, "$fileName.json").writeText("{")
        assertEquals(-1, files().all().getValue(fileName).exerciseId)
    }

    @Test
    fun `a delete that stopped halfway is finished, and nothing else goes`() {
        val stays = files().moveIn(recording("a.mp4"), info)!!
        val goes = files().moveIn(recording("b.mp4"), info)!!
        files().video(goes).renameTo(File(folder, "$goes.deleted"))
        files().finishDeletes()
        assertEquals(setOf(stays), files().all().keys)
        assertTrue(files().video(stays).exists())
        assertEquals(2, folder.list()?.size)
    }
}
