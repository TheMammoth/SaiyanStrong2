package com.saiyanstrong.util.barpath

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.saiyanstrong.data.video.VideoFrameSource
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.usecase.AnalyzeVideoSetUseCase
import com.saiyanstrong.domain.usecase.VideoRep
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end regression on a real lift: `assets/22778.mp4` (4K, one deadlift rep), run through the
 * same pipeline as the upload flow — [PlateFinder] at the tap → [PlateHubTracker]
 * whole-video track with camera compensation → the biggest plate, scale (45 cm) → [AnalyzeVideoSetUseCase].
 *
 * Tap = plate hub at (1222, 3430) in original 4K px at t = 3.0 s. Skipped (not failed) when the clip
 * isn't in the androidTest assets. Needs an ARM device (OpenCV ships no x86 libs). Analysis time is
 * logged: `adb logcat -s VideoSetRegression`. Also checks the measurement confidence level, and
 * 22783.mp4 (bench) when present.
 */
@RunWith(AndroidJUnit4::class)
class VideoSetRegressionTest {

    @Test
    fun deadlift22778MatchesReferenceMetrics() = runBlocking {
        val run = runPipeline("22778.mp4", TAP_X, TAP_Y, TAP_MS)
        val reps = run.reps

        // The outer 45 cm plate is ~34% of the frame width (the inner 10 kg plate is ~21%).
        assertEquals("plate diameter / frame width", 0.34, 2 * run.plate.outlineAt(0.0, 0.0).radius / run.videoWidth, 0.03)
        assertEquals("rep count", 1, reps.size)
        val m = reps.single().analysis.metrics!!
        assertEquals("lift-off (ms)", 8_400.0, m.liftOffMs.toDouble(), 400.0)
        assertEquals("concentric time (ms)", 2_100.0, (m.concentricEndMs - m.liftOffMs).toDouble(), 300.0)
        // The floor (the 0.5 s before lift-off) reads ~0 cm on the height chart.
        m.series.filter { it.tMs in (m.liftOffMs - 500)..m.liftOffMs }.forEach {
            assertEquals("floor height (cm) at ${it.tMs} ms", 0.0, it.heightM * 100, 1.0)
        }
        assertEquals("ROM (cm)", 57.0, m.romCm, 3.0)
        assertEquals("mean concentric velocity (m/s)", 0.28, m.meanConcentricVelocityMs, 0.03)
        assertEquals("peak velocity (m/s)", 0.39, m.peakVelocity.velocityMs, 0.04)
        assertEquals("peak velocity height (cm)", 19.0, m.peakVelocity.heightCm, 4.0)
        val sticking = m.stickingPoint
        assertNotNull("no sticking point detected", sticking)
        assertEquals("sticking point height (cm)", 34.0, sticking!!.heightCm, 5.0)
        // Hand-held clip: the phone moves a little → estimated, not measured.
        assertEquals("confidence level", ConfidenceLevel.AMBER, run.confidence.level)
    }

    /**
     * `assets/22783.mp4` (bench). TODO: the plate tap below is a PLACEHOLDER — replace
     * [BENCH_TAP_X]/[BENCH_TAP_Y]/[BENCH_TAP_MS] with the real plate-hub tap (video px, upright) before
     * trusting this test. Skipped when the clip isn't in the androidTest assets.
     */
    @Test
    fun bench22783IsGreenOrAmber() = runBlocking {
        val run = runPipeline("22783.mp4", BENCH_TAP_X, BENCH_TAP_Y, BENCH_TAP_MS)
        assertTrue("no reps found", run.reps.isNotEmpty())
        assertTrue(
            "confidence level ${run.confidence.level} — expected GREEN or AMBER",
            run.confidence.level == ConfidenceLevel.GREEN || run.confidence.level == ConfidenceLevel.AMBER
        )
    }

    private class PipelineRun(
        val plate: BiggestPlate,
        val videoWidth: Int,
        val reps: List<VideoRep>,
        val confidence: MeasurementConfidence,
    )

