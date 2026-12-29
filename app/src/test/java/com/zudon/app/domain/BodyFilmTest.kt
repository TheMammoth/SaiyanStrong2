package com.zudon.app.domain

import com.zudon.app.domain.model.ArmRuler
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.model.WarmupStart
import com.zudon.app.domain.repository.BodyProfileRepository
import com.zudon.app.domain.repository.LiftStyleRepository
import com.zudon.app.domain.repository.MechanicsRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import com.zudon.app.domain.usecase.GetBodyFilmUseCase
import com.zudon.app.domain.util.BarSignalBuilder
import com.zudon.app.domain.util.BodyLengths
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.GripRom
import com.zudon.app.domain.util.KnownArm
import com.zudon.app.domain.util.MeasurementConfidenceCalculator
import com.zudon.app.domain.util.RepMetricsCalculator
import com.zudon.app.domain.util.SetPower
import com.zudon.app.domain.util.TapRefusal
import com.zudon.app.domain.util.VideoRepDetector
import com.zudon.app.domain.util.powerOf
import com.zudon.app.util.barpath.trackFromText
import com.zudon.app.util.barpath.trackToText
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import kotlin.math.PI
import kotlin.math.cos

/** Pull-ups, chin-ups and dips on video: the arm is the ruler (docs/body_points_spec.md). */
class BodyFilmTest {
    private val mechanics = Json { ignoreUnknownKeys = true }
        .decodeFromString<List<ExerciseMechanics>>(File("src/main/assets/exercise_mechanics.json").readText()).associateBy { it.id }

    /** Shoulder to bar 69 cm; the tests type their own length. */
    private val body = BodyLengths.from(BodyProfile(0, heightCm = 180.0, upperArmCm = 33.0, forearmCm = 27.0))

    // Hand to shoulder is 300 px.
    private val hand = BodyPoint(400.0, 100.0)
    private val shoulder = BodyPoint(400.0, 400.0)
    private val belt = BodyPoint(420.0, 700.0)
    private val dip = listOf(hand, shoulder, belt)

    @Test fun `only the four body lifts are filmed with taps, the rest as before`() {
        val body = mechanics.values.filter { it.filmedBy?.isBody == true }.map { it.id }.toSet()
        assertEquals(setOf(52, 68, 72, 73), body)
        assertEquals(FilmKind.DIP, mechanics.getValue(52).filmedBy)
        assertEquals(FilmKind.DIP, mechanics.getValue(68).filmedBy)
        assertEquals(FilmKind.PULL_UP, mechanics.getValue(72).filmedBy)
        assertEquals(FilmKind.PULL_UP, mechanics.getValue(73).filmedBy)
        (mechanics.values.filter { it.id !in body }).forEach {
            assertEquals(it.name, if (it.canFilm) FilmKind.PLATE else null, it.filmedBy)
        }
        assertEquals(StyledLift.entries.filter { it.isGripLift }.map { it.exerciseId }.toSet(), body)
    }

    @Test fun `the warm-ups start where they did`() {
        val starts = mechanics.values.groupBy { it.warmupFrom }.mapValues { (_, lifts) -> lifts.map { it.id }.toSet() }
        assertEquals(EMPTY_BAR, starts[WarmupStart.EMPTY_BAR])
        assertEquals(FLOOR, starts[WarmupStart.FLOOR])
        assertEquals(NO_WARMUP, starts[null])
        assertEquals(mechanics.size, starts.values.sumOf { it.size })
    }

    @Test fun `the scale comes from the hand and the shoulder`() {
        assertEquals(0.002, BodyScale.metersPerPixel(dip, 60.0), 1e-12)
        val slanted = listOf(BodyPoint(0.0, 0.0), BodyPoint(180.0, 240.0))
        assertEquals(0.002, BodyScale.metersPerPixel(slanted, 60.0), 1e-12)
    }

    @Test fun `a wide grip makes the arm look shorter from the side`() {
        // The share an arm of 69 cm loses, taken off the 60 cm to the wrist.
        val seen = mapOf(40.0 to 59.992, 50.0 to 59.765, 65.0 to 58.823)
        seen.forEach { (gripCm, expected) -> assertEquals("$gripCm", expected, BodyScale.seenArmCm(60.0, FilmKind.DIP, gripCm, body), 0.001) }
        // A typed length loses the same share.
        assertEquals(68.627, BodyScale.seenArmCm(70.0, FilmKind.DIP, 65.0, body), 0.001)
        // No style, no width, or no body.
        assertEquals(60.0, BodyScale.seenArmCm(60.0, FilmKind.DIP, null, body), 0.0)
        assertEquals(60.0, BodyScale.seenArmCm(60.0, FilmKind.DIP, 65.0, null), 0.0)
        // From behind the whole arm is seen.
        assertEquals(60.0, BodyScale.seenArmCm(60.0, FilmKind.PULL_UP, 90.0, body), 0.0)
    }

