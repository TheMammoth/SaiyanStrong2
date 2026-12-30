package com.zudon.app.util.barpath

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MediaMetadataRetriever/VideoFrames both need a real file path, not a content://
 * Uri, so a gallery-picked video is copied into cache first — mirrors the cache-copy
 * pattern SessionShareImageSaver already uses for the opposite direction (file -> share).
 */
@Singleton
class BarPathVideoImporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /** Null = it can't be read, or nothing came for [STUCK_MS]. */
    suspend fun importFromGallery(uri: Uri): String? = withContext(Dispatchers.IO) {
        val importsDir = RecordingCache.dirOf(context).apply { mkdirs() }
        val file = File(importsDir, "imported_${System.currentTimeMillis()}.mp4")
        file.absolutePath.takeIf { copyUnlessStuck(file, STUCK_MS) { context.contentResolver.openInputStream(uri) } }
    }

    private companion object {
        const val STUCK_MS = 30_000L
    }
}
