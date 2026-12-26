package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.PendingClip

/** Which clips the app asks about, and whose they are. Pure. */
object ClipRules {
    const val ASK_AFTER_MS = 14L * 24 * 60 * 60 * 1000

    /** The app asks for the first time 14 days after filming, and after "Keep them" 14 days later. */
    fun firstAskMs(filmedMs: Long): Long = filmedMs + ASK_AFTER_MS

    fun toAskAbout(clips: List<PendingClip>, nowMs: Long): List<PendingClip> = clips.filter { it.askMs <= nowMs }

    /** A set of the database: its id, exercise and time. */
    data class SetKey(val setLogId: Long, val exerciseId: Int, val setMs: Long)

    /**
     * The clips without a set that belong to one of [sets], as clip id → set id. Only when there is exactly one such set and one such
     * clip: a guess could put a video at the wrong set. [taken] = sets that have a clip.
     */
    fun relink(clips: List<PendingClip>, sets: List<SetKey>, taken: Set<Long> = emptySet()): Map<Long, Long> {
        val found = clips.filter { it.setLogId == null }.mapNotNull { clip ->
            sets.filter { it.exerciseId == clip.exerciseId && it.setMs == clip.setMs }.singleOrNull()?.let { clip.id to it.setLogId }
        }
        val setIds = found.groupingBy { it.second }.eachCount()
        return found.filter { (_, setId) -> setIds[setId] == 1 && setId !in taken }.toMap()
    }

    /**
     * The clips whose owner can't be found: neither the running workout nor the database knows them. They are shown, never deleted.
     * One filmed after [beforeMs] may still be on its way to its set.
     */
    fun withoutOwner(files: Map<String, Long>, known: Set<String>, beforeMs: Long): Set<String> =
        files.filter { (name, filmedMs) -> name !in known && filmedMs < beforeMs }.keys
}
