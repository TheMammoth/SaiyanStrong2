package com.saiyanstrong.util

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

/** Puts the exported files in one zip in cache/shares/. Nothing is sent: the caller opens the share sheet. */
class DataExportWriter @Inject constructor(@ApplicationContext private val context: Context) {

    /** [files] = file name → its text. */
    suspend fun write(files: Map<String, String>): File = withContext(Dispatchers.IO) {
        clearExports(context)
        val zip = File(sharesDir(context).apply { mkdirs() }, "$PREFIX${LocalDate.now()}.zip")
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            files.forEach { (name, text) ->
                out.putNextEntry(ZipEntry(name))
                out.write(text.toByteArray())
                out.closeEntry()
            }
        }
        zip
    }

    companion object {
        private const val PREFIX = "saiyanstrong-export-"

        private fun sharesDir(context: Context) = File(context.cacheDir, "shares")

        /** Android doesn't say when sharing is done, so old exports go before a new one and at app start. */
        fun clearExports(context: Context) {
            sharesDir(context).listFiles { file -> file.name.startsWith(PREFIX) }?.forEach { it.delete() }
        }
    }
}
