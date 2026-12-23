package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/**
 * Lift phases of the biomechanics stickman.
 *
 * Squat and deadlift phases share one enum per the spec's literal Prompt 1 instruction — a
 * given [ArchetypeAnimation] only ever populates the subset valid for its own [LiftType].
 */
@Serializable
enum class BiomechanicsPhase {
    STANDING, DESCENT_MID, PARALLEL, BOTTOM,           // squat descent
    ASCENT_STICK, ASCENT_MID,                          // squat ascent (the grind, hips-lead)
    SETUP, FIRST_PULL, KNEE_PASS, LOCKOUT,             // deadlift
    PRESS_RACK, PRESS_MID, PRESS_STICK, PRESS_LOCKOUT, // overhead press
    BENCH_TOP, BENCH_MID, BENCH_CHEST                  // bench press
}
