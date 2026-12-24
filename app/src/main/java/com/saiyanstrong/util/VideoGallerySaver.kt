package com.saiyanstrong.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** Copies a video into the phone's gallery (Movies/SaiyanStrong). No permission needed from Android 10. */
@Singleton
class VideoGallerySaver @Inject constructor(@ApplicationContext private val context: Context) {

    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun save(video: File): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = "SaiyanStrong_${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SaiyanStrong")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: error("The gallery didn't take the video")
        try {
            val out = resolver.openOutputStream(uri) ?: error("The gallery didn't take the video")
            out.use { video.inputStream().use { input -> input.copyTo(it) } }
            ensureActive() // cancelled while copying: it must not show up in the gallery
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            uri
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    companion object {
        /** Android 8 and 9 would need a storage permission: there the video can only be shared. */
        @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.Q)
        val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }
}
