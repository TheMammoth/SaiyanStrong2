package com.zudon.app.domain.model

/** The lifts that have styles, by exercise id (see ExerciseSeeder). */
enum class StyledLift(
    val exerciseId: Int,
    /** Done with the body hanging from or standing on the hands: its styles only differ in the grip, and that changes the distance. */
    val isGripLift: Boolean = false
) {
    SQUAT(1), DEADLIFT(2), BENCH(3), OVERHEAD_PRESS(4),
    PULL_UP(72, isGripLift = true), CHIN_UP(73, isGripLift = true),
    DIPS_CHEST(52, isGripLift = true), DIPS_TRICEPS(68, isGripLift = true);

    /** New sets of any reps get Normal; the others have Competition for singles and Gym for the rest. */
    val startsWithNormal: Boolean get() = isGripLift || this == OVERHEAD_PRESS

    companion object {
        fun of(exerciseId: Int): StyledLift? = entries.firstOrNull { it.exerciseId == exerciseId }
    }
}

/** COMPETITION is picked for singles, GYM for sets of 2+ (the "Normal" of [StyledLift.startsWithNormal]: for all sets); CUSTOM only when the user picks it. */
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
    /** Bench and overhead press: between the index fingers. Pull-ups, chin-ups and dips: from the middle of one hand (or bar) to the middle of the other. */
    val gripWidthCm: Double? = null,
    val stance: DeadliftStance? = null,
    val repStop: RepStop? = null,
    val archived: Boolean = false,
    /** Bottom of the squat: knee joint in front of the ankle bone. Only for the stickman and joint demand. */
    val kneeTravelCm: Double? = null,
    /** Squat and deadlift: from the middle of one heel to the middle of the other. Only a note. */
    val stanceWidthCm: Double? = null
) {
    companion object {
        const val MAX_NAME_LENGTH = 20

        /**
         * The style a new set gets, of all [styles] of its lift: Competition for singles, Gym for 2+ reps; or Normal
         * for any reps. Null when that one was removed. The only place that decides this.
         */
        fun forReps(styles: List<LiftStyle>, reps: Int): LiftStyle? {
            val startsWithNormal = styles.firstOrNull()?.let { StyledLift.of(it.exerciseId) }?.startsWithNormal == true
            val role = if (reps == 1 && !startsWithNormal) StyleRole.COMPETITION else StyleRole.GYM
            return styles.firstOrNull { it.role == role && !it.archived }
        }

        /** Style choices for a filmed set: picked by rep count, or none. */
        const val AUTO_ID = -1L
        const val NONE_ID = 0L

        /**
         * The styles that share measurements with [styleId]: itself and those with exactly the same settings.
         * An own style nobody set up yet ("High bar" without a bar position) shares with nothing. Null (no
         * style) only goes with null, except where it means a style ([withoutStyle]).
         */
        fun sameSetupIds(styles: List<LiftStyle>, styleId: Long?): Set<Long?> {
            val normal = withoutStyle(styles)
            val style = (if (styleId == null) normal else styles.firstOrNull { it.id == styleId }) ?: return setOf(styleId)
            fun LiftStyle.isSetUp() = role != StyleRole.CUSTOM || settings() != LiftStyle(exerciseId = exerciseId, name = "")
            if (!style.isSetUp()) return setOf(style.id)
            val ids: Set<Long?> = styles.filter { it.isSetUp() && it.settings() == style.settings() }.map { it.id }.toSet()
            return if (normal != null && normal.id in ids) ids + null else ids
        }

        /**
         * [sameSetupIds] to pick analyses with; null = all of them, for a lift without styles and when no style is done differently.
         */
        fun comparableIds(styles: List<LiftStyle>, styleId: Long?): Set<Long?>? {
            val ids = sameSetupIds(styles, styleId)
            return ids.takeIf { styles.isNotEmpty() && !(null in ids && styles.all { it.id in ids }) }
        }

        /**
         * The style that sets, videos and tapes without one belong to: Normal of the overhead press, which got its styles later than
         * its sets. Null for all other lifts: there no style is a kind of its own.
         */
        fun withoutStyle(styles: List<LiftStyle>): LiftStyle? =
            styles.firstOrNull { it.exerciseId == StyledLift.OVERHEAD_PRESS.exerciseId && it.role == StyleRole.GYM }

        private fun LiftStyle.settings() = 
            copy(id = 0, name = "", role = StyleRole.CUSTOM, archived = false, kneeTravelCm = null, stanceWidthCm = null)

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
