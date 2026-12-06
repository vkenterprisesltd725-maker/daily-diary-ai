package com.dailydiary.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Custom synthesized audio engine matching assets/brand/sound_spec.json without external MP3 assets.
 */
class CozySoundPlayer(private val scope: CoroutineScope) {
    @Volatile
    var enabled: Boolean = true

    fun playPaperClick() {
        if (!enabled) return
        scope.launch(Dispatchers.Default) {
            playTone(freqHz = 520.0, endFreqHz = 240.0, durationMs = 32, amplitude = 0.25)
        }
    }

    fun playVaultUnlock() {
        if (!enabled) return
        scope.launch(Dispatchers.Default) {
            val notes = listOf(523.25, 659.25, 783.99)
            notes.forEach { freq ->
                playTone(freqHz = freq, endFreqHz = freq, durationMs = 110, amplitude = 0.30)
            }
        }
    }

    fun playVaultLock() {
        if (!enabled) return
        scope.launch(Dispatchers.Default) {
            playTone(440.0, 440.0, 65, 0.22)
            playTone(293.66, 293.66, 110, 0.22)
        }
    }

    private fun playTone(freqHz: Double, endFreqHz: Double, durationMs: Int, amplitude: Double) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val f = freqHz + (endFreqHz - freqHz) * t
            val envelope = exp(-4.5 * t)
            val v = sin(2.0 * PI * f * (i.toDouble() / sampleRate)) * envelope * amplitude
            samples[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        runCatching {
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 20L)
            track.stop()
            track.release()
        }
    }
}
