package com.zudon.app.domain.util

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
import com.zudon.app.domain.model.WorkResult

/**
 * Physical work instead of tonnage (docs/work_metric_spec.md). Per rep, lifting phase only:
 *   work = (externalLoad + bodyFraction × bodyweight) × g × ROM
 * so a 200 kg calf raise no longer "beats" a 200 kg squat.
 */
object WorkCalculator {

    const val G = 9.81
    /** Default plate radius for the deadlift body formula (a 45 cm plate). */
    const val PLATE_RADIUS_CM = 22.5
    /** RPE from which a set counts as hard (RIR ≤ 3). */
    const val HARD_RPE = 7f
    /** Video ROM = median of the last this-many good analyses. */
    const val VIDEO_ROM_SAMPLES = 5

    /**
     * ROM in this order: Video (median of the last [VIDEO_ROM_SAMPLES] GREEN/AMBER analyses, newest
     * first in [videoRomsCm]) → Tape (measured by the user) → Body (profile formula) → Default
     * (ratio × height). Null when there's nothing to go on (no video/tape and no height).
     */
    fun resolveRom(
        mechanics: ExerciseMechanics,
        bodyProfile: BodyProfile?,
        tapeRomCm: Double?,
        videoRomsCm: List<Double>
    ): RomResult? {
        val video = videoRomsCm.filter { it > 0.0 }.take(VIDEO_ROM_SAMPLES)
        if (video.isNotEmpty()) return RomResult(median(video), RomSource.VIDEO, estimated = false)
        if (tapeRomCm != null && tapeRomCm > 0.0) return RomResult(tapeRomCm, RomSource.TAPE, estimated = false)
        bodyRom(mechanics, bodyProfile)?.let { return it }
        val height = bodyProfile?.heightCm ?: return null
        if (mechanics.defaultRomRatio <= 0.0) return null
        return RomResult(mechanics.defaultRomRatio * height, RomSource.DEFAULT, estimated = true)
    }

    /** A squat down to [squatHipCm] (floor to hip point); null when it isn't a squat or lengths are missing. */
    fun depthRom(mechanics: ExerciseMechanics, bodyProfile: BodyProfile?, squatHipCm: Double): RomResult? {
        if (mechanics.romFormula != RomFormula.SQUAT || bodyProfile?.hipHeightCm == null || bodyProfile.torsoCm == null) return null
        return bodyRom(mechanics, bodyProfile.copy(squatHipCm = squatHipCm))
    }

    private fun bodyRom(mechanics: ExerciseMechanics, profile: BodyProfile?): RomResult? {
        profile ?: return null
        // Built on assumed joint angles, so still an estimate.
        var estimated = false
        val rom = when (mechanics.romFormula) {
            RomFormula.KNUCKLE_MINUS_PLATE -> profile.knuckleHeightCm?.let { it - PLATE_RADIUS_CM }
            RomFormula.CALF -> profile.calfRangeCm ?: profile.footLeverCm?.let { estimated = true; 0.42 * it }
            RomFormula.CURL -> profile.curlRangeCm
            // Thighs level at the bottom: the hips drop one thigh length, plus a little for the shins (about 30°)
            // and the torso (about 35°) leaning forward.
            RomFormula.SQUAT, RomFormula.SQUAT_LEVEL -> {
                val thigh = profile.thighCm; val torso = profile.torsoCm; val knee = profile.kneeHeightCm
                val hip = profile.hipHeightCm
                val bottom = profile.squatHipCm.takeIf { mechanics.romFormula == RomFormula.SQUAT }
                estimated = true
                // The user's own depth when measured: how far the hips really drop.
                if (hip != null && bottom != null && torso != null) hip - bottom + 0.18 * torso
                else if (thigh != null && torso != null && knee != null) thigh + 0.12 * knee + 0.18 * torso else null
            }
            // Front thigh level, shin and torso upright.
            RomFormula.LUNGE -> { estimated = true; profile.thighCm }
            // The torso tips from upright to about 75° around the hips.
            RomFormula.HINGE -> { estimated = true; profile.torsoCm?.let { 0.72 * it } }
            RomFormula.ARM_LENGTH -> {
                val upper = profile.upperArmCm; val fore = profile.forearmCm
                if (upper != null && fore != null) upper + fore else null
            }
            // Down to where the upper arm is level.
            RomFormula.DIP -> { estimated = true; profile.upperArmCm }
            null -> null
        } ?: return null
        return (rom + mechanics.romFormulaExtraCm).takeIf { it > 0.0 }?.let { RomResult(it, RomSource.BODY, estimated) }
    }

    /**
     * Work of one set in joules. "—" (null joules) for holds and carries, or when ROM or (where the
     * body moves or the load includes it) bodyweight is missing.
     */
    fun workForSet(set: SetLog, mechanics: ExerciseMechanics, bodyweightKg: Double?, rom: RomResult?): WorkResult {
        if (mechanics.type != MechanicsType.DYNAMIC) return WorkResult(null, estimated = false, missing = WorkMissing.NOT_A_LIFT)
        rom ?: return WorkResult(null, estimated = false, missing = WorkMissing.NO_ROM)
        val needsBodyweight = mechanics.bodyFraction > 0.0 || mechanics.loadMode == LoadMode.BODYWEIGHT_PLUS
        if (needsBodyweight && (bodyweightKg == null || bodyweightKg <= 0.0)) {
            return WorkResult(null, estimated = false, missing = WorkMissing.NO_BODYWEIGHT)
        }
        val bodyweight = bodyweightKg ?: 0.0
        val joules = movingKg(set.weightKg, mechanics, bodyweight) * G * (rom.romCm / 100.0) * set.reps
        return WorkResult(joules, estimated = mechanics.estimated || rom.estimated)
    }

    /** Everything that moves: the external load and his own share of it. */
    fun movingKg(loggedKg: Double, mechanics: ExerciseMechanics, bodyweightKg: Double): Double =
        (externalLoadKg(loggedKg, mechanics.loadMode, bodyweightKg) + mechanics.bodyFraction * bodyweightKg).coerceAtLeast(0.0)

    /** The weight that moves, from the logged weight (see [LoadMode]). */
    internal fun externalLoadKg(loggedKg: Double, mode: LoadMode, bodyweightKg: Double): Double = when (mode) {
        LoadMode.TOTAL, LoadMode.PER_SIDE -> loggedKg
        LoadMode.PER_HAND -> loggedKg * 2
        // Logged as bodyweight + added; a 0 means "just bodyweight" (nothing added).
        LoadMode.BODYWEIGHT_PLUS -> if (loggedKg <= 0.0) 0.0 else loggedKg - bodyweightKg
    }

    /** A set is hard at RPE ≥ 7; without RPE, every set except a warm-up counts. */
    fun isHardSet(set: SetLog): Boolean = set.rpe?.let { it >= HARD_RPE } ?: (set.setType != SetType.WARMUP)

    /** Hard sets per muscle: each hard set adds the exercise's muscle weights (main 1.0, helper 0.5). */
    fun hardSetsByMuscle(sets: List<Pair<SetLog, ExerciseMechanics>>): Map<Muscle, Double> {
        val totals = mutableMapOf<Muscle, Double>()
        sets.filter { isHardSet(it.first) }.forEach { (_, mechanics) ->
            mechanics.muscles.forEach { (muscle, weight) -> totals[muscle] = (totals[muscle] ?: 0.0) + weight }
        }
        return totals.entries.sortedByDescending { it.value }.associate { it.key to it.value }
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }
}
