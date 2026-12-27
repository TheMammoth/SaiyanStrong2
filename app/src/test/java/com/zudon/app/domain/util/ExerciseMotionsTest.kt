package com.zudon.app.domain.util

import com.zudon.app.data.local.seed.ExerciseSeeder
import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.model.ExerciseMotions
import com.zudon.app.domain.model.MotionKind
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real files. */
class ExerciseMotionsTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val drawings = json.decodeFromString<ExerciseDrawings>(File("src/main/assets/exercise_drawings.json").readText())
    private val motions = json.decodeFromString<ExerciseMotions>(File("src/main/assets/exercise_motion.json").readText())

    @Test fun `every seeded exercise moves`() = ExerciseSeeder.DATA.forEach { assertNotNull(it.name, motions.motions[drawings.exercises[it.id]]) }

    @Test fun `every motion has its picture, and there are no others`() =
        assertEquals(motions.motions.keys, File("src/main/assets/exercise_motion").listFiles()!!.map { it.name.removeSuffix(".webp") }.toSet())

    @Test fun `the frames are as big as the units of the panel`() = assertEquals(MotionSizes.VIEW.toInt(), motions.size)

    @Test fun `frames, weights and hit fit together`() = motions.motions.forEach { (name, motion) ->
        assertEquals(name, if (motion.kind == MotionKind.CYCLE) 30 else 20, motion.frames)
        motion.weights?.let { weights ->
            assertEquals(name, motion.frames, weights.size)
            assertTrue(name, weights.all { plates -> plates.size == 2 && plates.all { it.size == 3 } })
        }
        if (motion.kind == MotionKind.CYCLE) {
            assertTrue(name, motion.seconds!! > 0)
            motion.hit?.let { assertTrue(name, it in 0 until motion.frames) }
        } else {
            assertNull(name, motion.seconds)
            assertNull(name, motion.hit)
        }
    }

    @Test fun `a word has a place in the panel and a hit`() = motions.motions.filterValues { it.word != null }.forEach { (name, motion) ->
        assertTrue(name, motion.wordAt!!.size == 2 && motion.wordAt!!.all { it > 0 && it < MotionSizes.VIEW })
        assertTrue(name, motion.kind != MotionKind.CALM && (motion.kind != MotionKind.CYCLE || motion.hit != null))
    }
}
