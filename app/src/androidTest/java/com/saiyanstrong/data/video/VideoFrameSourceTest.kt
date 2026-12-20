package com.saiyanstrong.data.video

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.Core
import java.io.File
import kotlin.math.abs

/**
 * Decodes `assets/vfr_portrait.mp4` (generated with ffmpeg): 24 frames, H.264 High with B-frames,
 * coded 1920x1080 with rotation metadata 90 → displays as 1080x1920 portrait. The left quarter of
 * every coded frame is white, which must end up as the TOP of the upright output. Frame spacing is
 * uneven (33 ms and 67 ms gaps), so timestamps computed as index/fps would fail the PTS check.
 *
 * Instrumented (not a JVM test) because MediaCodec and OpenCV's native library only exist on
 * Android. Needs an arm64/armv7 device — the app ships no x86_64 OpenCV libs, so x86 emulators
 * can't load OpenCV.
 */
@RunWith(AndroidJUnit4::class)
class VideoFrameSourceTest {

    private data class Seen(val index: Int, val ptsUs: Long, val width: Int, val height: Int, val matW: Int, val matH: Int, val scale: Double)

    @Test
    fun decodesRotatedVariableFrameRateClip() = runBlocking {
        val seen = mutableListOf<Seen>()
        var topMean = -1.0
        var bottomMean = -1.0

        VideoFrameSource().frames(clip.absolutePath).collect { frame ->
            seen += Seen(frame.index, frame.timestampUs, frame.width, frame.height, frame.gray.cols(), frame.gray.rows(), frame.scale)
            if (frame.index == 0) {
                val top = frame.gray.submat(0, frame.height / 4, 0, frame.width)
                val bottom = frame.gray.submat(frame.height * 3 / 4, frame.height, 0, frame.width)
                topMean = Core.mean(top).`val`[0]
                bottomMean = Core.mean(bottom).`val`[0]
                top.release()
                bottom.release()
            }
        }

        // Frame count and indices.
        assertEquals(EXPECTED_PTS_US.size, seen.size)
        assertEquals((0 until EXPECTED_PTS_US.size).toList(), seen.map { it.index })

        // Real timestamps: strictly increasing and matching the container's uneven spacing.
        seen.zipWithNext().forEach { (a, b) -> assertTrue("PTS not increasing: ${a.ptsUs} -> ${b.ptsUs}", b.ptsUs > a.ptsUs) }
        val origin = seen.first().ptsUs  // an edit list may shift the first PTS; compare offsets
        seen.forEachIndexed { i, s ->
            val offset = s.ptsUs - origin
            assertTrue("frame $i at $offset us, expected ${EXPECTED_PTS_US[i]}", abs(offset - EXPECTED_PTS_US[i]) <= 1_000)
        }

        // Output size: 1080x1920 upright, long side scaled to 1280.
        seen.forEach {
            assertEquals(720, it.width)
            assertEquals(1280, it.height)
            assertEquals(720, it.matW)
            assertEquals(1280, it.matH)
            assertEquals(2.0 / 3.0, it.scale, 1e-6)
        }

        // Upright: the white stripe (coded left edge) is at the top after the 90° rotation.
        assertTrue("top mean $topMean", topMean > 200)
        assertTrue("bottom mean $bottomMean", bottomMean < 50)
    }

    @Test
    fun stopsCleanlyWhenTheCollectorCancelsEarly() = runBlocking {
        var count = 0
        VideoFrameSource().frames(clip.absolutePath).take(5).collect { count++ }
        assertEquals(5, count)
    }

    companion object {
        private lateinit var clip: File

        private val EXPECTED_PTS_US = longArrayOf(
            0, 33_333, 100_000, 133_333, 166_667, 200_000, 266_667, 300_000,
            333_333, 366_667, 433_333, 466_667, 500_000, 533_333, 600_000, 633_333,
            666_667, 700_000, 766_667, 800_000, 833_333, 866_667, 933_333, 966_667,
        )

        @BeforeClass
        @JvmStatic
        fun copyClip() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            clip = File(instrumentation.targetContext.cacheDir, "vfr_portrait.mp4")
            instrumentation.context.assets.open("vfr_portrait.mp4").use { input ->
                clip.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}
