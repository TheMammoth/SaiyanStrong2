package com.saiyanstrong.domain.util

/** What is new about a PR, the biggest news first. */
enum class PrKind {
    /** More kg than in any set before. */
    HEAVIEST,
    /** More kg than before for the same number of reps. */
    REPS,
    /** Only a better estimated 1RM. */
    ONE_RM
}

/** [gainKg] = how much more than the old record of this [kind]. */
data class Pr(val kind: PrKind, val gainKg: Double)

/**
 * A set is a PR when it beats the user's earlier sets of the same exercise: a weight PR for its rep
 * count (heavier than every earlier set with the same reps) or an estimated-1RM PR (Epley, higher than
 * every earlier set's). The very first set of an exercise is not a PR. Pure — unit-tested.
 */
object PersonalRecord {
    fun isPr(weightKg: Double, reps: Int, previous: List<Pair<Double, Int>>): Boolean {
        val bests = LiftBests()
        previous.forEach { bests.add(weightKg = it.first, reps = it.second) }
        return bests.prOf(weightKg, reps) != null
    }

    internal fun epley(weightKg: Double, reps: Int): Double =
        if (reps == 1) weightKg else weightKg * (1.0 + reps / 30.0)
}

/** The records of one exercise, over the sets added so far. */
internal class LiftBests {
    private var isEmpty = true
    private var heaviestKg = 0.0
    private var oneRmKg = 0.0
    private val heaviestByReps = HashMap<Int, Double>()

    fun add(weightKg: Double, reps: Int) {
        isEmpty = false
        heaviestKg = maxOf(heaviestKg, weightKg)
        oneRmKg = maxOf(oneRmKg, PersonalRecord.epley(weightKg, reps))
        heaviestByReps[reps] = maxOf(heaviestByReps[reps] ?: 0.0, weightKg)
    }

    fun prOf(weightKg: Double, reps: Int): Pr? {
        if (isEmpty || weightKg <= 0.0 || reps <= 0) return null
        // A rep count never done before isn't a weight PR on its own (a light 12-rep set would be).
        val beatenKg = heaviestByReps[reps]?.takeIf { weightKg > it }
        val newOneRmKg = PersonalRecord.epley(weightKg, reps)
        return when {
            beatenKg == null && newOneRmKg <= oneRmKg -> null
            weightKg > heaviestKg -> Pr(PrKind.HEAVIEST, weightKg - heaviestKg)
            beatenKg != null -> Pr(PrKind.REPS, weightKg - beatenKg)
            else -> Pr(PrKind.ONE_RM, newOneRmKg - oneRmKg)
        }
    }
}
