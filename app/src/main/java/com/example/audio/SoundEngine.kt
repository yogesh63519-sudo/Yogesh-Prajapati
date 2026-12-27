package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural PCM audio synthesizer for Track Dash SFX.
 * Generates all arcade sounds in memory so no external audio assets are needed.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var isEnabled: Boolean = true

    private val jumpPcm: ShortArray by lazy { synthJump() }
    private val slidePcm: ShortArray by lazy { synthSlide() }
    private val lanePcm: ShortArray by lazy { synthLaneSwitch() }
    private val powerUpPcm: ShortArray by lazy { synthPowerUp() }
    private val shieldBreakPcm: ShortArray by lazy { synthShieldBreak() }
    private val crashPcm: ShortArray by lazy { synthCrash() }
    private val purchasePcm: ShortArray by lazy { synthPurchase() }
    private val buttonPcm: ShortArray by lazy { synthButton() }
    private val coinPcms: Array<ShortArray> by lazy {
        Array(6) { step -> synthCoin(step) }
    }

    fun playJump() = playAsync(jumpPcm, 0.55f)
    fun playSlide() = playAsync(slidePcm, 0.45f)
    fun playLaneSwitch() = playAsync(lanePcm, 0.35f)
    fun playPowerUp() = playAsync(powerUpPcm, 0.65f)
    fun playShieldBreak() = playAsync(shieldBreakPcm, 0.7f)
    fun playCrash() = playAsync(crashPcm, 0.75f)
    fun playPurchase() = playAsync(purchasePcm, 0.6f)
    fun playButton() = playAsync(buttonPcm, 0.3f)

    fun playCoin(streak: Int) {
        val idx = streak.coerceIn(0, coinPcms.lastIndex)
        playAsync(coinPcms[idx], 0.4f)
    }

    private fun playAsync(samples: ShortArray, volume: Float) {
        if (!isEnabled) return
        scope.launch {
            try {
                val bufferBytes = samples.size * 2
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
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.setVolume(volume)
                track.play()
                val durationMs = (samples.size * 1000L / sampleRate) + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Swallow audio errors gracefully on devices without audio sink
            }
        }
    }

    fun release() {
        scope.cancel()
    }

    private fun synthJump(): ShortArray {
        val dur = 0.19
        val n = (sampleRate * dur).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toDouble() / n
            val freq = 260.0 + 520.0 * p * p
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - p) * (1.0 - exp(-t * 90.0))
            val sample = (sin(phase) * 0.75 + sin(phase * 2.0) * 0.25) * env
            (sample * Short.MAX_VALUE * 0.85).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthSlide(): ShortArray {
        val dur = 0.22
        val n = (sampleRate * dur).toInt()
        var phase = 0.0
        val rng = Random(7)
        var lastNoise = 0.0
        return ShortArray(n) { i ->
            val p = i.toDouble() / n
            val freq = 340.0 - 210.0 * p
            phase += 2.0 * PI * freq / sampleRate
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            lastNoise = lastNoise * 0.78 + rawNoise * 0.22
            val env = sin(p * PI)
            val sample = (sin(phase) * 0.35 + lastNoise * 0.65) * env
            (sample * Short.MAX_VALUE * 0.7).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthLaneSwitch(): ShortArray {
        val dur = 0.075
        val n = (sampleRate * dur).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val p = i.toDouble() / n
            val freq = 420.0 + 180.0 * p
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - p) * (1.0 - p)
            val sample = sin(phase) * env
            (sample * Short.MAX_VALUE * 0.65).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthCoin(step: Int): ShortArray {
        val dur = 0.17
        val n = (sampleRate * dur).toInt()
        val baseFreq = 880.0 * (1.0 + step * 0.075)
        val highFreq = baseFreq * 1.498
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toDouble() / n
            val freq = if (p < 0.38) baseFreq else highFreq
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 16.0)
            val sample = (sin(phase) * 0.8 + sin(phase * 2.0) * 0.18) * env
            (sample * Short.MAX_VALUE * 0.8).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthPowerUp(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
        val dur = 0.38
        val n = (sampleRate * dur).toInt()
        val seg = n / notes.size
        var phase = 0.0
        return ShortArray(n) { i ->
            val idx = (i / seg).coerceIn(0, notes.lastIndex)
            val localP = (i % seg).toDouble() / seg
            phase += 2.0 * PI * notes[idx] / sampleRate
            val env = (1.0 - localP * 0.45) * (1.0 - (i.toDouble() / n) * 0.35)
            val sample = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.28) * env
            (sample * Short.MAX_VALUE * 0.78).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthShieldBreak(): ShortArray {
        val dur = 0.32
        val n = (sampleRate * dur).toInt()
        var phase = 0.0
        val rng = Random(42)
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toDouble() / n
            val freq = 920.0 * (1.0 - p * 0.75)
            phase += 2.0 * PI * freq / sampleRate
            val shimmer = sin(phase * 3.1) * 0.4
            val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.35
            val env = exp(-t * 8.0)
            val sample = (sin(phase) * 0.55 + shimmer + noise) * env
            (sample * Short.MAX_VALUE * 0.78).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthCrash(): ShortArray {
        val dur = 0.42
        val n = (sampleRate * dur).toInt()
        var phase = 0.0
        val rng = Random(99)
        var filt = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val p = i.toDouble() / n
            val freq = 140.0 * (1.0 - p * 0.7)
            phase += 2.0 * PI * freq / sampleRate
            val raw = rng.nextDouble() * 2.0 - 1.0
            filt = filt * 0.65 + raw * 0.35
            val env = exp(-t * 6.5)
            val sample = (sin(phase) * 0.65 + filt * 0.6) * env
            (sample * Short.MAX_VALUE * 0.9).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthPurchase(): ShortArray {
        val notes = doubleArrayOf(659.25, 987.77, 1318.51)
        val dur = 0.28
        val n = (sampleRate * dur).toInt()
        val seg = n / notes.size
        var phase = 0.0
        return ShortArray(n) { i ->
            val idx = (i / seg).coerceIn(0, notes.lastIndex)
            val t = (i % seg).toDouble() / sampleRate
            phase += 2.0 * PI * notes[idx] / sampleRate
            val env = exp(-t * 14.0)
            val sample = (sin(phase) * 0.8 + sin(phase * 2.0) * 0.2) * env
            (sample * Short.MAX_VALUE * 0.75).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthButton(): ShortArray {
        val dur = 0.05
        val n = (sampleRate * dur).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val p = i.toDouble() / n
            phase += 2.0 * PI * 640.0 / sampleRate
            val env = 1.0 - p
            (sin(phase) * env * Short.MAX_VALUE * 0.5).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
