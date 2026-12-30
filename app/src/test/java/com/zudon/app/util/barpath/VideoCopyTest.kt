package com.zudon.app.util.barpath

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** A picked video is copied whole, or not at all. */
class VideoCopyTest {

    @get:Rule
    val temporary = TemporaryFolder()
    private val file get() = File(temporary.root, "imported.mp4")

    private fun copy(limitMs: Long = 60_000, open: () -> InputStream?) = runBlocking { withTimeout(30_000) { copyUnlessStuck(file, limitMs, open) } }

    /** The copy that was given up cleans up on its own thread. */
    private fun assertFileGoes() {
        val endNs = System.nanoTime() + 10_000_000_000
        while (file.exists() && System.nanoTime() < endNs) Thread.sleep(20)
        assertFalse(file.exists())
    }

    @Test
    fun `a video that can be read is copied whole`() {
        val video = ByteArray(300_000) { (it % 251).toByte() }
        assertTrue(copy { ByteArrayInputStream(video) })
        assertArrayEquals(video, file.readBytes())
    }

    @Test
    fun `a video that isn't there or can't be opened gives false`() {
        assertFalse(copy { null })
        assertFalse(copy { throw SecurityException("not allowed") })
        assertFileGoes()
    }

    @Test
    fun `a video that breaks off leaves nothing behind`() {
        assertFalse(copy { StartThen { throw IOException("no internet") } })
        assertFileGoes()
    }

    @Test
    fun `a video that never comes is given up`() {
        val never = CountDownLatch(1)
        assertFalse(copy(limitMs = 500) { never.await(); null })
        never.countDown()
    }

    @Test
    fun `a video that stops half way is given up, and its part goes`() {
        val never = CountDownLatch(1)
        assertFalse(copy(limitMs = 500) { StartThen { never.await(); -1 } })
        never.countDown()
        assertFileGoes()
    }

    /** Gives 1000 bytes, then [next]. */
    private class StartThen(private val next: () -> Int) : InputStream() {
        private var isStarted = false
        override fun read(): Int = throw UnsupportedOperationException()
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (isStarted) return next()
            isStarted = true
            return minOf(1000, length)
        }
    }
}
