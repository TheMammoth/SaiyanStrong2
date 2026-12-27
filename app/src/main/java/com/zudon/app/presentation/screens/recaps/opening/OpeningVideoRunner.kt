package com.zudon.app.presentation.screens.recaps.opening

import android.graphics.Bitmap
import android.util.Log
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.Recap
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything a video shows. Two that are equal give the same video. */
data class OpeningVideoContent(val recap: Recap, val plan: OpeningPlan)

/** The one video of a recap that is being made or was made last. [run] = which attempt: an old one can't write into a new one. */
data class OpeningVideoState(val content: OpeningVideoContent, val step: Step, val run: Int) {
    sealed interface Step {
        data class Making(val percent: Int) : Step
        data class Done(val file: File) : Step
        data object Failed : Step
    }

    /** The same recap with the same numbers isn't made twice, as long as its video is there. */
    fun canServe(content: OpeningVideoContent, isThere: (File) -> Boolean = File::exists): Boolean = this.content == content && when (step) {
        is Step.Making -> true
        is Step.Done -> isThere(step.file)
        Step.Failed -> false
    }
}

/** Makes the video of a recap in the scope of the app, so it goes on when the page is left. One at a time. Call it from the main thread. */
@Singleton
class OpeningVideoRunner @Inject constructor(private val maker: OpeningVideoMaker) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var runs = 0

    private val _state = MutableStateFlow<OpeningVideoState?>(null)
    val state: StateFlow<OpeningVideoState?> = _state.asStateFlow()

    /** Stops one that is still being made for another recap. [card] null = the picture for the end couldn't be drawn. */
    fun start(content: OpeningVideoContent, card: Bitmap?) {
        if (_state.value?.canServe(content) == true) return
        val before = job
        before?.cancel()
        val run = ++runs
        fun show(step: OpeningVideoState.Step) = _state.update { if (it?.run == run) it.copy(step = step) else it }
        _state.value = OpeningVideoState(content, if (card == null) OpeningVideoState.Step.Failed else OpeningVideoState.Step.Making(0), run)
        if (card == null) return
        job = scope.launch {
            before?.join()
            try {
                val file = maker.make(content.plan, card) { percent -> show(OpeningVideoState.Step.Making(percent)) }
                show(OpeningVideoState.Step.Done(file))
                // Cancelled in the very last moment.
                if (_state.value?.run != run) file.delete()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) { // also when the memory is full
                Log.w("OpeningVideoRunner", "making the video failed", t)
                show(OpeningVideoState.Step.Failed)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _state.value = null
    }

    /** Android may empty the cache at any time: a video that is gone isn't offered any more. */
    fun forgetIfGone() = _state.update { state -> state?.takeUnless { it.step is OpeningVideoState.Step.Done && !it.step.file.exists() } }
}
