package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.PostVideoOptions
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.util.SessionShareImageSaver
import com.zudon.app.util.VideoGallerySaver
import com.zudon.app.util.barpath.PathVideoExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** "Post": makes the video with the overlay in it, then saves it to the gallery or shares it. */
internal class BarPathVideoPosting(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val userRepository: UserRepository,
    private val exporter: PathVideoExporter,
    private val gallerySaver: VideoGallerySaver,
    private val shareSaver: SessionShareImageSaver,
) {
    private val uiState = session.uiState
    private var job: Job? = null

    /** What the last video was made from: Save and then Share doesn't make it twice. */
    private data class Made(val sourcePath: String, val cut: ClipCut, val scene: OverlayScene, val file: File)

    private var lastMade: Made? = null

    /** "Drag to move" next to the numbers, until it was seen once. */
    val showsMoveHint: StateFlow<Boolean> = userRepository.getNumbersMoveHintSeen().map { !it }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), false)

    fun onMoveHintSeen() {
        scope.launch { userRepository.setNumbersMoveHintSeen() }
    }

    /** The numbers on this video were moved, here or on the result page; null = back to the automatic place. */
    fun onMoveNumbers(place: NumbersPlace?) {
        if (uiState.value.postVideo?.export is VideoExport.Running) return
        uiState.update { state ->
            val path = state.videoPath
            state.copy(
                movedNumbers = if (place == null || path == null) null else MovedNumbers(path, place),
                postVideo = state.postVideo?.copy(export = VideoExport.Idle)
            )
        }
    }

    /** Opens the page. [positionMs] = where the video is now; it decides which rep "this rep" is. */
    fun onOpen(positionMs: Long) {
        scope.launch {
            val options = userRepository.getPostVideoOptions().first()
            uiState.update { state ->
                val reps = state.repResults.filter { it.analysis.metrics != null }
                val nearest = nearestRep(reps.mapNotNull { it.analysis.metrics }, positionMs)
                state.copy(postVideo = PostVideoState(options, repNumber = nearest?.takeIf { reps.size > 1 }?.let { reps[it].index }))
            }
        }
    }

    fun onClose() {
        job?.cancel()
        uiState.update { it.copy(postVideo = null) }
    }

    fun onOptionsChanged(options: PostVideoOptions) {
        if (uiState.value.postVideo?.export is VideoExport.Running) return
        uiState.update { it.copy(postVideo = it.postVideo?.copy(options = options, export = VideoExport.Idle)) }
        scope.launch { userRepository.setPostVideoOptions(options) }
    }

    fun onCancel() {
        job?.cancel()
        setExport(VideoExport.Idle)
    }

    /** [painter] draws exactly what the preview shows. */
    fun onExport(painter: OverlayPainter, share: Boolean) {
        val state = uiState.value
        val post = state.postVideo ?: return
        val source = state.videoPath ?: return
        if (post.export is VideoExport.Running) return
        val cut = clipCut(state.postRange(post), state.timeOffsetMs)
        setExport(VideoExport.Running(0))
        val previous = job
        job = scope.launch {
            try {
                previous?.join()
                val file = lastMade?.takeIf { it.sourcePath == source && it.cut == cut && it.scene == painter.scene && it.file.exists() }?.file
                    ?: make(source, cut, painter)
                if (share) {
                    shareSaver.shareFile(file, "video/mp4", "Share your lift")
                    setExport(VideoExport.Idle)
                } else if (VideoGallerySaver.isSupported) {
                    setExport(VideoExport.Saved(gallerySaver.save(file).toString()))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.w("BarPathVideoPosting", "making the video failed", t)
                setExport(VideoExport.Failed(toShare = share))
            }
        }
    }

    private suspend fun make(source: String, cut: ClipCut, painter: OverlayPainter): File {
        lastMade = null
        delay(PREVIEW_STOP_MS)
        val own = painter.copy() // the preview's painter belongs to the screen's thread
        val file = exporter.export(
            sourcePath = source, startMs = cut.fileStartMs, endMs = cut.fileEndMs, sizeFor = ::postVideoSize,
            paint = { canvas, width, height, exportedUs ->
                own.draw(canvas, FittedRect(0f, 0f, width.toFloat(), height.toFloat()), cut.originalMs(exportedUs))
            },
            onProgress = { setExport(VideoExport.Running(it)) }
        )
        lastMade = Made(source, cut, painter.scene, file)
        return file
    }

    private fun setExport(export: VideoExport) {
        uiState.update { it.copy(postVideo = it.postVideo?.copy(export = export)) }
    }

    private companion object {
        /** The preview lets go of the video decoder first: some phones can't run enough of them for 4K. */
        const val PREVIEW_STOP_MS = 200L
    }
}

/** The part of the video the page shows and exports (original ms). */
internal fun BarPathCaptureUiState.postRange(post: PostVideoState): LongRange {
    val rep: RepMetrics? = if (post.options.wholeClip) null
    else post.repNumber?.let { number -> repResults.firstOrNull { it.index == number }?.analysis?.metrics }
    return postRange(rep, trimStartMs, trimEndMs)
}
