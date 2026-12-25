package com.saiyanstrong.util

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class WavSoundTest {

    private fun wav(vararg parts: Pair<String, ByteArray>): ByteArray {
        val buffer = ByteBuffer.allocate(12 + parts.sumOf { 8 + it.second.size + it.second.size % 2 }).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray()).putInt(0).put("WAVE".toByteArray())
        parts.forEach { (name, bytes) ->
            buffer.put(name.toByteArray()).putInt(bytes.size).put(bytes)
            if (bytes.size % 2 == 1) buffer.put(0)
        }
        return buffer.array()
    }

    private val format = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
        .putShort(1).putShort(1).putInt(44_100).putInt(88_200).putShort(2).putShort(16).array()

    @Test
    fun `finds the sound between the other parts`() {
        val sound = wavSound(wav("fmt " to format, "LIST" to ByteArray(5), "data" to ByteArray(88_200) { 7 }, "LIST" to ByteArray(4)))
        assertEquals(44_100, sound.sampleRate)
        assertEquals(88_200, sound.size)
        assertEquals(1_000L, sound.durationMs)
        assertEquals(7, sound.file[sound.start].toInt())
        assertEquals(7, sound.file[sound.start + sound.size - 1].toInt())
    }
}
