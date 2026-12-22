package com.saiyanstrong.util.barpath

import android.content.Context
import android.os.Build
import com.saiyanstrong.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

/**
 * "Report a tracking problem": a zip in cache/shares/ with frames.csv, analysis.json, device.txt and
 * (only when asked) the trimmed clip. Nothing is sent — the caller opens the share sheet.
 * No name, email or account goes in.
 */
class TrackingReportBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaStore: AnalysisMediaStore,
) {
    class Clip(val sourcePath: String, val startUs: Long, val endUs: Long, /** The source is already only the trimmed part. */ val alreadyTrimmed: Boolean)

    suspend fun build(framesCsv: String, analysisJson: String, clip: Clip?): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shares").apply { mkdirs() }
        val zip = File(dir, "saiyanstrong-tracking-report.zip")
        var tempClip: File? = null
        try {
            val clipFile = clip?.let {
                if (it.alreadyTrimmed) File(it.sourcePath)
                else File(dir, "report-clip.mp4").also { out ->
                    tempClip = out
                    mediaStore.saveClip(it.sourcePath, it.startUs, it.endUs, outFile = out)
                }
            }?.takeIf { it.exists() && it.length() > 0 }
            ZipOutputStream(zip.outputStream().buffered()).use { out ->
                fun text(name: String, body: String) {
                    out.putNextEntry(ZipEntry(name)); out.write(body.toByteArray()); out.closeEntry()
                }
                text("frames.csv", framesCsv)
                text("analysis.json", analysisJson)
                text("device.txt", deviceInfo())
                clipFile?.let { f ->
                    out.putNextEntry(ZipEntry("clip.mp4"))
                    f.inputStream().use { it.copyTo(out) }
                    out.closeEntry()
                }
            }
        } finally {
            tempClip?.delete()
        }
        zip
    }

    private fun deviceInfo(): String = buildString {
        append("app=").append(BuildConfig.VERSION_NAME).append(" (").append(BuildConfig.VERSION_CODE).append(")\n")
        append("distribution=").append(BuildConfig.DISTRIBUTION).append('\n')
        append("device=").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
        append("android=").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
    }
}
