package com.saiyanstrong.domain.model

/** A lift's minimum velocity threshold (m/s) and whether to learn it from the user's RPE-10 singles. */
data class MvtSetting(val mvtMs: Double, val learn: Boolean)
