package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.util.BodyScale

/** What the analysis screen says about the thing it follows. */
internal enum class FollowWords(val finding: String, val following: String, val lost: String, val tapAgain: String) {
    PLATE(
        "Finding the plate…", "Following the bar", "Lost the plate. Tap it again, anywhere on it.", "Tap the plate, anywhere on it, to go on from here"
    ),
    BELT("Finding your belt…", "Following your belt", "Lost your belt. Tap it again.", "Tap the same spot on your belt, to go on from here")
}

/** The texts of a pull-up, a chin-up or a dip on video. */
internal object BodyWords {
    fun pausePicture(kind: FilmKind): String =
        if (kind == FilmKind.DIP) "Pause at the top, with straight arms" else "Pause where you hang with straight arms"

    /** The point after so many taps, as it's called on its chip and by TalkBack. */
    fun pointName(index: Int): String = when (index) {
        BodyScale.HAND -> "Hand"
        BodyScale.SHOULDER -> "Shoulder"
        BodyScale.BELT -> "Belt"
        else -> "Other hand"
    }

    fun tapTitle(index: Int): String = "Tap your ${pointName(index).lowercase()}"

    fun tapText(index: Int, kind: FilmKind): String = when (index) {
        BodyScale.HAND ->
            if (kind == FilmKind.DIP) "The middle of the hand, on the bar. The arm nearest to the phone." else "The middle of one hand, on the bar."
        BodyScale.SHOULDER -> "The joint of the same arm: the middle of the round part."
        BodyScale.BELT ->
            (if (kind == FilmKind.DIP) "On the side nearest to the phone." else "The middle of your back.") +
                " The app follows this spot. No belt? Take a spot with a clear edge or print, not plain cloth."
        else -> "For your grip width. You can skip it."
    }

    const val ARM_RULER = "Your arm is the ruler here, not a plate. A tap that's 2 cm off makes the numbers about 3% wrong. " +
        "Compare with your own videos, filmed the same way."
}
