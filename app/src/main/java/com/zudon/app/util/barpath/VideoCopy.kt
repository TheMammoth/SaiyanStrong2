package com.zudon.app.util.barpath

import java.io.File
import java.io.InputStream
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Copies what [open] gives into [file]. False = it can't be read, or nothing new came for [limitMs] (a video that is
 * only in the cloud, without internet). Then no part of it is left behind.
 */
internal suspend fun copyUnlessStuck(file: File, limitMs: Long, open: () -> InputStream?): Boolean {
    val lastBytesNs = AtomicLong(System.nanoTime())
    // On its own: a read that hangs can't be stopped, so nobody may have to wait for it.
    val copy = CoroutineScope(Dispatchers.IO).async {
        runCatching {
            val input = open() ?: return@async false
            input.use {
                file.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        val count = input.read(buffer)
                        ensureActive()
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        lastBytesNs.set(System.nanoTime())
                    }
                }
            }
        }.isSuccess
    }
    var isWhole = false
    try {
        while (!copy.isCompleted && System.nanoTime() - lastBytesNs.get() < limitMs * 1_000_000) {
            withTimeoutOrNull(CHECK_EVERY_MS) { copy.join() }
        }
        isWhole = copy.isCompleted && copy.await()
        return isWhole
    } finally {
        if (!isWhole) {
            copy.cancel()
            copy.invokeOnCompletion { file.delete() }
        }
    }
}

private const val BUFFER_BYTES = 64 * 1024
private const val CHECK_EVERY_MS = 250L
