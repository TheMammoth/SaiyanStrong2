package com.saiyanstrong.data.draft

import com.saiyanstrong.domain.model.WorkoutDraft
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The running workout in one file in [folder]. A new version is written next to it first and then takes its place in one
 * step, so a crash while writing leaves the old version as it was.
 */
class WorkoutDraftFile(private val folder: File, private val replace: (from: File, to: File) -> Unit = ::replaceFile) {
    private val file = File(folder, FILE_NAME)
    // With the defaults: a set's time has "now" as its default, which would be left out or come back wrong.
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** null = no file, or one that can't be read; that one is kept under another name. */
    fun read(): WorkoutDraft? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString<WorkoutDraft>(file.readText())
        } catch (e: IOException) {
            setAside()
            null
        } catch (e: IllegalArgumentException) { // not JSON, or not a workout
            setAside()
            null
        }
    }

    fun write(draft: WorkoutDraft) {
        val next = File(folder, "$FILE_NAME.new")
        FileOutputStream(next).use {
            it.write(json.encodeToString(draft).toByteArray())
            it.fd.sync() // on the disk before it takes the old one's place
        }
        replace(next, file)
    }

    fun delete() {
        file.delete()
    }

    private fun setAside() {
        val broken = generateSequence(1) { it + 1 }.map { File(folder, "workout_draft_broken_$it.json") }.first { !it.exists() }
        runCatching { replaceFile(file, broken) }.onFailure { runCatching { file.copyTo(broken) } }
    }

    companion object {
        const val FILE_NAME = "workout_draft.json"
    }
}

private fun replaceFile(from: File, to: File) {
    Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}
