package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Offline PCM audio synthesizer for CNG horn, lane shifts, near-miss chime,
 * gas refill ding, pothole bump, crash thud, and out-of-gas sputter.
 */
class GameAudio {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var hornJob: Job? = null
    private var engineJob: Job? = null
    private var engineTrack: AudioTrack? = null
    @Volatile
    private var engineTargetSpeedRatio: Float = 0f
    @Volatile
    private var engineActive: Boolean = false
    private val sampleRate = 22050

    private val hornSamples = buildDoubleCngHornSamples()
    private val clickSamples = buildToneSweep(0.075, 260.0, 440.0, 0.50)
    private val nearMissSamples = buildTwoNoteChime(587.3, 880.0, 0.24)
    private val refillSamples = buildArpeggioChime(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), 0.42)
    private val potholeSamples = buildNoiseBump(0.18, 125.0)
    private val crashSamples = buildCrashThud(0.45)
    private val outOfGasSamples = buildToneSweep(0.55, 320.0, 95.0, 0.65)

    @Volatile
    var isEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) stopEngine()
        }

    fun updateEngine(active: Boolean, speedRatio: Float) {
        engineTargetSpeedRatio = speedRatio.coerceIn(0f, 1.5f)
        if (!active || !isEnabled) {
            stopEngine()
            return
        }
        if (engineActive) return
        engineActive = true
        engineJob = scope.launch { runTwoStrokeEngineLoop() }
    }

    fun stopEngine() {
        engineActive = false
        engineJob?.cancel()
        engineJob = null
        try {
            engineTrack?.stop()
            engineTrack?.release()
        } catch (_: Throwable) {
        }
        engineTrack = null
    }

    private fun runTwoStrokeEngineLoop() {
        val chunkSamples = 1024
        val buf = ShortArray(chunkSamples)
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes((chunkSamples * 4).coerceAtLeast(minBuf))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            engineActive = false
            return
        }
        engineTrack = track
        try {
            track.setVolume(0.20f)
            track.play()
            var phase = 0.0
            var lfoPhase = 0.0
            while (engineActive && isEnabled) {
                val sr = engineTargetSpeedRatio.toDouble()
                val baseFreq = 38.0 + sr * 56.0
                val chugRate = 11.0 + sr * 18.0
                for (i in 0 until chunkSamples) {
                    phase += 2.0 * PI * baseFreq / sampleRate
                    lfoPhase += 2.0 * PI * chugRate / sampleRate
                    val pulse = 0.45 + 0.55 * (sin(lfoPhase) * 0.5 + 0.5)
                    val tone = sin(phase) * 0.65 + sin(phase * 2.0) * 0.25 + sin(phase * 3.0) * 0.12
                    buf[i] = ((tone * pulse * 0.55).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                }
                track.write(buf, 0, chunkSamples)
            }
        } catch (_: Throwable) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
            if (engineTrack === track) engineTrack = null
            engineActive = false
        }
    }

    fun playHorn() {
        if (!isEnabled) return
        hornJob?.cancel()
        hornJob = scope.launch { playPcmBuffer(hornSamples, 0.72f) }
    }

    fun playLaneShift() = launchPlay(clickSamples, 0.35f)
    fun playNearMiss() = launchPlay(nearMissSamples, 0.58f)
    fun playGasRefill() = launchPlay(refillSamples, 0.68f)
    fun playPotholeBump() = launchPlay(potholeSamples, 0.65f)
    fun playCrash() = launchPlay(crashSamples, 0.85f)
    fun playOutOfGas() = launchPlay(outOfGasSamples, 0.72f)

    private fun launchPlay(buffer: ShortArray, volume: Float) {
        if (!isEnabled) return
        scope.launch { playPcmBuffer(buffer, volume) }
    }

    fun release() {
        stopEngine()
        hornJob?.cancel()
        scope.cancel()
    }

    private fun playPcmBuffer(samples: ShortArray, volume: Float) {
        val byteSize = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(byteSize.coerceAtLeast(minBuf))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Throwable) {
            return
        }
        try {
            track.write(samples, 0, samples.size)
            track.setVolume(volume)
            track.play()
            Thread.sleep((samples.size * 1000L) / sampleRate + 60L)
        } catch (_: Throwable) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun buildDoubleCngHornSamples(): ShortArray {
        val total = (sampleRate * 0.42).toInt()
        val data = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val env = when {
                t in 0.0..0.14 -> envelope(t, 0.14)
                t in 0.21..0.39 -> envelope(t - 0.21, 0.18)
                else -> 0.0
            }
            if (env > 0.0) {
                val mixed = (
                    sin(2.0 * PI * 485.0 * t) * 0.48 +
                        sin(2.0 * PI * 612.0 * t) * 0.38 +
                        sin(2.0 * PI * 970.0 * t) * 0.30 +
                        sin(2.0 * PI * 1224.0 * t) * 0.16
                    ) * env * 0.72
                data[i] = (mixed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return data
    }

    private fun buildToneSweep(duration: Double, fStart: Double, fEnd: Double, gain: Double): ShortArray {
        val total = (sampleRate * duration).toInt()
        val data = ShortArray(total)
        var phase = 0.0
        for (i in 0 until total) {
            val p = i.toDouble() / total
            val freq = fStart + (fEnd - fStart) * p
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - p) * (1.0 - p * 0.5)
            data[i] = ((sin(phase) * env * gain).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return data
    }

    private fun buildTwoNoteChime(f1: Double, f2: Double, duration: Double): ShortArray {
        val total = (sampleRate * duration).toInt()
        val data = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val half = duration * 0.45
            val freq = if (t < half) f1 else f2
            val env = (1.0 - (t / duration)).coerceAtLeast(0.0)
            val s = (sin(2.0 * PI * freq * t) + 0.3 * sin(4.0 * PI * freq * t)) * env * 0.55
            data[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return data
    }

    private fun buildArpeggioChime(notes: DoubleArray, duration: Double): ShortArray {
        val total = (sampleRate * duration).toInt()
        val data = ShortArray(total)
        val slice = duration / notes.size
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            val idx = (t / slice).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * slice
            val env = (1.0 - localT / slice).coerceIn(0.0, 1.0)
            val s = sin(2.0 * PI * notes[idx] * t) * env * 0.65
            data[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return data
    }

    private fun buildNoiseBump(duration: Double, baseFreq: Double): ShortArray {
        val total = (sampleRate * duration).toInt()
        val data = ShortArray(total)
        var seed = 1337
        for (i in 0 until total) {
            val p = i.toDouble() / total
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val noise = (seed.toDouble() / 0x7fffffff) * 2.0 - 1.0
            val thump = sin(2.0 * PI * baseFreq * (1.0 - p * 0.5) * (i.toDouble() / sampleRate))
            val env = (1.0 - p) * (1.0 - p)
            val s = (thump * 0.65 + noise * 0.35) * env * 0.78
            data[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return data
    }

    private fun buildCrashThud(duration: Double): ShortArray {
        val total = (sampleRate * duration).toInt()
        val data = ShortArray(total)
        var seed = 918273
        for (i in 0 until total) {
            val p = i.toDouble() / total
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val noise = (seed.toDouble() / 0x7fffffff) * 2.0 - 1.0
            val boom = sin(2.0 * PI * (95.0 - 55.0 * p) * (i.toDouble() / sampleRate))
            val env = (1.0 - p).let { it * it }
            val s = (boom * 0.55 + noise * 0.55) * env * 0.85
            data[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return data
    }

    private fun envelope(localT: Double, duration: Double): Double {
        val attack = 0.014
        val release = 0.025
        return when {
            localT < attack -> localT / attack
            localT > duration - release -> ((duration - localT) / release).coerceAtLeast(0.0)
            else -> 1.0
        }
    }
}
