package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/** DYNAMIC lifts do work; ISOMETRIC holds and CARRY walks don't (shown as "—"), but still count as hard sets. */
@Serializable
enum class MechanicsType { DYNAMIC, ISOMETRIC, CARRY }

/**
 * How the logged weight turns into the load that moves:
 * - TOTAL: barbell, machine, plate-loaded: the logged weight as is.
 * - PER_HAND: two dumbbells logged per hand: logged × 2.
 * - PER_SIDE: one-arm / one-leg work with one weight: logged as is. The user counts both sides in the
 *   reps (10 per arm = 20 reps), so no extra side factor.
 * - BODYWEIGHT_PLUS: pull-ups, dips, push-ups, bodyweight core: the user logs bodyweight + added weight,
 *   so the added part is logged − bodyweight.
 */
@Serializable
enum class LoadMode { TOTAL, PER_HAND, PER_SIDE, BODYWEIGHT_PLUS }

/** Body-profile formula for ROM, where one is reliable. SQUAT_LEVEL: depth is set by the box or stance, not by [BodyProfile.squatHipCm].
 * DIP: down to where the upper arm is level. */
@Serializable
enum class RomFormula { KNUCKLE_MINUS_PLATE, ARM_LENGTH, SQUAT, SQUAT_LEVEL, LUNGE, HINGE, CALF, CURL, DIP }

/** Finer muscle list for hard sets per muscle. */
@Serializable
enum class Muscle(val label: String) {
    QUADS("Quads"), HAMSTRINGS("Hamstrings"), GLUTES("Glutes"), ADDUCTORS("Adductors"), CALVES("Calves"),
    LOWER_BACK("Lower back"), LATS("Lats"), UPPER_BACK("Upper back"), TRAPS("Traps"), CHEST("Chest"),
    FRONT_DELTS("Front delts"), SIDE_DELTS("Side delts"), REAR_DELTS("Rear delts"), BICEPS("Biceps"),
    TRICEPS("Triceps"), FOREARMS("Forearms"), ABS("Abs"), OBLIQUES("Obliques"), HIP_FLEXORS("Hip flexors")
}

/** One entry of assets/exercise_mechanics.json. */
@Serializable
data class ExerciseMechanics(
    val id: Int,
    val name: String,
    val type: MechanicsType = MechanicsType.DYNAMIC,
    val loadMode: LoadMode = LoadMode.TOTAL,
    /** ROM = ratio × height when nothing better exists. */
    val defaultRomRatio: Double = 0.0,
    val romFormula: RomFormula? = null,
    /** Extra cm added to a body-formula ROM (e.g. the deficit of a deficit deadlift). */
    val romFormulaExtraCm: Double = 0.0,
    /** Share of bodyweight that moves the same distance as the load. */
    val bodyFraction: Double = 0.0,
    /** Machine / cable / lever lifts: the work is an estimate (sled angles, pulley ratios). */
    val estimated: Boolean = false,
    /** False where no round plate is in view (goblet squat…), so a filmed set can't be tracked. */
    val hasPlate: Boolean = true,
    /** Weight-stack cables and machines: the stack's travel is what counts, not the hand's. */
    val stack: Boolean = false,
    /** Only where [warmupFrom] can't be worked out from the rest. */
    val warmupStart: WarmupStart? = null,
    /** Muscle → weight: main muscles 1.0, helpers 0.5. */
    val muscles: Map<Muscle, Double> = emptyMap()
) {
    /** The bar tracker follows a plate, so only barbell-type lifts can be measured by filming. */
    val canFilm: Boolean get() = type == MechanicsType.DYNAMIC && loadMode == LoadMode.TOTAL && !estimated && hasPlate

    /** How a video of it is measured; null = it can't be filmed. The only place that decides it ([canFilm] is also about warm-ups). */
    val filmedBy: FilmKind?
        get() {
            val lift = StyledLift.of(id)
            return when {
                lift?.isGripLift == true -> if (lift == StyledLift.DIPS_CHEST || lift == StyledLift.DIPS_TRICEPS) FilmKind.DIP else FilmKind.PULL_UP
                canFilm -> FilmKind.PLATE
                else -> null
            }
        }

    /** Where warm-up sets start; null = none for holds, carries and bodyweight lifts. */
    val warmupFrom: WarmupStart?
        get() = when {
            type != MechanicsType.DYNAMIC || loadMode == LoadMode.BODYWEIGHT_PLUS -> null
            warmupStart != null -> warmupStart
            canFilm -> WarmupStart.EMPTY_BAR
            else -> WarmupStart.SHARE
        }
}

/** Body measurements in cm (only height is required). */
data class BodyProfile(
    val measuredAtMs: Long,
    val heightCm: Double,
    val knuckleHeightCm: Double? = null,
    val shoulderHeightCm: Double? = null,
    val upperArmCm: Double? = null,
    val forearmCm: Double? = null,
    val footLeverCm: Double? = null,
    val kneeHeightCm: Double? = null,
    val hipHeightCm: Double? = null,
    /** Heel height at the top of a calf raise minus the deepest stretch (ankle mobility included). */
    val calfRangeCm: Double? = null,
    /** Knuckle height fully curled minus hanging (arm size included). */
    val curlRangeCm: Double? = null,
    /** Floor to the hip point at the bottom of the user's squat. */
    val squatHipCm: Double? = null,
    /** Bottom of the squat: how far the knee joint sits in front of the ankle bone. Doesn't change ROM or kJ. */
    val kneeTravelCm: Double? = null
) {
    val thighCm: Double? get() = if (hipHeightCm != null && kneeHeightCm != null) hipHeightCm - kneeHeightCm else null
    val torsoCm: Double? get() = if (shoulderHeightCm != null && hipHeightCm != null) shoulderHeightCm - hipHeightCm else null
}

enum class RomSource(val label: String) { VIDEO("Video"), TAPE("Tape"), BODY("Body"), DEFAULT("Default") }

data class RomResult(val romCm: Double, val source: RomSource, val estimated: Boolean)

/** A range of motion the user measured by hand. */
data class TapeRom(val romCm: Double, val measuredAtMs: Long)

/** An exercise's current range of motion plus what it was picked from. [result] is null without a height. */
data class ExerciseRom(
    val mechanics: ExerciseMechanics,
    val result: RomResult?,
    val tape: TapeRom?,
    val videoCount: Int,
    /** A style without its own number: this is the lift's normal one. */
    val fromNormal: Boolean = false,
    /** Calculated from the style's own hip height at the bottom. */
    val fromStyleDepth: Boolean = false,
    /** Worked out from the style's own grip width; null = not. */
    val grip: GripSource? = null
)

/** A distance worked out from a grip: its width, and where the lift's normal distance is from. */
data class GripSource(val widthCm: Double, val normal: RomSource)

/** One measured range of motion (tape or video). [styleId] null = measured without a style. */
data class MeasuredRom(val exerciseId: Int, val styleId: Long?, val romCm: Double, val atMs: Long)

/** Work of one set. [joules] is null when it can't be computed; [missing] says why. */
data class WorkResult(val joules: Double?, val estimated: Boolean, val missing: WorkMissing? = null) {
    val kilojoules: Double? get() = joules?.div(1000.0)
}

enum class WorkMissing { NOT_A_LIFT, NO_ROM, NO_BODYWEIGHT }
