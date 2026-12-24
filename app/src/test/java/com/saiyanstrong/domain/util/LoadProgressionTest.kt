package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Test

class LoadProgressionTest {

    private fun target(kg: Double, reps: Int, top: Int = reps, type: SetType = SetType.WORK, amrap: Boolean = false) =
        TemplateSet(type, reps, top, amrap, TargetLoad.KG, targetKg = kg)

    private fun log(kg: Double, reps: Int, type: SetType = SetType.WORK) = SetLog(setNumber = 1, weightKg = kg, reps = reps, setType = type)

    private fun earned(targets: List<TemplateSet>, vararg logged: SetLog, progressionKg: Double? = 2.5): Map<Int, Double> =
        LoadProgression.earned(listOf(TemplateExercise(1, sets = targets, progressionKg = progressionKg)), mapOf(1 to logged.toList()))

    private val goesUp = mapOf(1 to 2.5)
    private val stays = emptyMap<Int, Double>()

    @Test
    fun `all reps done goes up, a missed rep, set or kg does not`() {
        val plan = listOf(target(100.0, 5), target(100.0, 5))
        assertEquals(goesUp, earned(plan, log(100.0, 5), log(102.5, 6)))
        assertEquals(stays, earned(plan, log(100.0, 5), log(100.0, 4)))
        assertEquals(stays, earned(plan, log(100.0, 5)))
        assertEquals(stays, earned(plan, log(100.0, 5), log(95.0, 5)))
    }

    @Test
    fun `off without the rule or without a fixed kg`() {
        assertEquals(stays, earned(listOf(target(100.0, 5)), log(100.0, 5), progressionKg = null))
        val percent = TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0)
        assertEquals(stays, earned(listOf(percent), log(100.0, 5)))
    }

    @Test
    fun `a range needs its top, or more needs its lowest`() {
        assertEquals(stays, earned(listOf(target(60.0, 8, top = 12)), log(60.0, 11)))
        assertEquals(goesUp, earned(listOf(target(60.0, 8, top = 12)), log(60.0, 12)))
        assertEquals(goesUp, earned(listOf(target(60.0, 5, amrap = true)), log(60.0, 5)))
    }

    @Test
    fun `warm-ups don't count and the order doesn't matter`() {
        val plan = listOf(target(60.0, 5, type = SetType.WARMUP), target(100.0, 5), target(90.0, 8))
        assertEquals(goesUp, earned(plan, log(100.0, 8), log(100.0, 5)))
        assertEquals(stays, earned(plan, log(100.0, 5), log(90.0, 8, SetType.WARMUP)))
    }

    @Test
    fun `added kg goes on work sets of exercises with the rule`() {
        val sets = listOf(target(60.0, 5, type = SetType.WARMUP), target(100.0, 5))
        val exercises = listOf(TemplateExercise(1, sets = sets, progressionKg = 2.5), TemplateExercise(2, sets = sets))
        val result = LoadProgression.withAdded(exercises, mapOf(1 to 5.0, 2 to 5.0))
        assertEquals(listOf(60.0, 105.0), result[0].sets.map { it.targetKg })
        assertEquals(listOf(60.0, 100.0), result[1].sets.map { it.targetKg })
    }
}
