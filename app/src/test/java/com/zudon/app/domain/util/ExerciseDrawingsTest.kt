package com.zudon.app.domain.util

import androidx.compose.ui.graphics.vector.PathParser
import com.zudon.app.data.local.seed.ExerciseSeeder
import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.tools.squatDrawings
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real file. */
class ExerciseDrawingsTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val drawings = json.decodeFromString<ExerciseDrawings>(File("src/main/assets/exercise_drawings.json").readText())

    private val layers = drawings.drawings.values.flatMap { it.start + it.finish }

    @Test
    fun `every seeded exercise has a drawing`() = ExerciseSeeder.DATA.forEach { assertNotNull(it.name, drawings.of(it.id)) }

    @Test
    fun `every name exists`() = assertEquals(emptySet<String>(), drawings.exercises.values.toSet() - drawings.drawings.keys)

    @Test
    fun `every path can be parsed`() = layers.forEach { assertTrue(it.path, PathParser().parsePathString(it.path).toNodes().isNotEmpty()) }

    @Test
    fun `every circle has a middle and a radius`() = layers.forEach { layer -> assertTrue((layer.rings + layer.dots).all { it.size == 3 }) }

    @Test
    fun `an unknown exercise has none`() = assertNull(drawings.of(100_000))

    @Test
    fun `the squats are the man of the app`() {
        listOf(1, 19, 117).forEach { assertEquals("squat", drawings.exercises[it]) }
        assertEquals("box_squat", drawings.exercises[116])
        // Not the same after a change of the man: run scripts/make_squat_drawings.py.
        squatDrawings().forEach { (name, drawing) -> assertEquals(name, drawing, drawings.drawings[name]) }
    }

    /** docs/manga has the drawings as they were made on 2026-12-25. */
    @Test
    fun `all other drawings are the old ones`() {
        val old = json.decodeFromString<ExerciseDrawings>(File("../docs/manga/exercise_drawings.json").readText())
        val squats = squatDrawings().keys
        assertEquals(old.exercises, drawings.exercises)
        assertEquals(old.drawings - squats, drawings.drawings - squats)
    }
}
