package com.saiyanstrong.domain.util

/**
 * A set is a PR when it beats the user's earlier sets of the same exercise: a weight PR for its rep
 * count (heavier than every earlier set with the same reps) or an estimated-1RM PR (Epley, higher than
 * every earlier set's). The very first set of an exercise is not a PR. Pure — unit-tested.
 */
object PersonalRecord {
    fun isPr(weightKg: Double, reps: Int, previous: List<Pair<Double, Int>>): Boolean {
        if (previous.isEmpty() || weightKg <= 0.0 || reps <= 0) return false
        val sameReps = previous.filter { it.second == reps }
        // A rep count never done before isn't a weight PR on its own (a light 12-rep set would be).
        val weightPr = sameReps.isNotEmpty() && sameReps.all { weightKg > it.first }
        val e1rmPr = epley(weightKg, reps) > previous.maxOf { epley(it.first, it.second) }
        return weightPr || e1rmPr
    }

    private fun epley(weightKg: Double, reps: Int): Double =
        if (reps == 1) weightKg else weightKg * (1.0 + reps / 30.0)
}
