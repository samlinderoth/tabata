package com.samuel.tabata

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates beeps and the finish melody as PCM sine waves.
 * Each call dispatches to a single-thread executor so beeps don't queue up
 * forever and the timer loop never blocks on audio.
 */
class BeepPlayer {

    private val sampleRate = 44100
    private val executor = Executors.newSingleThreadExecutor()

    fun playShortBeep() = enqueue {
        playBuffer(buildTone(880.0, 0.5))
    }

    fun playLongBeep() = enqueue {
        playBuffer(buildTone(1320.0, 1.0))
    }

    /** Cheery C-major arpeggio: C5 E5 G5 C6 (last note held). */
    fun playFinishMelody() = enqueue {
        val notes = listOf(
            523.25 to 0.18,
            659.25 to 0.18,
            783.99 to 0.18,
            1046.50 to 0.7,
        )
        val total = notes.sumOf { (sampleRate * it.second).toInt() }
        val buffer = ShortArray(total)
        var idx = 0
        for ((freq, dur) in notes) {
            val n = (sampleRate * dur).toInt()
            fillSine(buffer, idx, n, freq)
            idx += n
        }
        playBuffer(buffer)
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun enqueue(block: () -> Unit) {
        if (!executor.isShutdown) executor.execute(block)
    }

    private fun buildTone(freq: Double, durationSec: Double): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val buffer = ShortArray(n)
        fillSine(buffer, 0, n, freq)
        return buffer
    }

    private fun fillSine(buffer: ShortArray, offset: Int, count: Int, freq: Double) {
        val attack = (sampleRate * 0.008).toInt().coerceAtMost(count / 4)
        val release = (sampleRate * 0.03).toInt().coerceAtMost(count / 4)
        val amp = 0.6
        for (i in 0 until count) {
            val env = when {
                i < attack -> i.toDouble() / attack
                i > count - release -> (count - i).toDouble() / release
                else -> 1.0
            }
            val sample = sin(2.0 * PI * i * freq / sampleRate) * amp * env
            buffer[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun playBuffer(buffer: ShortArray) {
        val sizeBytes = buffer.size * 2
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sizeBytes)

        val track = AudioTrack(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
            minBuffer,
            AudioTrack.MODE_STREAM,
            AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
        try {
            // MODE_STREAM: start playing first, then feed data. write() blocks
            // until the device buffer has room, so playback ends naturally when
            // we exit this call.
            track.play()
            var written = 0
            while (written < buffer.size) {
                val n = track.write(buffer, written, buffer.size - written)
                if (n <= 0) break
                written += n
            }
            // Wait for the tail of the buffer to actually reach the speaker.
            val durationMs = (buffer.size * 1000L) / sampleRate
            try {
                Thread.sleep(durationMs + 80)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        } finally {
            try { track.stop() } catch (_: IllegalStateException) {}
            track.release()
        }
    }
}
