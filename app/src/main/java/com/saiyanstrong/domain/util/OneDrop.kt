package com.saiyanstrong.domain.util

/** The sound of a finished workout. */
enum class Drop { PR, WORKOUT }

/** A finished workout gets exactly one drop. [isUsed] and [setUsed] remember it, also after the app was closed. Pure. */
class OneDrop(private val isJustFinished: Boolean, private val isUsed: () -> Boolean, private val setUsed: () -> Unit) {

    /** The drop to play now; null = none, or it was already used. */
    fun take(hasPr: Boolean): Drop? {
        if (!isJustFinished || isUsed()) return null
        setUsed()
        return if (hasPr) Drop.PR else Drop.WORKOUT
    }

    /** The user left before it could play: it doesn't come later. */
    fun giveUp() = setUsed()
}
