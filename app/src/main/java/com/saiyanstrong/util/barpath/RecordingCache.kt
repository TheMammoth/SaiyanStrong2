package com.saiyanstrong.util.barpath

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** The whole recordings and the copies of gallery videos, about 2 MB per second. Only a saved, trimmed clip is kept, somewhere else. */
class RecordingCache @Inject constructor(@ApplicationContext private val context: Context) {

    /** Does nothing for a video that isn't in the cache, like a saved clip. */
    fun delete(path: String?) {
        val file = File(path ?: return)
        if (file.parentFile == dirOf(context)) runCatching { file.delete() }
    }

    companion object {
        fun dirOf(context: Context) = File(context.cacheDir, "bar_path")

        /** At app start: nothing from before [beforeMs] can be opened any more. */
        fun clear(context: Context, beforeMs: Long) {
            dirOf(context).listFiles { file -> file.lastModified() < beforeMs }?.forEach { it.delete() }
        }
    }
}
