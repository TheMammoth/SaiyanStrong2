package com.saiyanstrong.domain.model

/** How often and how recently the user has logged an exercise (one count per workout it was in). */
data class ExerciseUsage(val count: Int, val lastUsedMs: Long)
