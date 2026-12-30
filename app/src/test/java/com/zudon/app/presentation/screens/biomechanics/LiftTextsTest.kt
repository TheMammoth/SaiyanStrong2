package com.zudon.app.presentation.screens.biomechanics

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.BuildTexts
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.usecase.GetBuildTextsUseCase
import com.zudon.app.domain.usecase.MyStickman
import com.zudon.app.domain.util.BodyLengths
import com.zudon.app.domain.util.BodyStickmanBuilder
import com.zudon.app.domain.util.Limb
import com.zudon.app.domain.util.ManFigure
import com.zudon.app.domain.util.PressFigure
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the pages of the four lifts say. */
class LiftTextsTest {
    private val texts = Json { ignoreUnknownKeys = true }
        .decodeFromString<List<BuildTexts>>(File("src/main/assets/biomechanics/build_texts.json").readText())
    private val presses = listOf(LiftType.OVERHEAD_PRESS, LiftType.BENCH)
    private val model = "This is a model made from your lengths. Your real angles can differ."

    private val repository = object : BiomechanicsRepository {
        override suspend fun getBuildTexts(archetype: Archetype, lift: LiftType) = texts.first { it.isFor(archetype, lift) }
        override suspend fun getArchetypeInfoList(): List<ArchetypeInfo> = emptyList()
        override fun getSupportedArchetypes(): List<Archetype> = Archetype.entries
        override suspend fun getManFigure(): ManFigure? = null
        override suspend fun getPressFigure(lift: LiftType): PressFigure? = null
    }

    private fun factsOfMe(lift: LiftType, isEstimated: Boolean = false, style: LiftStyle? = null): List<String> {
        val body = BodyLengths.from(BodyProfile(measuredAtMs = 0, heightCm = 183.0))
        val rom = ExerciseRom(ExerciseMechanics(1, "Lift"), RomResult(32.0, RomSource.TAPE, isEstimated), tape = null, videoCount = 0)
        val me = MyStickman(
            body, BodyStickmanBuilder.build(body, lift, 32.0), rom, styles = emptyList(), style = style, hasOwnKneeTravel = false, alternatives = emptyList()
        )
        return myStickmanFacts(me, lift)
    }

    @Test fun `every body type has its texts in every lift`() = LiftType.entries.forEach { lift ->
        Archetype.FIXED.forEach { type ->
            val found = texts.single { it.isFor(type, lift) }
            assertTrue("$type $lift", found.mechanicalFacts.size >= 3 && found.stanceCue.isNotBlank() && found.irrelevantCue.isNotBlank())
        }
    }

    /** All lines of the page of a press: the four body types, Custom and Me. */
    private fun pagesOf(lift: LiftType): List<List<String>> = (Archetype.FIXED + Archetype.CUSTOM).map { type ->
        val found = runBlocking { GetBuildTextsUseCase(repository).execute(type, lift) }
        turnedFacts(lift, found.mechanicalFacts, type) + found.stanceCue + found.irrelevantCue
    } + listOf(factsOfMe(lift))

    @Test fun `a press has one text for all four body types`() = presses.forEach { lift ->
        assertEquals("$lift", null, texts.single { it.lift == lift }.archetype)
        val armLines = listOf("The arms are long here, so the bar has a longer way.", "The arms are short here, so the bar has a shorter way.")
        val pages = Archetype.FIXED.zip(pagesOf(lift)).toMap()
        assertEquals("$lift", 1, pages.values.map { it - armLines.toSet() }.distinct().size)
        assertEquals(listOf(armLines[0]), pages.getValue(Archetype.LONG_FEMUR).filter { it in armLines })
        assertEquals(listOf(armLines[1]), pages.getValue(Archetype.SHORT_FEMUR).filter { it in armLines })
        listOf(Archetype.PROPORTIONAL, Archetype.WIDE_HIP).forEach { type -> assertTrue(pages.getValue(type).none { it in armLines }) }
    }

    @Test fun `no text of a press says vertical`() = presses.forEach { lift ->
        pagesOf(lift).flatten().forEach { assertFalse("$lift: $it", "vertical" in it.lowercase()) }
    }

    @Test fun `a press says only once where the bar goes`() = presses.forEach { lift ->
        val common = turnedFacts(lift)
        assertEquals("$lift", 2, common.size)
        pagesOf(lift).forEachIndexed { index, page ->
            assertTrue("$lift $index", common.first() in page)
            assertEquals("$lift $index", index >= Archetype.FIXED.size, common.last() in page)
        }
    }

    @Test fun `every degree sign of a sentence is from the phone's font`() {
        val sentence = "At the bottom, your shins lean 32° forward and your torso 41°."
        val shown = withNormalDegrees(sentence)
        assertEquals(sentence, shown.text)
        assertEquals(listOf("°", "°"), shown.spanStyles.map { shown.text.substring(it.start, it.end) })
        assertEquals("39°", degrees(39).text)
    }

    @Test fun `a press doesn't say any more that he is the same for every body`() = presses.forEach { lift ->
        pagesOf(lift).flatten().forEach { assertFalse("$lift: $it", "same for every body" in it || "not your own" in it) }
        assertEquals("$lift", model, factsOfMe(lift).last())
    }

    @Test fun `every lift has a line for each of the eight lengths`() = LiftType.entries.forEach { lift ->
        val lines = lengthTexts(lift)
        assertEquals("$lift", Limb.entries.toSet(), lines.map { it.first }.toSet())
        assertEquals("$lift", Limb.entries.size, lines.size)
        assertTrue("$lift", lines.all { it.second.isNotBlank() })
    }

    @Test fun `the bench press says which distance the app uses`() {
        assertEquals("The app uses 32 cm for your bench press (tape).", factsOfMe(LiftType.BENCH).first())
        assertEquals("The app uses ≈ 32 cm for your bench press (tape).", factsOfMe(LiftType.BENCH, isEstimated = true).first())
        assertTrue("Your arch isn't drawn. The grip width is an estimate." in factsOfMe(LiftType.BENCH))
        val withGrip = LiftStyle(id = 31, exerciseId = 3, name = "Wide", gripWidthCm = 75.0)
        assertTrue("Your arch isn't drawn." in factsOfMe(LiftType.BENCH, style = withGrip))
        assertTrue(factsOfMe(LiftType.OVERHEAD_PRESS).none { "The app uses" in it })
    }

    @Test fun `squat and deadlift still say that he is made from my lengths`() = listOf(LiftType.SQUAT, LiftType.DEADLIFT).forEach { lift ->
        val facts = factsOfMe(lift)
        assertEquals(model, facts.last())
        assertTrue("$lift", facts.first().startsWith("The bar moves ") && "≈ " !in facts.first() && "32 cm (tape)" in facts.first())
    }
}