    /** Same pipeline as the upload flow: plate at the tap → whole-video track → biggest plate, scale →
     * cleaned track → reps/metrics → measurement confidence. Skips when the clip is missing. */
    private suspend fun runPipeline(asset: String, tapX: Double, tapY: Double, tapMs: Long): PipelineRun {
        val clip = copyAsset(asset)
        assumeTrue("Put $asset in app/src/androidTest/assets to run this regression test", clip != null)
        assertTrue("OpenCV failed to initialise", OpenCvInitializer.ensureInitialized())

        val startNanos = System.nanoTime()

        // 1. The clearest plate at the tap, on the frame the tracker starts from.
        val path = clip!!.absolutePath
        val videoFrames = VideoFrames()
        val (videoWidth, videoHeight) = videoFrames.videoDimensions(path)
        val finder = PlateFinder()
        val frame = PlateFrameReader(VideoFrameSource(), videoFrames).tapped(path, tapMs, fromMs = 0L)
        val tap = PlateTap(frame.timestampMs, tapX, tapY)
        val followed = finder.clearestAt(listOf(frame to tap))?.outlines?.single()
        assertNotNull("No plate found at the tap", followed)

        // 2. Whole-video track of its centre, as in the app.
        val frames = arrayListOf(frame)
        var tracked: List<BarPathSample> = emptyList()
        val mark = RepMark(followed!!.x, followed.y, frame.timestampMs + 1, plateRadiusPx = minOf(followed.a, followed.b), outline = followed)
        PlateHubTracker(VideoFrameSource()).trackClipLive(path, mark).collect { event ->
            when (event) {
                is LiveTrackEvent.SizeFrame -> frames += event.frame
                is LiveTrackEvent.Lost -> event.reply.complete(null)
                is LiveTrackEvent.Done -> tracked = event.samples
                else -> Unit
            }
        }
        val trackedNanos = System.nanoTime()
        assertTrue("Tracking failed (lost the plate) — see logcat tag PlateHubTracker", tracked.size >= 2)

        // The biggest plate sets the scale and is where the path goes through.
        val byTime = tracked.associateBy { it.timestampMs }
        val seen = frames.distinctBy { it.timestampMs }.filter { it.timestampMs in byTime }
        val centres = seen.map { byTime.getValue(it.timestampMs).run { xPx to yPx } }
        val plate = finder.biggestAround(followed, seen, centres, listOf(tap))!!
        val line = finder.lineTo(plate, followed, seen, centres)
        val samples = shiftTrack(tracked, line)
        Log.i(TAG, "$asset followed by edge: ${tracked.any { it.byEdge }}, biggest plate moves ${"%.3f".format(line.slope)} × the followed one")
        val diameterPx = 2 * plate.outlineAt(0.0, 0.0).radius
        val metersPerPixel = metersPerPixel(PLATE_DIAMETER_M, diameterPx)
        Log.i(TAG, "$asset plate: diameter ${"%.0f".format(diameterPx)} px = ${"%.1f".format(100 * diameterPx / videoWidth)}% of width ($videoWidth px), ${scaleLabel(metersPerPixel)}")

        // 3. Metres → reps → per-rep metrics → confidence.
        val useCase = AnalyzeVideoSetUseCase()
        val cleaned = useCase.cleanTrack(samples, metersPerPixel)
        val reps = useCase.execute(cleaned, metersPerPixel = metersPerPixel, massKg = 100.0)
        val confidence = MeasurementConfidenceCalculator.compute(
            cleaned, reps.mapNotNull { it.analysis.metrics }, videoWidth, videoHeight, metersPerPixel
        )
        val endNanos = System.nanoTime()

        Log.i(
            TAG,
            "$asset analysis time: total=${(endNanos - startNanos) / 1_000_000} ms " +
                "(track=${(trackedNanos - startNanos) / 1_000_000} ms, metrics=${(endNanos - trackedNanos) / 1_000_000} ms), " +
                "frames=${samples.size}, seen all round=${"%.2f".format(plate.seenAllRound)} part hidden=${plate.partHidden}"
        )
        reps.forEach { Log.i(TAG, "$asset rep ${it.index}: ${it.analysis.metrics}") }
        Log.i(TAG, "$asset frames LOST after the jump gate: ${cleaned.count { it.interpolated }} of ${cleaned.size}")
        Log.i(TAG, "$asset confidence: $confidence")
        return PipelineRun(plate, videoWidth, reps, confidence)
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
        const val TAG = "VideoSetRegression"
        const val TAP_X = 1222.0
        const val TAP_Y = 3430.0
        const val TAP_MS = 3_000L
        const val PLATE_DIAMETER_M = 0.45
        // PLACEHOLDER — the real 22783.mp4 plate tap isn't known yet.
        const val BENCH_TAP_X = 540.0
        const val BENCH_TAP_Y = 960.0
        const val BENCH_TAP_MS = 1_000L
    }
}
