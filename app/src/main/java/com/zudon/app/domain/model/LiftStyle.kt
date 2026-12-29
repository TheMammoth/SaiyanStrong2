package com.zudon.app.domain.model

/** The lifts that have styles, by exercise id (see ExerciseSeeder). */
enum class StyledLift(
    val exerciseId: Int,
    /** Done with the body hanging from or standing on the hands: its styles only differ in the grip, and that changes the distance. */
    val isGripLift: Boolean = false
) {
    SQUAT(1), DEADLIFT(2), BENCH(3),
    PULL_UP(72, isGripLift = true), CHIN_UP(73, isGripLift = true),
    DIPS_CHEST(52, isGripLift = true), DIPS_TRICEPS(68, isGripLift = true);

    companion object {
        fun of(exerciseId: Int): StyledLift? = entries.firstOrNull { it.exerciseId == exerciseId }
    }
}

/** COMPETITION is picked for singles, GYM for sets of 2+ (a grip lift's "Normal": for all sets); CUSTOM only when the user picks it. */
enum class StyleRole { COMPETITION, GYM, CUSTOM }

enum class BarPosition(val label: String) { HIGH_BAR("High bar"), LOW_BAR("Low bar") }
enum class BenchArch(val label: String) { FLAT("Flat"), SMALL("Small arch"), BIG("Big arch") }
enum class DeadliftStance(val label: String) { CONVENTIONAL("Conventional"), SUMO("Sumo") }

/** Bench: paused on the chest or touch and go. Deadlift: dead stop on the floor or touch and go. */
enum class RepStop { STOPPED, TOUCH_AND_GO }

/**
 * A modifier of a lift: the same exercise done another way ("Competition", "High bar"). Every setting is
 * optional. [archived] styles are hidden from pickers, but sets tagged with them keep them.
 */
data class LiftStyle(
    val id: Long = 0,
    val exerciseId: Int,
    val name: String,
    val role: StyleRole = StyleRole.CUSTOM,
    val barPosition: BarPosition? = null,
    /** Floor to the hip point at the bottom of the squat. */
    val squatHipCm: Double? = null,
    val arch: BenchArch? = null,
    /** Bench: between the index fingers. Pull-ups, chin-ups and dips: from the middle of one hand (or bar) to the middle of the other. */
    val gripWidthCm: Double? = null,
    val stance: DeadliftStance? = null,
    val repStop: RepStop? = null,
    val archived: Boolean = false,
    /** Bottom of the squat: knee joint in front of the ankle bone. Only for the stickman and joint demand. */
    val kneeTravelCm: Double? = null
) {
    companion object {
        const val MAX_NAME_LENGTH = 20

        /**
         * The style a new set gets, of all [styles] of its lift: Competition for singles, Gym for 2+ reps; a grip lift gets
         * Normal for any reps. Null when that one was removed. The only place that decides this.
         */
        fun forReps(styles: List<LiftStyle>, reps: Int): LiftStyle? {
            val isGripLift = styles.firstOrNull()?.let { StyledLift.of(it.exerciseId) }?.isGripLift == true
            val role = if (reps == 1 && !isGripLift) StyleRole.COMPETITION else StyleRole.GYM
            return styles.firstOrNull { it.role == role && !it.archived }
        }

        /** Style choices for a filmed set: picked by rep count, or none. */
        const val AUTO_ID = -1L
        const val NONE_ID = 0L

        /**
         * The styles that share measurements with [styleId]: itself and those with exactly the same settings.
         * An own style nobody set up yet ("High bar" without a bar position) shares with nothing. Null (no
         * style) only goes with null.
         */
        fun sameSetupIds(styles: List<LiftStyle>, styleId: Long?): Set<Long?> {
            val style = styles.firstOrNull { it.id == styleId } ?: return setOf(styleId)
            fun LiftStyle.isSetUp() = role != StyleRole.CUSTOM || settings() != LiftStyle(exerciseId = exerciseId, name = "")
            if (!style.isSetUp()) return setOf(style.id)
            return styles.filter { it.isSetUp() && it.settings() == style.settings() }.map { it.id }.toSet()
        }

        private fun LiftStyle.settings() = 
            copy(id = 0, name = "", role = StyleRole.CUSTOM, archived = false, kneeTravelCm = null)

        /** Why [name] can't be used, or null when it's fine. [others] = the lift's other styles. */
        fun nameError(name: String, others: List<LiftStyle>): String? {
            val clean = name.trim()
            return when {
                clean.isEmpty() -> "Enter a name."
                clean.length > MAX_NAME_LENGTH -> "Use at most $MAX_NAME_LENGTH characters."
                others.any { !it.archived && it.name.equals(clean, ignoreCase = true) } -> "You already have a style with this name."
                else -> null
            }
        }
    }
}
