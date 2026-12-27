package com.zudon.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTimestamp
import android.media.AudioTrack
import androidx.annotation.RawRes
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Plays a sound at the media volume, with other music quieter meanwhile. Fails silently. */
class WavPlayer @Inject constructor(@ApplicationContext private val context: Context) {

    /**
     * Returns when the sound is silent again. [onHit] runs when the moment [hitMs] of the sound comes out of the speaker, and never if
     * the sound doesn't play. Cancelled: fades out in [fadeOutMs], and an [onHit] still to come doesn't come.
     */
    internal suspend fun play(sound: WavSound, fadeOutMs: Long = 0, hitMs: Long = 0, onHit: (() -> Unit)? = null) {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val quieterMusic = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
        val audioManager = context.getSystemService(AudioManager::class.java)
        var track: AudioTrack? = null
        try {
            // Without the focus it plays all the same.
            audioManager?.requestAudioFocus(quieterMusic)
            val playing = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(sound.sampleRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(sound.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track = playing
            playing.write(sound.file, sound.start, sound.size)
            playing.play()
            coroutineScope {
                val hit = onHit?.let { action -> launch { playing.awaitMoment(hitMs, sound.sampleRate); action() } }
                delay(sound.durationMs + SPEAKER_DELAY_MS)
                hit?.cancel() // it never started
            }
        } catch (e: CancellationException) {
            if (fadeOutMs > 0) withContext(NonCancellable) { track?.fadeOut(fadeOutMs) }
            throw e
        } catch (e: Exception) {
            // No sound is better than a crash.
        } finally {
            track?.release()
            audioManager?.abandonAudioFocusRequest(quieterMusic)
        }
    }

    /**
     * The phone says which part of the sound is in the speaker, so a slow start and Bluetooth count. If it doesn't say so soon after the
     * start, the part it has taken in has to do.
     */
    private suspend fun AudioTrack.awaitMoment(momentMs: Long, sampleRate: Int) {
        val timestamp = AudioTimestamp()
        val momentNs = momentMs * NS_PER_MS
        fun toNs(frames: Long) = frames * 1_000_000_000L / sampleRate
        var movingSinceNs: Long? = null
        while (true) {
            val nowNs = System.nanoTime()
            if (movingSinceNs == null && playbackHeadPosition > 0) movingSinceNs = nowNs
            val heardNs = when {
                getTimestamp(timestamp) && timestamp.framePosition > 0 -> toNs(timestamp.framePosition) + nowNs - timestamp.nanoTime
                movingSinceNs != null && nowNs - movingSinceNs > NO_TIMESTAMP_NS -> toNs(playbackHeadPosition.toLong())
                else -> null
            }
            val leftMs = heardNs?.let { (momentNs - it) / NS_PER_MS } ?: POLL_MS
            if (leftMs <= 0) return
            delay(minOf(leftMs, POLL_MS))
        }
    }

    private suspend fun AudioTrack.fadeOut(durationMs: Long) = runCatching {
        for (step in FADE_STEPS - 1 downTo 0) {
            setVolume(step / FADE_STEPS.toFloat())
            delay(durationMs / FADE_STEPS)
        }
    }

    private companion object {
        /** Bluetooth headphones play it later. */
        const val SPEAKER_DELAY_MS = 400L
        const val NS_PER_MS = 1_000_000L
        const val NO_TIMESTAMP_NS = 300 * NS_PER_MS
        const val POLL_MS = 5L
        const val FADE_STEPS = 10
    }
}

/** 16 bit, one channel: [size] bytes of sound from [start] in [file]. */
internal class WavSound(val file: ByteArray, val start: Int, val size: Int, val sampleRate: Int) {
    val durationMs: Long get() = size / 2 * 1_000L / sampleRate
}

internal fun Context.wavSound(@RawRes file: Int): WavSound = wavSound(resources.openRawResource(file).use { it.readBytes() })

/** A wav file with [samples] samples: silence at the end when the sound is shorter. */
internal fun WavSound.toWavFile(samples: Int): ByteArray {
    val bytes = samples * 2
    val header = 44
    return ByteBuffer.allocate(header + bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray(Charsets.US_ASCII)).putInt(header - 8 + bytes).put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
        // 16 more bytes about it: not packed, one channel, 16 bit.
        putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
        put("data".toByteArray(Charsets.US_ASCII)).putInt(bytes)
        put(file, start, minOf(size, bytes))
    }.array()
}

/** Finds the sound in a wav file; there can be other parts before and after it. */
internal fun wavSound(file: ByteArray): WavSound {
    val numbers = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
    var sampleRate = 0
    var at = 12
    while (at + 8 <= file.size) {
        val name = String(file, at, 4, Charsets.US_ASCII)
        val size = numbers.getInt(at + 4)
        if (name == "fmt ") sampleRate = numbers.getInt(at + 12)
        if (name == "data") return WavSound(file, at + 8, minOf(size, file.size - at - 8), sampleRate)
        at += 8 + size + size % 2
    }
    error("No sound in this file")
}
