package com.zudon.app.domain.util

import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import java.time.Instant
import java.time.ZoneId

/** What the work of a workout is compared with, lightest first. Change names and weights here; the drawings are in `AnimalDrawings.kt`. */
enum class Animal(val words: String, val weightKg: Double) {
    POLAR_BEAR("a polar bear", 450.0),
    HORSE("a horse", 500.0),
    GIRAFFE("a giraffe", 1_200.0),
    RHINOCEROS("a rhinoceros", 2_300.0),
    ELEPHANT("an elephant", 6_000.0),
    T_REX("a T. rex", 8_000.0),
    HUMPBACK_WHALE("a humpback whale", 30_000.0),
    BLUE_WHALE("a blue whale", 150_000.0)
}

/** [animal] could be lifted [heightM] with this work. */
data class LiftedAnimal(val animal: Animal, val heightM: Double, val kilojoules: Double, val isEstimated: Boolean) {
    companion object {
        private const val GRAVITY = 9.81
        private const val MIN_HEIGHT_M = 0.5
        private const val MAX_HEIGHT_M = 4.0
        /** Exactly 0.5 m and 4 m still fit. */
        private const val ROUNDING = 1e-9

        fun heightM(kilojoules: Double, animal: Animal): Double = kilojoules * 1000 / (animal.weightKg * GRAVITY)

        /** Those that would go up between 0.5 and 4 m. */
        fun fitting(kilojoules: Double): List<Animal> =
            Animal.entries.filter { heightM(kilojoules, it) in MIN_HEIGHT_M - ROUNDING..MAX_HEIGHT_M + ROUNDING }

        /**
         * [turn] = the number of the workout, week or month: the same one always gets the same animal, the next one another.
         * More work than fits = the last animal. Null when [kilojoules] isn't known or too little.
         */
        fun of(kilojoules: Double?, isEstimated: Boolean, turn: Int): LiftedAnimal? {
            if (kilojoules == null) return null
            val fitting = fitting(kilojoules)
            val animal = when {
                fitting.isNotEmpty() -> fitting[turn.mod(fitting.size)]
                heightM(kilojoules, Animal.entries.last()) > MAX_HEIGHT_M -> Animal.entries.last()
                else -> return null
            }
            return LiftedAnimal(animal, heightM(kilojoules, animal), kilojoules, isEstimated)
        }

        /** Weeks or months counted on from a fixed one. */
        fun turnOf(period: RecapPeriod, zone: ZoneId = ZoneId.systemDefault()): Int {
            val start = Instant.ofEpochMilli(period.startMs).atZone(zone).toLocalDate()
            return when (period.kind) {
                RecapKind.WEEK -> Math.floorDiv(start.toEpochDay(), 7L).toInt()
                RecapKind.MONTH -> start.year * 12 + start.monthValue
            }
        }
    }
}
