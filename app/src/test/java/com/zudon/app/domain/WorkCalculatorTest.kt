package com.zudon.app.domain

import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.LoadMode
import com.zudon.app.domain.model.MechanicsType
import com.zudon.app.domain.model.Muscle
import com.zudon.app.domain.model.RomFormula
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.WorkMissing
import com.zudon.app.domain.util.WorkCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkCalculatorTest {
    private fun mech(load: LoadMode = LoadMode.TOTAL, bf: Double = 0.0, ratio: Double = 0.3, formula: RomFormula? = null,
                     type: MechanicsType = MechanicsType.DYNAMIC, muscles: Map<Muscle, Double> = emptyMap()) =
        ExerciseMechanics(id = 1, name = "x", type = type, loadMode = load, defaultRomRatio = ratio,
            romFormula = formula, bodyFraction = bf, muscles = muscles)
    private fun set(kg: Double, reps: Int, rpe: Float? = null, type: SetType = SetType.WORK) =
        SetLog(setNumber = 1, weightKg = kg, reps = reps, rpe = rpe, setType = type)
    private fun rom(cm: Double) = RomResult(cm, RomSource.TAPE, estimated = false)

    @Test fun `spec example at 100 kg bodyweight`() {
        val squat = WorkCalculator.workForSet(set(200.0, 5), mech(bf = 0.80), 100.0, rom(60.0))
        val calf = WorkCalculator.workForSet(set(200.0, 20), mech(bf = 0.97), 100.0, rom(9.0))
        val shrug = WorkCalculator.workForSet(set(180.0, 15), mech(bf = 0.10), 100.0, rom(8.0))
        assertEquals(8.2, squat.kilojoules!!, 0.05)
        assertEquals(5.2, calf.kilojoules!!, 0.05)
        assertEquals(2.2, shrug.kilojoules!!, 0.05)
    }

    @Test fun `load modes`() {
        assertEquals(60.0, WorkCalculator.externalLoadKg(30.0, LoadMode.PER_HAND, 80.0), 1e-9)
        assertEquals(30.0, WorkCalculator.externalLoadKg(30.0, LoadMode.PER_SIDE, 80.0), 1e-9)
        assertEquals(10.0, WorkCalculator.externalLoadKg(90.0, LoadMode.BODYWEIGHT_PLUS, 80.0), 1e-9)   // bodyweight + belt
        assertEquals(-20.0, WorkCalculator.externalLoadKg(60.0, LoadMode.BODYWEIGHT_PLUS, 80.0), 1e-9)  // assisted
        assertEquals(0.0, WorkCalculator.externalLoadKg(0.0, LoadMode.BODYWEIGHT_PLUS, 80.0), 1e-9)     // just bodyweight
    }

    @Test fun `pull-up logged as bodyweight moves 95 percent of the body`() {
        val w = WorkCalculator.workForSet(set(80.0, 10), mech(load = LoadMode.BODYWEIGHT_PLUS, bf = 0.95), 80.0, rom(60.0))
        assertEquals(0.95 * 80.0 * 9.81 * 0.60 * 10, w.joules!!, 1e-6)
    }

    @Test fun `holds, carries and missing inputs give no work`() {
        assertEquals(WorkMissing.NOT_A_LIFT, WorkCalculator.workForSet(set(50.0, 1), mech(type = MechanicsType.CARRY), 80.0, rom(10.0)).missing)
        assertEquals(WorkMissing.NO_ROM, WorkCalculator.workForSet(set(50.0, 5), mech(), 80.0, null).missing)
        assertEquals(WorkMissing.NO_BODYWEIGHT, WorkCalculator.workForSet(set(50.0, 5), mech(bf = 0.5), null, rom(50.0)).missing)
        // Bench (body fraction 0) doesn't need bodyweight.
        assertTrue(WorkCalculator.workForSet(set(100.0, 5), mech(bf = 0.0), null, rom(35.0)).joules != null)
    }

    @Test fun `rom order video then tape then body then default`() {
        val profile = BodyProfile(0, heightCm = 180.0, knuckleHeightCm = 79.0)
        val dl = mech(formula = RomFormula.KNUCKLE_MINUS_PLATE, ratio = 0.32)
        assertEquals(RomSource.VIDEO, WorkCalculator.resolveRom(dl, profile, 50.0, listOf(57.0, 55.0, 59.0))!!.source)
        assertEquals(57.0, WorkCalculator.resolveRom(dl, profile, 50.0, listOf(57.0, 55.0, 59.0))!!.romCm, 1e-9)
        assertEquals(RomSource.TAPE, WorkCalculator.resolveRom(dl, profile, 50.0, emptyList())!!.source)
        val body = WorkCalculator.resolveRom(dl, profile, null, emptyList())!!
        assertEquals(RomSource.BODY, body.source); assertEquals(56.5, body.romCm, 1e-9)
        val def = WorkCalculator.resolveRom(mech(ratio = 0.20), profile, null, emptyList())!!
        assertEquals(RomSource.DEFAULT, def.source); assertEquals(36.0, def.romCm, 1e-9); assertTrue(def.estimated)
        assertNull(WorkCalculator.resolveRom(mech(), null, null, emptyList()))
    }

    @Test fun `body lengths give squat, lunge, hinge, calf and curl rom`() {
        val p = BodyProfile(0, heightCm = 183.0, shoulderHeightCm = 150.0, kneeHeightCm = 50.0, hipHeightCm = 95.0, footLeverCm = 19.0)
        fun rom(f: RomFormula, profile: BodyProfile = p) = WorkCalculator.resolveRom(mech(formula = f, ratio = 0.3), profile, null, emptyList())!!
        assertEquals(45.0 + 6.0 + 9.9, rom(RomFormula.SQUAT).romCm, 1e-9)
        assertTrue(rom(RomFormula.SQUAT).estimated)
        assertEquals(45.0, rom(RomFormula.LUNGE).romCm, 1e-9)
        assertEquals(39.6, rom(RomFormula.HINGE).romCm, 1e-9)
        assertEquals(7.98, rom(RomFormula.CALF).romCm, 1e-9)
        assertTrue(rom(RomFormula.CALF).estimated)
        val deep = p.copy(squatHipCm = 40.0)
        assertEquals(55.0 + 9.9, rom(RomFormula.SQUAT, deep).romCm, 1e-9)
        assertEquals(60.9, rom(RomFormula.SQUAT_LEVEL, deep).romCm, 1e-9)                     // the box sets the depth
        val measured = p.copy(calfRangeCm = 13.0, curlRangeCm = 50.0)
        assertEquals(RomResult(13.0, RomSource.BODY, false), rom(RomFormula.CALF, measured))
        assertEquals(RomResult(50.0, RomSource.BODY, false), rom(RomFormula.CURL, measured))
        assertEquals(RomSource.DEFAULT, rom(RomFormula.CURL).source)                          // skipped
        assertEquals(RomResult(33.0, RomSource.BODY, true), rom(RomFormula.DIP, p.copy(upperArmCm = 33.0)))
        assertEquals(RomSource.DEFAULT, rom(RomFormula.DIP).source)
        assertEquals(RomSource.DEFAULT, rom(RomFormula.SQUAT, p.copy(hipHeightCm = null)).source)
    }

    @Test fun `hard sets per muscle`() {
        val squat = mech(muscles = mapOf(Muscle.QUADS to 1.0, Muscle.GLUTES to 1.0, Muscle.ADDUCTORS to 0.5))
        val sets = listOf(
            set(100.0, 5, rpe = 8f) to squat,                     // hard
            set(60.0, 5, type = SetType.WARMUP) to squat,         // warm-up, no RPE: not hard
            set(100.0, 5) to squat,                               // work set, no RPE: hard
            set(100.0, 5, rpe = 6f) to squat                      // RPE 6: not hard
        )
        val result = WorkCalculator.hardSetsByMuscle(sets)
        assertEquals(2.0, result[Muscle.QUADS]!!, 1e-9)
        assertEquals(1.0, result[Muscle.ADDUCTORS]!!, 1e-9)
    }
}
