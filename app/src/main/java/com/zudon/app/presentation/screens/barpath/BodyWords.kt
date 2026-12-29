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
    fun pointName(index: Int, kind: FilmKind): String = when (index) {
        BodyScale.HAND -> if (kind == FilmKind.DIP) "Wrist" else "Hand"
        BodyScale.SHOULDER -> "Shoulder"
        BodyScale.BELT -> "Belt"
        else -> "Other hand"
    }

    fun tapTitle(index: Int, kind: FilmKind): String = "Tap your ${pointName(index, kind).lowercase()}"

    fun tapText(index: Int, kind: FilmKind): String = when (index) {
        BodyScale.HAND ->
            if (kind == FilmKind.DIP) "The crease of your wrist. The arm nearest to the phone." else "The middle of one hand, on the bar."
        BodyScale.SHOULDER ->
            if (kind == FilmKind.DIP) "The bony point on top of the same shoulder, at the outer edge. Where you measured your upper arm from."
            else "The joint of the same arm: the middle of the round part."
        BodyScale.BELT ->
            (if (kind == FilmKind.DIP) "On the side nearest to the phone." else "The middle of your back.") +
                " Tap the middle of the belt, not its edge and not a white band. No belt? Take a spot with a clear edge or print, not plain cloth."
        else -> "For your grip width. You can skip it."
    }

    fun armLabel(kind: FilmKind): String = if (kind == FilmKind.DIP) "Arm, shoulder to wrist (cm)" else "Arm, shoulder to bar (cm)"

    /** Below the empty field for the arm. */
    fun noHeight(kind: FilmKind): String = "The app doesn't know your height, so type it in. " +
        if (kind == FilmKind.DIP) "Measure from the bony point of your shoulder to the crease of your wrist."
        else "Measure from the joint of your shoulder to the bar in your hand."

    /** After a distance that is far from the usual one. */
    fun wereTapsRight(kind: FilmKind): String = "Were the taps on the ${pointName(BodyScale.HAND, kind).lowercase()} and the shoulder?"

    /** For the sheet behind "est.", which stands for all body lifts. */
    const val TAPS_TIP = "Pick a picture with straight arms. Dips: tap the crease of the wrist and the bony point on top of the shoulder. " +
        "Pull-ups and chin-ups: tap the middle of the hand and of the shoulder."

    const val ARM_RULER = "Your arm is the ruler here, not a plate. A tap that's 2 cm off makes the numbers about 3% wrong. " +
        "Compare with your own videos, filmed the same way."
}
