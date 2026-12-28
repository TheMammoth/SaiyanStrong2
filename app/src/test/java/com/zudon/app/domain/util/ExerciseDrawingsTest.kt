package com.zudon.app.domain.util

import androidx.compose.ui.graphics.vector.PathParser
import com.zudon.app.data.local.seed.ExerciseSeeder
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.model.ExerciseDrawings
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

    private val layers = drawings.drawings.values.flatMap { it.start + it.finish + it.tile }

    @Test
    fun `every seeded exercise has a start, a finish and a tile`() = ExerciseSeeder.DATA.forEach { exercise ->
        val drawing = drawings.of(exercise.id)
        assertNotNull(exercise.name, drawing)
        listOf(drawing!!.start, drawing.finish, drawing.tile).forEach { side ->
            assertTrue(exercise.name, side.any { it.tone == DrawingTone.BODY })
        }
    }

    @Test
    fun `the muscles lie on the body`() = drawings.drawings.forEach { (name, drawing) ->
        listOf(drawing.start, drawing.finish, drawing.tile).map { side -> side.map { it.tone } }.forEach { tones ->
            assertTrue(name, tones.drop(tones.lastIndexOf(DrawingTone.BODY) + 1).all { it.isOnBody })
            assertTrue(name, tones.take(tones.lastIndexOf(DrawingTone.BODY)).none { it.isOnBody })
        }
    }

    /** The muscle of 136, Smith Machine Shoulder Press, is hidden. */
    @Test
    fun `every seeded exercise shows its main muscle`() = ExerciseSeeder.DATA.filter { it.id != 136 }.forEach { exercise ->
        val drawing = drawings.of(exercise.id)!!
        assertTrue(exercise.name, (drawing.start + drawing.finish + drawing.tile).any { it.tone == DrawingTone.MUSCLE })
    }

    @Test
    fun `helping muscles are painted before the main ones`() = drawings.drawings.forEach { (name, drawing) ->
        listOf(drawing.start, drawing.finish, drawing.tile).map { side -> side.map { it.tone } }.forEach { tones ->
            val main = tones.indexOf(DrawingTone.MUSCLE)
            assertTrue(name, main < 0 || tones.lastIndexOf(DrawingTone.HELPER) < main)
        }
    }

    @Test
    fun `there are only four tones`() = assertEquals(
        setOf("body", "machine", "helper", "muscle"),
        Regex("\"tone\":\"([^\"]*)\"").findAll(File("src/main/assets/exercise_drawings.json").readText()).map { it.groupValues[1] }.toSet()
    )

    @Test
    fun `the pictures without an exercise take a drawing, only the plate has none`() = HeroPose.entries.forEach { pose ->
        assertEquals(pose.name, pose != HeroPose.PLATE, pose.exerciseId?.let(drawings::of) != null)
    }

    @Test
    fun `every name exists`() = assertEquals(emptySet<String>(), drawings.exercises.values.toSet() - drawings.drawings.keys)

    @Test
    fun `every path can be parsed`() = layers.forEach { assertTrue(it.path, PathParser().parsePathString(it.path).toNodes().isNotEmpty()) }

    @Test
    fun `every circle has a middle and a radius`() = layers.forEach { layer -> assertTrue((layer.rings + layer.dots).all { it.size == 3 }) }

    @Test
    fun `an unknown exercise has none`() = assertNull(drawings.of(100_000))
}
