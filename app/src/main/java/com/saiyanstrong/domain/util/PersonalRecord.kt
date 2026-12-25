package com.saiyanstrong.domain.util

/** The two kinds of PR, in the order they are shown. */
enum class PrKind(val label: String) {
    /** One rep with more kg than in any set before. */
    ONE_RM("1RM PR"),
    /** Two or more reps: more kg for this many reps, or more reps. */
    REPS("Rep PR")
}

/**
 * What is new: [gainKg] more than the old record, or [gainReps] more reps than ever with exactly this kg.
 * Both 0 = never done this many reps before.
 */
data class Pr(val kind: PrKind, val gainKg: Double = 0.0, val gainReps: Int = 0)

/** Weight × reps of a set that isn't a warm-up. */
typealias Lifted = Pair<Double, Int>

/** The rule for a single set; [SessionPrs] picks the PRs of whole workouts with the same rule. Pure. */
object PersonalRecord {
    /** null = no PR. Without [previous] sets it's the first time, and that's no PR. */
    fun prOf(weightKg: Double, reps: Int, previous: List<Lifted>): Pr? =
        LiftBests().apply { previous.forEach { add(weightKg = it.first, reps = it.second) } }.prOf(weightKg, reps)

    internal fun epley(weightKg: Double, reps: Int): Double =
        if (reps == 1) weightKg else weightKg * (1.0 + reps / 30.0)
}

/** The records of one exercise, over the sets added so far. */
internal class LiftBests() {
    private val heaviestByReps = HashMap<Int, Double>()
    private val mostRepsByKg = HashMap<Double, Int>()
    var oneRmKg = 0.0
        private set
    val isEmpty: Boolean get() = heaviestByReps.isEmpty()

    constructor(other: LiftBests) : this() {
        heaviestByReps += other.heaviestByReps
        mostRepsByKg += other.mostRepsByKg
        oneRmKg = other.oneRmKg
    }

    fun add(weightKg: Double, reps: Int) {
        if (reps <= 0) return
        oneRmKg = maxOf(oneRmKg, PersonalRecord.epley(weightKg, reps))
        heaviestByReps[reps] = maxOf(heaviestByReps[reps] ?: 0.0, weightKg)
        mostRepsByKg[weightKg] = maxOf(mostRepsByKg[weightKg] ?: 0, reps)
    }

    fun prOf(weightKg: Double, reps: Int): Pr? {
        if (isEmpty || reps <= 0) return null
        if (reps == 1) return heaviestByReps.values.max().let { if (weightKg > it) Pr(PrKind.ONE_RM, gainKg = weightKg - it) else null }
        val heaviestKg = heaviestByReps.filterKeys { it >= reps }.values.maxOrNull()
        val mostReps = mostRepsByKg[weightKg]
        return when {
            heaviestKg != null && weightKg > heaviestKg -> Pr(PrKind.REPS, gainKg = weightKg - heaviestKg)
            mostReps != null && reps > mostReps && (heaviestKg == null || heaviestKg <= weightKg) -> Pr(PrKind.REPS, gainReps = reps - mostReps)
            heaviestKg == null && PersonalRecord.epley(weightKg, reps) > oneRmKg -> Pr(PrKind.REPS)
            else -> null
        }
    }
}
