package com.saiyanstrong.domain.model

/** How much is on this phone, to compare before and after a restore. */
data class PhoneContent(
    val workouts: Int,
    val sets: Int,
    /** Without the ones that are a day of a program. */
    val templates: Int,
    val programs: Int,
    val bodyWeights: Int,
    val analyses: Int,
    val powerLevel: Int,
)
