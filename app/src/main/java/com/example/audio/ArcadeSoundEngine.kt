package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Motor de efectos de sonido sintetizados por software (sin archivos externos).
 * Genera ondas senoidales, cuadradas y ruido blanco para cada evento del juego.
 */
class ArcadeSoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var isMuted: Boolean = false

    fun playMove() {
        if (isMuted) return
        playAsync {
            synthesizeTone(startFreq = 320.0, endFreq = 360.0, durationMs = 35, volume = 0.22f, square = true)
        }
    }

    fun playRotate() {
        if (isMuted) return
        playAsync {
            synthesizeTone(startFreq = 440.0, endFreq = 740.0, durationMs = 65, volume = 0.25f, square = false)
        }
    }

    fun playLand() {
        if (isMuted) return
        playAsync {
            synthesizeTone(startFreq = 170.0, endFreq = 85.0, durationMs = 65, volume = 0.28f, square = false)
        }
    }

    fun playLineClear(linesCount: Int, colorBonus: Boolean) {
        if (isMuted) return
        playAsync {
            val notes = when {
                linesCount >= 6 -> doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51, 1567.98)
                colorBonus -> doubleArrayOf(587.33, 739.99, 880.0, 1174.66)
                linesCount >= 4 -> doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                else -> doubleArrayOf(493.88, 659.25, 880.0)
            }
            synthesizeArpeggio(notes, noteDurationMs = if (linesCount >= 6) 75 else 65, volume = 0.30f)
        }
    }

    fun playExplosion() {
        if (isMuted) return
        playAsync {
            val durationMs = 420
            val numSamples = (sampleRate * durationMs) / 1000
            val samples = ShortArray(numSamples)
            var phase = 0.0
            for (i in 0 until numSamples) {
                val t = i.toDouble() / numSamples
                val env = exp(-4.2 * t)
                val freq = 145.0 * exp(-2.5 * t) + 28.0
                phase += 2.0 * PI * freq / sampleRate
                val boom = sin(phase) * 0.65
                val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.55 * exp(-2.8 * t)
                val mixed = ((boom + noise) * env * 0.65).coerceIn(-1.0, 1.0)
                samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
            }
            samples
        }
    }

    fun playLevelUp() {
        if (isMuted) return
        playAsync {
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
            synthesizeArpeggio(notes, noteDurationMs = 80, volume = 0.30f)
        }
    }

    fun playGameOver() {
        if (isMuted) return
        playAsync {
            val notes = doubleArrayOf(392.0, 349.23, 311.13, 261.63, 196.0)
            synthesizeArpeggio(notes, noteDurationMs = 110, volume = 0.28f)
        }
    }

    fun playVictory() {
        if (isMuted) return
        playAsync {
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 987.77, 1046.50, 1318.51)
            synthesizeArpeggio(notes, noteDurationMs = 95, volume = 0.32f)
        }
    }

    fun release() {
        scope.cancel()
    }

    private fun playAsync(generator: () -> ShortArray) {
        scope.launch {
            runCatching {
                val pcm = generator()
                playPcm(pcm)
            }
        }
    }

    private fun synthesizeTone(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        volume: Float,
        square: Boolean
    ): ShortArray {
        val numSamples = (sampleRate * durationMs) / 1000
        val samples = ShortArray(numSamples)
        var phase = 0.0
        for (i in 0 until numSamples) {
            val progress = i.toDouble() / numSamples
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / sampleRate
            val wave = if (square) {
                if (sin(phase) >= 0.0) 0.7 else -0.7
            } else {
                sin(phase)
            }
            // Envolvente suave para evitar chasquidos al inicio y al final
            val attack = (i / (sampleRate * 0.004)).coerceAtMost(1.0)
            val release = (1.0 - progress).coerceAtLeast(0.0)
            val value = (wave * attack * release * volume).coerceIn(-1.0, 1.0)
            samples[i] = (value * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun synthesizeArpeggio(
        frequencies: DoubleArray,
        noteDurationMs: Int,
        volume: Float
    ): ShortArray {
        val perNote = (sampleRate * noteDurationMs) / 1000
        val totalSamples = perNote * frequencies.size
        val samples = ShortArray(totalSamples)
        for (n in frequencies.indices) {
            val freq = frequencies[n]
            var phase = 0.0
            val offset = n * perNote
            for (i in 0 until perNote) {
                val progress = i.toDouble() / perNote
                phase += 2.0 * PI * freq / sampleRate
                val harmonic = sin(phase) * 0.75 + sin(phase * 2.0) * 0.25
                val env = (1.0 - progress * 0.85) * (i / (sampleRate * 0.005)).coerceAtMost(1.0)
                val value = (harmonic * env * volume).coerceIn(-1.0, 1.0)
                samples[offset + i] = (value * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return samples
    }

    private suspend fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        val byteSize = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteSize)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(minBuf)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / sampleRate + 60L
            delay(durationMs)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
