package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.Rank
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
        val rank = Rank.of(total)
        val progress = Rank.after(total)?.let { next ->
            ((total - rank.threshold).toFloat() / (next.threshold - rank.threshold)).coerceIn(0f, 1f)
        } ?: 1f
        return PowerLevel(total, rank, progress)
    }
}
