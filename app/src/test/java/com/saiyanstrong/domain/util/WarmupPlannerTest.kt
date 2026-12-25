package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.ChangedWarmup
import com.saiyanstrong.domain.model.ExerciseMechanics
import com.saiyanstrong.domain.model.LoadMode
import com.saiyanstrong.domain.model.MechanicsType
import com.saiyanstrong.domain.model.WarmupGoal
import com.saiyanstrong.domain.model.WarmupJumps
import com.saiyanstrong.domain.model.WarmupPlan
import com.saiyanstrong.domain.model.WarmupSettings
import com.saiyanstrong.domain.model.WarmupStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupPlannerTest {

    private fun goal(kg: Double, reps: Int, start: WarmupStart = WarmupStart.EMPTY_BAR, stepKg: Double = 2.5, doneKg: Double? = null) =
        WarmupGoal(kg, reps, start, stepKg, doneKg)

    private fun plan(goal: WarmupGoal, settings: WarmupSettings = WarmupSettings()) = WarmupPlanner.plan(goal, settings)

    /** "20×5, 60×3" */
    private fun WarmupPlan.text() = sets.joinToString { "${it.weightKg.toString().removeSuffix(".0")}×${it.reps}" }

    private val squat = goal(240.0, 1)

    @Test
    fun `the six examples of the spec`() {
        assertEquals("20×5, 70×5, 110×5, 150×3, 180×2, 205×1, 220×1", plan(squat).text())
        assertEquals("60×5, 110×5, 150×3, 185×2, 215×1, 230×1", plan(goal(250.0, 1, WarmupStart.FLOOR)).text())
        assertEquals("60×5, 100×5, 130×3, 160×2, 180×1, 195×1", plan(goal(220.0, 4, WarmupStart.FLOOR)).text())
        assertEquals("20×5, 65×5, 105×2, 125×1", plan(goal(140.0, 4)).text())
        assertEquals("20×5, 60×3, 80×1", plan(goal(100.0, 8)).text())
        assertEquals("20×5, 52.5×1", plan(goal(60.0, 5)).text())
    }

    @Test
    fun `reps at the start count only under half of the work set`() {
        assertEquals("60×3, 90×1", plan(goal(100.0, 5, WarmupStart.FLOOR)).text())
        assertEquals("20×1, 70×1, 110×1, 150×1, 180×1, 205×1, 220×1", plan(squat, WarmupSettings(startReps = 1)).text())
        assertEquals("20×10, 70×10, 110×10, 150×3, 180×2, 205×1, 220×1", plan(squat, WarmupSettings(startReps = 10)).text())
    }

    @Test
    fun `every slider at both ends`() {
        assertEquals("20×5", plan(squat, WarmupSettings(setCount = 1)).text())
        assertEquals(10, plan(squat, WarmupSettings(setCount = 10)).sets.size)
        assertEquals("20×5, 55×5, 85×5, 120×3, 155×3, 185×2, 220×1", plan(squat, WarmupSettings(jumps = WarmupJumps.EVEN)).text())
        assertTrue(plan(squat, WarmupSettings(jumps = WarmupJumps.SMALLER)).sets[1].weightKg > 70.0)
        assertEquals(160.0, plan(squat, WarmupSettings(startKg = 160.0)).sets.first().weightKg, 0.0)
        listOf(1.0, 10.0).forEach { roundKg ->
            assertTrue(plan(squat, WarmupSettings(roundKg = roundKg)).sets.all { it.weightKg % roundKg == 0.0 })
        }
        assertEquals(300, plan(squat, WarmupSettings(restSec = 300)).restSec)
        assertEquals(30, WarmupPlanner.REST_OPTIONS.first())
        assertEquals(300, WarmupPlanner.REST_OPTIONS.last())
    }

    @Test
    fun `the start goes from the empty bar to 70 percent`() {
        assertEquals(listOf(20.0, 40.0, 50.0, 60.0, 70.0), plan(goal(100.0, 5)).startOptions)
        // The one in use is always there, and a lower one too.
        assertEquals(listOf(20.0, 40.0, 60.0), plan(goal(60.0, 5, WarmupStart.FLOOR)).startOptions)
        assertEquals(listOf(20.0), plan(goal(25.0, 5)).startOptions)
        assertEquals(listOf(2.0, 4.0, 6.0, 8.0, 10.0, 12.0, 14.0), plan(goal(20.0, 8, WarmupStart.SHARE, stepKg = 2.0)).startOptions)
    }

    @Test
    fun `too light for a warm-up`() {
        assertEquals("", plan(goal(20.0, 5)).text())
        assertEquals("", plan(goal(60.0, 5, WarmupStart.FLOOR)).text())
        assertEquals("", plan(goal(0.0, 5, WarmupStart.SHARE)).text())
        assertEquals("20×5, 52.5×1", plan(goal(60.0, 5, WarmupStart.FLOOR), WarmupSettings(startKg = 20.0)).text())
    }

    @Test
    fun `dumbbells and machines start at 40 percent`() {
        val dumbbells = plan(goal(50.0, 8, WarmupStart.SHARE, stepKg = 2.0))
        assertEquals("20×5, 42×1", dumbbells.text())
        assertEquals(listOf(1.0, 2.0, 2.5, 5.0), dumbbells.roundOptions)
        assertEquals("120×5, 155×3, 185×3, 215×2, 235×2, 245×1", plan(goal(300.0, 8, WarmupStart.SHARE)).text())
        assertEquals("15×5, 32.5×1", plan(goal(40.0, 10, WarmupStart.SHARE)).text())
    }

    @Test
    fun `a set changed by hand fits the next work weight`() {
        val first = plan(squat)
        var settings = WarmupPlanner.change(WarmupSettings(), squat, first, first.sets[3], steps = 1, reps = -1)
        val changed = plan(squat, settings)
        assertEquals("20×5, 70×5, 110×5, 155×2, 180×2, 205×1, 220×1", changed.text())
        assertEquals(listOf(3), changed.sets.filter { it.isChanged }.map { it.place })
        settings = WarmupPlanner.toRemember(settings, changed)
        assertEquals(7, settings.setCount)
        // 155 of 240 is 64.6%, of 200 kg that's 130 kg.
        assertEquals(130.0, plan(goal(200.0, 1), settings).sets[3].weightKg, 0.0)
        assertEquals(2, plan(goal(200.0, 1), settings).sets[3].reps)
    }

    @Test
    fun `only what was picked is remembered`() {
        val settings = WarmupSettings(restSec = 180)
        assertEquals(settings, WarmupPlanner.toRemember(settings, plan(squat, settings)))
        assertNull(settings.setCount)
    }

    @Test
    fun `a set changed by hand stays between nothing and the work set`() {
        val plan = plan(squat)
        val lowest = WarmupPlanner.change(WarmupSettings(), squat, plan, plan.sets.first(), steps = -9, reps = -9)
        assertEquals(ChangedWarmup(0.0, 1), lowest.changed[0])
        val highest = WarmupPlanner.change(WarmupSettings(), squat, plan, plan.sets.last(), steps = 9)
        assertEquals(240.0, plan(squat, highest).sets.last().weightKg, 0.0)
    }

    @Test
    fun `after ticked warm-ups only heavier sets follow`() {
        val rest = squat.copy(doneKg = 110.0)
        assertEquals("150×3, 180×2, 205×1, 220×1", plan(rest).text())
        // Changed by hand it can't fall under the ticked one, so its bar never disappears.
        val lowest = WarmupPlanner.change(WarmupSettings(), rest, plan(rest), plan(rest).sets.first(), steps = -20)
        assertEquals("115×3, 180×2, 205×1, 220×1", plan(rest, lowest).text())
        assertEquals("", plan(squat.copy(doneKg = 220.0)).text())
    }

    @Test
    fun `where the warm-up of a lift starts`() {
        val barbell = ExerciseMechanics(1, "Squat")
        assertEquals(WarmupStart.EMPTY_BAR, barbell.warmupFrom)
        assertEquals(WarmupStart.FLOOR, barbell.copy(warmupStart = WarmupStart.FLOOR).warmupFrom)
        assertEquals(WarmupStart.SHARE, barbell.copy(estimated = true, stack = true).warmupFrom)
        assertEquals(WarmupStart.SHARE, barbell.copy(loadMode = LoadMode.PER_HAND).warmupFrom)
        assertNull(barbell.copy(loadMode = LoadMode.BODYWEIGHT_PLUS).warmupFrom)
        assertNull(barbell.copy(type = MechanicsType.CARRY).warmupFrom)
        assertFalse(barbell.copy(type = MechanicsType.ISOMETRIC).canFilm)
    }
}
