package com.saiyanstrong.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import com.saiyanstrong.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * The sounds of the rest timer: a tick, and a ring bell that rings twice (licence: `docs/licences/MIT-BoxingClock.txt`). Both follow
 * the media volume, so a phone with its media muted stays silent.
 */
@Singleton
class RestTimerSoundPlayer @Inject constructor(@ApplicationContext private val context: Context) {

    private val bell: WavSound by lazy { wavSound(context.resources.openRawResource(R.raw.rest_bell).use { it.readBytes() }) }

    fun playTick(enabled: Boolean) {
        if (!enabled) return
        runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, TICK_VOLUME).apply {
                startTone(ToneGenerator.TONE_PROP_BEEP2, TICK_DURATION_MS)
            }
        }
        runCatching { bell } // read now, so it starts at once at the end of the rest
    }

    /** Returns when the bell is silent again. Other music gets quieter meanwhile. */
    suspend fun playBell(enabled: Boolean) {
        if (!enabled) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val quieterMusic = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
        val audioManager = context.getSystemService(AudioManager::class.java)
        var track: AudioTrack? = null
        try {
            // Without the focus it rings all the same.
            audioManager?.requestAudioFocus(quieterMusic)
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(bell.sampleRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(bell.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(bell.file, bell.start, bell.size)
            track.play()
            delay(bell.durationMs + SPEAKER_DELAY_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A rest without a sound is better than a crash.
        } finally {
            track?.release()
            audioManager?.abandonAudioFocusRequest(quieterMusic)
        }
    }

    private companion object {
        const val TICK_VOLUME = 90
        const val TICK_DURATION_MS = 120
        /** Bluetooth headphones play it later. */
        const val SPEAKER_DELAY_MS = 400L
    }
}

/** 16 bit, one channel: [size] bytes of sound from [start] in [file]. */
internal class WavSound(val file: ByteArray, val start: Int, val size: Int, val sampleRate: Int) {
    val durationMs: Long get() = size / 2 * 1_000L / sampleRate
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