    @Test fun `the grip width from two hands`() {
        assertEquals(74.0, BodyScale.gripWidthCm(dip + BodyPoint(770.0, 100.0), 0.002)!!, 1e-9)
        assertNull(BodyScale.gripWidthCm(dip, 0.002))
        assertEquals(4, BodyScale.pointCount(FilmKind.PULL_UP))
        assertEquals(3, BodyScale.pointCount(FilmKind.DIP))
    }

    @Test fun `taps that can't be used are refused`() {
        fun refusal(vararg points: BodyPoint) = BodyScale.refusal(points.toList(), 1000, 1000, armCm = 60.0)
        assertNull(refusal(hand, shoulder, belt))
        assertEquals(TapRefusal.OUTSIDE, refusal(BodyPoint(-1.0, 50.0)))
        assertEquals(TapRefusal.OUTSIDE, refusal(hand, BodyPoint(400.0, 1001.0)))
        assertEquals(TapRefusal.ARM_TOO_SMALL, refusal(hand, BodyPoint(400.0, 179.0)))
        assertNull(refusal(hand, BodyPoint(400.0, 181.0)))
        // 5 px per cm: the pattern goes 30 px to each side.
        assertEquals(TapRefusal.BELT_CUT_OFF, refusal(hand, shoulder, BodyPoint(20.0, 700.0)))
        assertEquals(TapRefusal.BELT_CUT_OFF, refusal(hand, shoulder, BodyPoint(400.0, 980.0)))
    }

    @Test fun `measured or estimated arm`() {
        assertTrue(KnownArm.of(BodyProfile(0, heightCm = 180.0, upperArmCm = 33.0, forearmCm = 27.0), FilmKind.PULL_UP).isMeasured)
        assertFalse(KnownArm.of(BodyProfile(0, heightCm = 180.0), FilmKind.PULL_UP).isMeasured)
        assertFalse(KnownArm.of(BodyProfile(0, heightCm = 180.0, upperArmCm = 33.0), FilmKind.PULL_UP).isMeasured)
    }

    private fun dipArm(heightCm: Double, upperArmCm: Double? = 36.0, forearmCm: Double? = 29.0, knuckleHeightCm: Double? = null) =
        KnownArm.of(BodyProfile(0, heightCm = heightCm, upperArmCm = upperArmCm, forearmCm = forearmCm, knuckleHeightCm = knuckleHeightCm), FilmKind.DIP)

    @Test fun `on a dip the arm is upper arm and forearm, nothing for the hand`() {
        listOf(155.0, 170.0, 180.0, 190.0, 205.0).forEach { heightCm ->
            // A knuckle height goes to the hand, so it changes nothing here: a likely one, and an impossible one.
            listOf(null, heightCm * 0.43, 50.0).forEach { knuckleHeightCm ->
                val arm = dipArm(heightCm, knuckleHeightCm = knuckleHeightCm)
                assertEquals("$heightCm, $knuckleHeightCm", 65.0, arm.rulerCm, 1e-9)
                assertTrue(arm.isMeasured)
            }
        }
    }

    @Test fun `a missing or impossible part of the arm is estimated from the height`() {
        // Forearm 14.6% and upper arm 18.6% of 180 cm.
        listOf(
            dipArm(180.0, forearmCm = null) to 62.28, dipArm(180.0, upperArmCm = null) to 62.48, dipArm(180.0, null, null) to 59.76,
            dipArm(180.0, forearmCm = 12.0) to 62.28, dipArm(180.0, forearmCm = null, knuckleHeightCm = 78.0) to 62.28
        ).forEach { (arm, expectedCm) ->
            assertEquals(expectedCm, arm.rulerCm, 1e-9)
            assertFalse(arm.isMeasured)
        }
    }

    @Test fun `a dip with a grip of 50 and 65 cm loses the same share as before`() {
        val arm = dipArm(180.0)
        fun seenCm(gripCm: Double) = BodyScale.seenArmCm(arm.rulerCm, FilmKind.DIP, gripCm, arm.body)
        assertEquals(64.779, seenCm(50.0), 0.001)
        assertEquals(63.893, seenCm(65.0), 0.001)
        listOf(50.0, 65.0).forEach { gripCm ->
            // The arm to the bar is 74 cm; v0.167.0 took the scale from it.
            val seenToBarCm = 74.0 - GripRom.lostCm(gripCm, arm.body)
            assertEquals(seenToBarCm / 74.0, seenCm(gripCm) / 65.0, 1e-9)
        }
    }

