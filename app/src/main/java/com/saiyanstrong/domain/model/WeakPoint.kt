package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/** Which part of the way up the bar slows. */
enum class LiftZone { LOW, MIDDLE, TOP }

enum class DemandJoint { HIPS, KNEES }

/** An exercise from the app's list (see ExerciseSeeder) with one plain reason. */
@Serializable
data class Accessory(val id: Int, val name: String, val reason: String)

/** [joint] null = used when no rule for the joint fits, or the joint isn't known. */
@Serializable
data class WeakPointRule(
    val exerciseId: Int, val zones: List<LiftZone>, val joint: DemandJoint? = null, val accessories: List<Accessory>
)

/** `assets/weak_point_rules.json`. Zone borders are shares of the bar's distance. */
@Serializable
data class WeakPointRules(val lowBelow: Double, val topAbove: Double, val rules: List<WeakPointRule>) {
    fun zoneOf(fraction: Double): LiftZone = when {
        fraction < lowBelow -> LiftZone.LOW
        fraction > topAbove -> LiftZone.TOP
        else -> LiftZone.MIDDLE
    }

    fun accessoriesFor(exerciseId: Int, fraction: Double, joint: DemandJoint?): List<Accessory> {
        val zone = zoneOf(fraction)
        val fitting = rules.filter { it.exerciseId == exerciseId && zone in it.zones }
        return (fitting.firstOrNull { it.joint == joint } ?: fitting.firstOrNull { it.joint == null })?.accessories.orEmpty()
    }
}

/** A filmed heavy set with a trusted measurement. The stored numbers are of the only rep kept in the database, the fastest one. */
data class HeavyAnalysis(
    val massKg: Double, val trackPath: String?, val metersPerPixel: Double?, val storedStickingCm: Double?, val storedRomCm: Double
)
