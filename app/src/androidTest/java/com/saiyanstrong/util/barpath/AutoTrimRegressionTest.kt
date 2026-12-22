package com.saiyanstrong.util.barpath

import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.saiyanstrong.data.video.VideoFrameSource
import com.saiyanstrong.domain.util.AutoTrimDetector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The trim step's AUTO range on `assets/22778.mp4` (one deadlift rep, lift from 8.4 s to 13.3 s):
 * it must contain the whole lift and cut most of the setup before it. Skipped when the clip isn't
 * in the androidTest assets; needs an ARM device (OpenCV).
 */
@RunWith(AndroidJUnit4::class)
class AutoTrimRegressionTest {

    @Test
    fun autoRangeOn22778ContainsTheLiftAndCutsTheSetup() = runBlocking {
        val clip = copyAsset("22778.mp4")
        assumeTrue("Put 22778.mp4 in app/src/androidTest/assets to run this test", clip != null)
        assertTrue("OpenCV failed to initialise", OpenCvInitializer.ensureInitialized())

        val (width, height, durationUs) = MediaMetadataRetriever().run {
            try {
                setDataSource(clip!!.absolutePath)
                val w = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
                val h = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
                val rotation = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() * 1000
                if (rotation == 90 || rotation == 270) Triple(h, w, d) else Triple(w, h, d)
            } finally {
                release()
            }
        }

        val startNanos = System.nanoTime()
        val samples = MotionEnergyScanner(VideoFrameSource()).scan(clip!!.absolutePath, width, height)
        val range = AutoTrimDetector.suggest(samples, durationUs)
        Log.i(TAG, "auto range: $range of $durationUs us, ${samples.size} samples, ${(System.nanoTime() - startNanos) / 1_000_000} ms")

        assertNotNull("No auto range suggested", range)
        assertTrue("Range starts after the lift: $range", range!!.startUs <= LIFT_START_US)
        assertTrue("Range ends before the lift: $range", range.endUs >= LIFT_END_US)
        // "Most of the setup" = more than half of the time before the lift is cut.
        assertTrue("Range keeps most of the setup: $range", range.startUs >= LIFT_START_US / 2)
    }

    private fun copyAsset(name: String): File? {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val out = File(instrumentation.targetContext.cacheDir, name)
        return runCatching {
            instrumentation.context.assets.open(name).use { input -> out.outputStream().use { input.copyTo(it) } }
            out
        }.getOrNull()
    }

    private companion object {
        const val TAG = "AutoTrimRegression"
        const val LIFT_START_US = 8_400_000L
        const val LIFT_END_US = 13_300_000L
    }
}
