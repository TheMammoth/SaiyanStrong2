package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.ClipInfo
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

/**
 * The files of the clips in [folder]: a video and a small file with its [ClipInfo]. The recordings come from [recordings], on the same
 * storage, so a move takes no time and no extra space.
 */
class PendingClipFiles(private val folder: File, private val recordings: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun video(fileName: String) = File(folder, fileName)
    private fun infoFile(fileName: String) = File(folder, "$fileName.json")
    private fun deletedFile(fileName: String) = File(folder, "$fileName$DELETED")

    /** The small file first: a video in this folder always has one. Null = nothing changed. */
    fun moveIn(from: File, info: ClipInfo): String? {
        folder.mkdirs()
        val fileName = "clip_${info.filmedMs}_${from.nameWithoutExtension.filter(Char::isLetterOrDigit)}.mp4"
        val moved = runCatching {
            FileOutputStream(infoFile(fileName)).use {
                it.write(json.encodeToString(info).toByteArray())
                it.fd.sync()
            }
            from.renameTo(video(fileName))
        }.getOrDefault(false)
        if (!moved) infoFile(fileName).delete()
        return fileName.takeIf { moved }
    }

    fun moveOut(fileName: String): File? {
        recordings.mkdirs()
        val to = File(recordings, fileName)
        if (!video(fileName).renameTo(to)) return null
        infoFile(fileName).delete()
        return to
    }

    fun readInfo(fileName: String): ClipInfo? =
        runCatching { json.decodeFromString<ClipInfo>(infoFile(fileName).readText()) }.getOrNull()

    /** The name says first that it's deleted: when the app closes halfway, [finishDeletes] knows it may go. */
    fun delete(fileName: String) {
        if (video(fileName).exists() && !video(fileName).renameTo(deletedFile(fileName))) video(fileName).delete()
        infoFile(fileName).delete()
        deletedFile(fileName).delete()
    }

    fun finishDeletes() {
        folder.listFiles { file -> file.name.endsWith(DELETED) }?.forEach { delete(it.name.removeSuffix(DELETED)) }
    }

    /** Every clip. One whose small file can't be read is there too, without its exercise. */
    fun all(): Map<String, ClipInfo> = folder.listFiles { file -> file.extension == "mp4" }.orEmpty().associate { file ->
        val filmedMs = file.lastModified()
        file.name to (readInfo(file.name) ?: ClipInfo(exerciseId = -1, weightKg = 0.0, reps = 0, setMs = filmedMs, filmedMs = filmedMs))
    }

    fun freeBytes(): Long = (recordings.takeIf { it.exists() } ?: recordings.parentFile)?.usableSpace ?: Long.MAX_VALUE

    private companion object {
        const val DELETED = ".deleted"
    }
}
