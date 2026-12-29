package com.zudon.app.presentation.screens.biomechanics

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.BuildTexts
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.TurnedMen
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.usecase.GetBuildTextsUseCase
import com.zudon.app.domain.usecase.MyStickman
import com.zudon.app.domain.util.BodyLengths
import com.zudon.app.domain.util.BodyStickmanBuilder
import com.zudon.app.domain.util.ManFigure
import com.zudon.app.domain.util.PressFigure
import com.zudon.app.domain.util.isDrawnFromTheSide
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the pages of the four lifts say. The man of the presses is the same for everybody, and the texts must say so. */
class LiftTextsTest {
    private val texts = Json { ignoreUnknownKeys = true }
        .decodeFromString<List<BuildTexts>>(File("src/main/assets/biomechanics/build_texts.json").readText())
    private val presses = listOf(LiftType.OVERHEAD_PRESS, LiftType.BENCH)
    private val sameForAll = "This man is the same for every body. He shows the movement, not your own lengths."

    private val repository = object : BiomechanicsRepository {
        override suspend fun getBuildTexts(archetype: Archetype, lift: LiftType) = texts.first { it.isFor(archetype, lift) }
        override suspend fun getArchetypeInfoList(): List<ArchetypeInfo> = emptyList()
        override fun getSupportedArchetypes(): List<Archetype> = Archetype.entries
        override suspend fun getManFigure(): ManFigure? = null
        override suspend fun getPressFigure(lift: LiftType): PressFigure? = null
        override suspend fun getTurnedMen(): TurnedMen? = null
        override suspend fun getTurnedPicture(file: String): ByteArray? = null
    }

    private fun factsOfMe(lift: LiftType, isEstimated: Boolean = false): List<String> {
        val body = BodyLengths.from(BodyProfile(measuredAtMs = 0, heightCm = 183.0))
        val rom = ExerciseRom(ExerciseMechanics(1, "Lift"), RomResult(32.0, RomSource.TAPE, isEstimated), tape = null, videoCount = 0)
        val me = MyStickman(
            body, BodyStickmanBuilder.build(body, lift, 32.0), rom, styles = emptyList(), style = null, hasOwnKneeTravel = false, alternatives = emptyList()
        )
        return myStickmanFacts(me, lift)
    }

    private fun claimsMyLengths(text: String) =
        listOf("from your lengths", "with your lengths", "you set below", "cm here", "your real angles").any { it in text.lowercase() }

    @Test fun `every body type has its texts in every lift`() = LiftType.entries.forEach { lift ->
        Archetype.FIXED.forEach { type ->
            val found = texts.single { it.isFor(type, lift) }
            assertTrue("$type $lift", found.mechanicalFacts.size >= 3 && found.stanceCue.isNotBlank() && found.irrelevantCue.isNotBlank())
        }
    }

    /** All lines of the page of a press: the four body types, Custom and Me. */
    private fun pagesOf(lift: LiftType): List<List<String>> = (Archetype.FIXED + Archetype.CUSTOM).map { type ->
        val found = runBlocking { GetBuildTextsUseCase(repository).execute(type, lift) }
        turnedFacts(lift, found.mechanicalFacts) + found.stanceCue + found.irrelevantCue
    } + listOf(factsOfMe(lift))

    @Test fun `a press has one text for all four body types`() = presses.forEach { lift ->
        assertEquals("$lift", null, texts.single { it.lift == lift }.archetype)
        assertEquals("$lift", 1, pagesOf(lift).take(Archetype.FIXED.size).distinct().size)
    }

    @Test fun `no text of a press says vertical`() = presses.forEach { lift ->
        pagesOf(lift).flatten().forEach { assertFalse("$lift: $it", "vertical" in it.lowercase()) }
    }

    @Test fun `a press says only once where the bar goes`() = presses.forEach { lift ->
        val common = turnedFacts(lift)
        assertEquals("$lift", 3, common.size)
        pagesOf(lift).forEachIndexed { index, page ->
            assertTrue("$lift $index", page.containsAll(common.take(2)))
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

    @Test fun `a press never says that the man has my lengths`() = presses.forEach { lift ->
        val ofMe = factsOfMe(lift)
        assertTrue("$lift", sameForAll in ofMe)
        pagesOf(lift).flatten().forEach { assertFalse("$lift: $it", claimsMyLengths(it)) }
    }

    @Test fun `the bench press says which distance the app uses`() {
        assertEquals("The app uses 32 cm for your bench press (tape).", factsOfMe(LiftType.BENCH).first())
        assertEquals("The app uses ≈ 32 cm for your bench press (tape).", factsOfMe(LiftType.BENCH, isEstimated = true).first())
        assertTrue("Your arch and grip width aren't drawn." in factsOfMe(LiftType.BENCH))
        assertTrue(factsOfMe(LiftType.OVERHEAD_PRESS).none { "The app uses" in it })
    }

    @Test fun `squat and deadlift still say that he is made from my lengths`() = listOf(LiftType.SQUAT, LiftType.DEADLIFT).forEach { lift ->
        val facts = factsOfMe(lift)
        assertEquals("This is a model made from your lengths. Your real angles can differ.", facts.last())
        assertTrue("$lift", facts.first().startsWith("The bar moves ") && "≈ " !in facts.first() && "32 cm (tape)" in facts.first())
        assertFalse("$lift", sameForAll in facts)
    }

    @Test fun `only squat and deadlift can be compared`() = LiftType.entries.forEach { lift ->
        val state = BiomechanicsVisualizerViewModel.UiState(isTurned = !lift.isDrawnFromTheSide)
        assertEquals("$lift", lift == LiftType.SQUAT || lift == LiftType.DEADLIFT, state.canCompare)
    }
}
