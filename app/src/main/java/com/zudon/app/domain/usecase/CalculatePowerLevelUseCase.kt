package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.model.SetLog
import javax.inject.Inject

class CalculatePowerLevelUseCase @Inject constructor() {

    companion object {
        const val BASE_POWER = 0

        fun intensityMultiplier(reps: Int): Double = when {
            reps <= 3 -> 1.5
            reps <= 5 -> 1.25
            reps <= 8 -> 1.0
            else -> 0.85
        }
    }

    fun sessionPowerGained(sets: List<SetLog>): Int =
        sets.sumOf { (it.volumeKg * intensityMultiplier(it.reps)).toInt() }

    fun getPowerLevel(lifetimePowerEarned: Int): PowerLevel {
        val total = BASE_POWER + lifetimePowerEarned
        val stage = ZudonStage.entries
            .filter { it.threshold <= total }
            .maxByOrNull { it.threshold } ?: ZudonStage.SKETCH
        val next = ZudonStage.entries.firstOrNull { it.threshold > total }
        val progress = next?.let {
            val base = stage.threshold.coerceAtLeast(BASE_POWER)
            ((total - base).toFloat() / (it.threshold - base)).coerceIn(0f, 1f)
        } ?: 1f
        return PowerLevel(total, stage, next?.threshold ?: total, progress)
    }
}
