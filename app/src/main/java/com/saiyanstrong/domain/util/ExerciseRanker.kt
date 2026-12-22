package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage

/**
 * Orders the exercise list the way people look for lifts: the ones you train first, then popular
 * lifts, then A–Z. Search keeps that order inside each match-quality group, so "bench" still puts
 * the bench you actually do on top.
 */
object ExerciseRanker {

    enum class Section { RECENT, YOURS, POPULAR, OTHER }

    data class Ranked(val exercise: Exercise, val section: Section)

    /** "Recently used" = logged in the last 30 days. */
    const val RECENT_WINDOW_MS = 30L * 24 * 60 * 60 * 1000

    /**
     * Popular lifts, most common first. The app has no shared usage data, so this is a fixed list
     * used for lifts the user hasn't logged yet. Names must match ExerciseSeeder.
     */
    val POPULAR: List<String> = listOf(
        "Squat (Barbell)", "Bench Press (Barbell)", "Deadlift (Barbell)", "Overhead Press (Barbell)",
        "Pull-Up", "Romanian Deadlift (Barbell)", "Lat Pulldown Wide", "Seated Cable Row",
        "Bent Over Row (Dumbbell)", "Leg Press", "Incline Bench Press (Dumbbell)", "Bench Press (Dumbbell)",
        "Lateral Raise (Dumbbell)", "Curl (Barbell)", "Curl (Dumbbell)", "Tricep Pushdown", "Chin-Up",
        "Hip Thrust", "Leg Extension", "Lying Leg Curl", "Front Squat", "Pendlay Row (Barbell)",
        "Face Pull", "Dips (Chest)", "Hammer Curl", "Standing Calf Raise"
    )

    /** Gym shorthand → the words it stands for. */
    private val ALIASES: Map<String, List<String>> = mapOf(
        "ohp" to listOf("overhead", "press"),
        "rdl" to listOf("romanian", "deadlift"),
        "sldl" to listOf("stiff", "leg", "deadlift"),
        "bp" to listOf("bench", "press"),
        "dl" to listOf("deadlift"),
        "db" to listOf("dumbbell"),
        "bb" to listOf("barbell"),
        "kb" to listOf("kettlebell"),
        "ghr" to listOf("glute", "ham", "raise")
    )

    private val popularIndex: Map<String, Int> = POPULAR.withIndex().associate { (i, name) -> name.lowercase() to i }

    fun rank(
        exercises: List<Exercise>,
        usage: Map<Int, ExerciseUsage>,
        query: String,
        nowMs: Long,
        alphabetical: Boolean = false
    ): List<Ranked> {
        val queryTokens = expand(tokens(query))
        val joinedQuery = queryTokens.joinToString("")
        val byName = compareBy<Exercise> { it.name.lowercase() }

        val matched = exercises.mapNotNull { exercise ->
            val quality = if (queryTokens.isEmpty()) 0 else matchQuality(exercise.name, queryTokens, joinedQuery)
            quality?.let { Triple(exercise, it, sectionOf(exercise, usage[exercise.id], nowMs)) }
        }
        if (alphabetical) {
            return matched.map { it.first }.sortedWith(byName).map { Ranked(it, Section.OTHER) }
        }
        val order = compareBy<Triple<Exercise, Int, Section>> { it.second }
            .thenBy { it.third.ordinal }
            .thenByDescending { usage[it.first.id]?.count ?: 0 }
            .thenByDescending { usage[it.first.id]?.lastUsedMs ?: 0L }
            .thenBy { popularIndex[it.first.name.lowercase()] ?: Int.MAX_VALUE }
            .thenBy { it.first.name.lowercase() }
        return matched.sortedWith(order).map { Ranked(it.first, it.third) }
    }

    internal fun sectionOf(exercise: Exercise, usage: ExerciseUsage?, nowMs: Long): Section = when {
        usage != null && usage.count > 0 && nowMs - usage.lastUsedMs <= RECENT_WINDOW_MS -> Section.RECENT
        usage != null && usage.count > 0 -> Section.YOURS
        exercise.name.lowercase() in popularIndex -> Section.POPULAR
        else -> Section.OTHER
    }

    /**
     * 0 = the name starts with the query, 1 = every query word starts a word of the name,
     * 2 = every query word is somewhere in the name, null = no match. Brackets, dashes and word
     * order are ignored, and a plural ("curls") also finds the singular ("curl").
     */
    internal fun matchQuality(name: String, queryTokens: List<String>, joinedQuery: String): Int? {
        val words = tokens(name)
        val joinedName = words.joinToString("")
        if (queryTokens.any { q -> words.none { wordMatches(it, q) } && !joinedName.contains(singular(q)) }) return null
        return when {
            joinedName.startsWith(joinedQuery) -> 0
            queryTokens.all { q -> words.any { wordMatches(it, q) } } -> 1
            else -> 2
        }
    }

    private fun wordMatches(word: String, query: String): Boolean =
        word.startsWith(query) || word.startsWith(singular(query))

    private fun singular(word: String): String =
        if (word.length > 3 && word.endsWith("s")) word.dropLast(1) else word

    internal fun tokens(text: String): List<String> =
        text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    private fun expand(tokens: List<String>): List<String> = tokens.flatMap { ALIASES[it] ?: listOf(it) }
}