    @Test fun `pull-ups have the numbers of v0_167_0`() {
        fun arm(knuckleHeightCm: Double?) = KnownArm.of(
            BodyProfile(0, heightCm = 180.0, upperArmCm = 36.0, forearmCm = 29.0, knuckleHeightCm = knuckleHeightCm), FilmKind.PULL_UP
        )
        // With the hand: 5% of the height, or down to the knuckles.
        assertEquals(74.0, arm(null).rulerCm, 1e-9)
        assertEquals(180 * 0.818 - 78, arm(78.0).rulerCm, 1e-9)
        assertEquals(74.0, BodyScale.seenArmCm(74.0, FilmKind.PULL_UP, 85.0, arm(null).body), 0.0)
        assertEquals(0.74 / 300, BodyScale.metersPerPixel(dip, 74.0), 1e-12)
        assertEquals(0.386 * 175, BodyScale.usualArmCm(FilmKind.PULL_UP), 1e-9)
        assertEquals(0.332 * 175, BodyScale.usualArmCm(FilmKind.DIP), 1e-9)
    }

    private inline fun <reified T> fake(answers: Map<String, Any?>): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, arguments ->
            when (val answer = answers[method.name] ?: error("${method.name} was not expected")) {
                is Function1<*, *> -> @Suppress("UNCHECKED_CAST") (answer as (Any?) -> Any?)(arguments?.firstOrNull())
                else -> answer
            }
        } as T

    private fun useCase(vararg bodyweights: BodyWeightLog) = GetBodyFilmUseCase(
        fake<MechanicsRepository>(mapOf("get" to { id: Any? -> mechanics[id as Int] })),
        fake<BodyProfileRepository>(emptyMap()), fake<LiftStyleRepository>(emptyMap()),
        fake<UserRepository>(mapOf("getBodyWeightLogs" to flowOf(bodyweights.toList())))
    )

    @Test fun `the weight that moves is the one of the kJ`() = runBlocking {
        val at100 = useCase(BodyWeightLog(id = 1, weightKg = 100.0, dateMs = 1_000), BodyWeightLog(id = 2, weightKg = 90.0, dateMs = 9_000))
        // Logged as his bodyweight and what he added; 95% of him moves.
        assertEquals(95.0, at100.powerKg(72, loggedKg = 100.0, filmedMs = 2_000), 1e-9)
        assertEquals(115.0, at100.powerKg(72, loggedKg = 120.0, filmedMs = 2_000), 1e-9)
        assertEquals(135.0, at100.powerKg(52, loggedKg = 140.0, filmedMs = 2_000), 1e-9)
        assertEquals(95.0, at100.powerKg(72, loggedKg = 0.0, filmedMs = 2_000), 1e-9)
        // The bodyweight closest to the day of the video.
        assertEquals(85.5, at100.powerKg(72, loggedKg = 90.0, filmedMs = 8_000), 1e-9)
        assertEquals(120.0, useCase().powerKg(72, loggedKg = 120.0, filmedMs = 2_000), 0.0)
    }

    /** Heights in m, 30 frames per second, 1 px = 2 mm. */
    private fun track(vararg moves: Pair<Double, Double>): List<BarPathSample> {
        val samples = ArrayList<BarPathSample>()
        var from = 0.0
        var startS = 0.0
        var frame = 0
        for ((seconds, to) in moves) {
            while (frame / 30.0 < startS + seconds) {
                val share = (frame / 30.0 - startS) / seconds
                val height = from + (to - from) * (1 - cos(PI * share)) / 2
                samples += BarPathSample(timestampMs = frame * 1000L / 30, xPx = 300.0, yPx = 700.0 - height * 500)
                frame++
            }
            startS += seconds
            from = to
        }
        return samples
    }

    private val dips = track(1.0 to 0.0, 1.0 to -0.35, 0.8 to 0.0, 0.5 to 0.0, 1.0 to -0.35, 0.8 to 0.0, 0.5 to 0.0, 1.0 to -0.35, 0.8 to 0.0, 1.0 to 0.0)
    private val pullUps = track(1.0 to 0.0, 0.8 to 0.5, 1.0 to 0.0, 0.5 to 0.0, 0.8 to 0.5, 1.0 to 0.0, 0.5 to 0.0, 0.8 to 0.5, 1.0 to 0.0, 1.0 to 0.0)

    private fun reps(samples: List<BarPathSample>): Pair<Boolean, List<RepMetrics>> {
        val signal = BarSignalBuilder.build(samples, metersPerPixel = 0.002)!!
        val detection = VideoRepDetector.detect(signal)
        return detection.concentricFirst to RepMetricsCalculator.compute(signal, detection)
    }

    @Test fun `three dips, down first`() {
        val (isUpFirst, reps) = reps(dips)
        assertFalse(isUpFirst)
        assertEquals(3, reps.size)
        reps.forEach { assertEquals(35.0, it.romCm, 2.0) }
    }

    @Test fun `three pull-ups, up first`() {
        val (isUpFirst, reps) = reps(pullUps)
        assertTrue(isUpFirst)
        assertEquals(3, reps.size)
        reps.forEach { assertEquals(50.0, it.romCm, 2.0) }
    }

    private val ruler = ArmRuler(armCm = 60.0, powerKg = 115.0)
    private val filmed = pullUps.map { it.copy(ruler = ruler) }

    @Test fun `the same power when it's opened again`() {
        val opened = trackFromText(trackToText(filmed))
        assertTrue(opened.all { it.ruler == ruler })
        fun watts(samples: List<BarPathSample>) =
            AnalyzeVideoSetUseCase().execute(samples, 0.002, samples.first().ruler!!.powerKg).map { it.analysis.meanPowerWatts }
        assertEquals(watts(filmed), watts(opened))
        assertTrue(watts(opened).all { it > 0.0 })
    }

    @Test fun `power of a set logged with 0 kg`() {
        fun video(watts: Double) = VideoAnalysisSummary(1, 1, null, isPr = false, confidence = ConfidenceLevel.AMBER, massKg = 0.0, meanPowerWatts = watts)
        assertEquals(SetPower(400.0, estimated = true), powerOf(video(400.0), 0.0))
        assertNull(powerOf(video(400.0), 20.0))
        assertNull(powerOf(video(0.0), 0.0))
    }

    @Test fun `an old track file opens`() {
        val old = trackToText(pullUps)
        assertFalse(old, old.contains("\"arm\""))
        assertTrue(trackFromText(old).all { it.ruler == null })
        assertEquals(pullUps.size, trackFromText(old).size)
    }

    @Test fun `a track saved by v0_167_0 opens with the same numbers`() {
        // Shoulder to bar, as it was for dips too: it's kept as it is, and the scale is saved with the analysis.
        val saved = dips.map { it.copy(ruler = ArmRuler(armCm = 74.0, powerKg = 135.0)) }
        val opened = trackFromText(trackToText(saved))
        assertTrue(opened.all { it.ruler == ArmRuler(armCm = 74.0, powerKg = 135.0) })
        fun numbers(samples: List<BarPathSample>) =
            AnalyzeVideoSetUseCase().execute(samples, 0.002, samples.first().ruler!!.powerKg).map { it.analysis.metrics to it.analysis.meanPowerWatts }
        assertEquals(3, numbers(opened).size)
        assertEquals(numbers(saved), numbers(opened))
    }

    @Test fun `never better than an estimate`() {
        val metrics = reps(pullUps).second
        fun level(samples: List<BarPathSample>) = MeasurementConfidenceCalculator.compute(
            samples.map { it.copy(homography = STILL, homographyAccepted = true, inliers = 200) }, metrics, 1000, 1000
        )
        assertEquals(ConfidenceLevel.GREEN, level(pullUps).level)
        assertEquals(ConfidenceLevel.AMBER, level(filmed).level)
        assertTrue(level(filmed).armIsRuler)
        assertFalse(level(pullUps).armIsRuler)
    }

    private companion object {
        val STILL = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        val EMPTY_BAR = setOf(
            1, 3, 4, 5, 19, 20, 22, 25, 28, 29, 30, 38, 40, 41, 42, 43, 51, 54, 58, 63, 65, 78, 86, 89, 93, 94, 111, 112,
            113, 116, 117, 118, 119, 124, 131, 133, 136, 140, 142, 143, 147, 148, 149
        )
        val FLOOR = setOf(2, 26, 27, 37, 39)
        /** Holds, carries and lifts with the own body. */
        val NO_WARMUP = setOf(
            13, 24, 34, 35, 36, 50, 52, 68, 69, 72, 73, 98, 100, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 114,
            115
        )
    }
}
