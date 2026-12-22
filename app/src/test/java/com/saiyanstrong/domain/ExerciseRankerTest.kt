package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.util.ExerciseRanker
import com.saiyanstrong.domain.util.ExerciseRanker.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseRankerTest {
    private val day = 86_400_000L
    private val now = 1_000 * day

    private fun ex(id: Int, name: String) = Exercise(
        id = id, name = name, category = ExerciseCategory.PUSH,
        primaryMuscles = listOf(MuscleGroup.PECTORALIS_MAJOR), secondaryMuscles = emptyList(),
        lottieAsset = "", svgAssetName = ""
    )

    private val bench = ex(3, "Bench Press (Barbell)")
    private val dbBench = ex(44, "Bench Press (Dumbbell)")
    private val incline = ex(42, "Incline Bench Press (Barbell)")
    private val squat = ex(1, "Squat (Barbell)")
    private val zottman = ex(95, "Zottman Curl")
    private val ohp = ex(4, "Overhead Press (Barbell)")
    private val pullUp = ex(72, "Pull-Up")
    private val all = listOf(zottman, incline, dbBench, squat, bench, ohp, pullUp)

    @Test fun `empty search orders recent, then done before, then popular, then A-Z`() {
        val usage = mapOf(
            incline.id to ExerciseUsage(count = 2, lastUsedMs = now - 3 * day),   // recent
            dbBench.id to ExerciseUsage(count = 9, lastUsedMs = now - 90 * day)   // done before
        )
        val ranked = ExerciseRanker.rank(all, usage, query = "", nowMs = now)
        assertEquals(listOf(incline, dbBench), ranked.take(2).map { it.exercise })
        assertEquals(listOf(Section.RECENT, Section.YOURS), ranked.take(2).map { it.section })
        // Popular lifts in their fixed order, then the rest A–Z.
        assertEquals(listOf(squat, bench, ohp, pullUp, zottman), ranked.drop(2).map { it.exercise })
        assertEquals(Section.OTHER, ranked.last().section)
    }

    @Test fun `more uses rank higher inside a section`() {
        val usage = mapOf(
            bench.id to ExerciseUsage(3, now - day),
            squat.id to ExerciseUsage(10, now - 2 * day)
        )
        val ranked = ExerciseRanker.rank(all, usage, "", now)
        assertEquals(listOf(squat, bench), ranked.take(2).map { it.exercise })
    }

    @Test fun `words in any order and brackets ignored`() {
        val ranked = ExerciseRanker.rank(all, emptyMap(), "barbell bench", now).map { it.exercise }
        assertEquals(setOf(bench, incline), ranked.toSet())
    }

    @Test fun `search keeps your most used first within the same match quality`() {
        val usage = mapOf(dbBench.id to ExerciseUsage(12, now - day))
        val ranked = ExerciseRanker.rank(all, usage, "bench", now).map { it.exercise }
        // Name starts with "bench" (bench, dbBench) beats a later word (incline); your dbBench first.
        assertEquals(listOf(dbBench, bench, incline), ranked)
    }

    @Test fun `gym shorthand and joined words are understood`() {
        assertEquals(listOf(ohp), ExerciseRanker.rank(all, emptyMap(), "ohp", now).map { it.exercise })
        assertEquals(listOf(dbBench), ExerciseRanker.rank(all, emptyMap(), "db bench", now).map { it.exercise })
        assertEquals(listOf(pullUp), ExerciseRanker.rank(all, emptyMap(), "pullup", now).map { it.exercise })
    }

    @Test fun `plural query finds the singular name`() {
        assertEquals(listOf(zottman), ExerciseRanker.rank(all, emptyMap(), "curls", now).map { it.exercise })
    }

    @Test fun `no match returns nothing and A-Z mode ignores usage`() {
        assertEquals(emptyList<Exercise>(), ExerciseRanker.rank(all, emptyMap(), "snatch", now).map { it.exercise })
        val usage = mapOf(zottman.id to ExerciseUsage(50, now))
        val alpha = ExerciseRanker.rank(all, usage, "", now, alphabetical = true).map { it.exercise.name }
        assertEquals(alpha.sortedBy { it.lowercase() }, alpha)
    }

    @Test fun `match quality levels`() {
        val q = ExerciseRanker.tokens("press")
        assertEquals(1, ExerciseRanker.matchQuality("Bench Press (Barbell)", q, "press"))
        assertEquals(0, ExerciseRanker.matchQuality("Press Around", q, "press"))
        assertNull(ExerciseRanker.matchQuality("Squat (Barbell)", q, "press"))
    }
}
