package com.zudon.app.presentation.screens.recaps

import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.util.OpeningVideo
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoContent
import com.zudon.app.presentation.screens.recaps.opening.OpeningVideoState

/** The video of the recap that is open. */
sealed interface RecapVideo {
    /** Not made yet. [text] = what will be in it. [otherLabel] = the period of another video that is still being made. */
    data class Offer(val text: String, val otherLabel: String?) : RecapVideo
    data class Making(val percent: Int) : RecapVideo
    data class Ready(val save: GallerySave) : RecapVideo
    data object Failed : RecapVideo
}

sealed interface GallerySave {
    data object NotYet : GallerySave
    data object Saving : GallerySave
    data class Saved(val uri: String) : GallerySave
    data object Failed : GallerySave
}

/** null = no opening, so no video, and "Share recap" doesn't ask. */
internal fun videoContentOf(recap: Recap?, plan: OpeningPlan?): OpeningVideoContent? =
    if (recap == null || recap.sets == 0 || plan == null) null else OpeningVideoContent(recap, plan)

/** [state] can belong to another recap, or to this one before its numbers changed. */
internal fun recapVideo(content: OpeningVideoContent?, state: OpeningVideoState?, save: GallerySave): RecapVideo? {
    if (content == null) return null
    if (state?.content != content) {
        return RecapVideo.Offer(videoText(content.plan), state?.takeIf { it.step is OpeningVideoState.Step.Making }?.let { periodLabel(it.content.recap.period) })
    }
    return when (val step = state.step) {
        is OpeningVideoState.Step.Making -> RecapVideo.Making(step.percent)
        is OpeningVideoState.Step.Done -> RecapVideo.Ready(save)
        OpeningVideoState.Step.Failed -> RecapVideo.Failed
    }
}

internal fun videoText(plan: OpeningPlan): String {
    val period = when (plan.kind) {
        RecapKind.WEEK -> "this week"
        RecapKind.MONTH -> "this month"
    }
    return "Your exercises, kg and PRs of $period, with sound. About ${OpeningVideo.roundSeconds(plan.times)} seconds."
}
