package com.example.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.model.AmbientSoundscape
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset ambient soundscape synthesizer using AudioTrack.
 * Requires no extra Android permissions or bundled audio files.
 */
class AmbientSoundPlayer {
    @Volatile
    private var running = false

    @Volatile
    private var currentVolume = 0.25f

    private var activeSoundscape: AmbientSoundscape = AmbientSoundscape.OFF
    private var workerThread: Thread? = null

    fun update(soundscape: AmbientSoundscape, volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        if (soundscape == activeSoundscape && running) return
        if (soundscape == AmbientSoundscape.OFF || currentVolume <= 0.01f) {
            stop()
            activeSoundscape = soundscape
            return
        }
        stop()
        activeSoundscape = soundscape
        startLoop(soundscape)
    }

    private fun startLoop(soundscape: AmbientSoundscape) {
        running = true
        workerThread = Thread({
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()
            }.getOrNull() ?: return@Thread

            try {
                track.play()
                val samples = ShortArray(1024)
                val rng = Random(soundscape.ordinal * 313 + 7)
                var lp1 = 0.0
                var lp2 = 0.0
                var crackleEnv = 0.0
                var dripEnv = 0.0
                var t = 0L

                while (running) {
                    val vol = currentVolume * 0.35f
                    for (i in samples.indices) {
                        val timeSec = t.toDouble() / sampleRate.toDouble()
                        val white = rng.nextDouble(-1.0, 1.0)
                        val rawSample = when (soundscape) {
                            AmbientSoundscape.RAIN -> {
                                lp1 = 0.82 * lp1 + 0.18 * white
                                lp2 = 0.65 * lp2 + 0.35 * (white - lp1)
                                val swell = 0.78 + 0.22 * sin(2.0 * PI * 0.11 * timeSec)
                                (lp1 * 0.65 + lp2 * 0.35) * swell
                            }
                            AmbientSoundscape.TAVERN -> {
                                lp1 = 0.96 * lp1 + 0.04 * white
                                if (rng.nextInt(14000) == 0) crackleEnv = 0.9
                                crackleEnv *= 0.992
                                val crackle = white * crackleEnv * 0.65
                                val hearth = lp1 * 1.45
                                val warmth = 0.08 * sin(2.0 * PI * 98.0 * timeSec) +
                                    0.05 * sin(2.0 * PI * 146.8 * timeSec)
                                (hearth + crackle + warmth) * 0.75
                            }
                            AmbientSoundscape.FOREST -> {
                                val breeze = 0.45 + 0.55 * (0.5 + 0.5 * sin(2.0 * PI * 0.07 * timeSec))
                                lp1 = 0.93 * lp1 + 0.07 * white
                                lp2 = 0.97 * lp2 + 0.03 * lp1
                                val rustle = (lp1 - lp2) * 1.2 * breeze
                                val softWind = lp2 * 0.95
                                (rustle + softWind) * 0.85
                            }
                            AmbientSoundscape.DUNGEON -> {
                                lp1 = 0.975 * lp1 + 0.025 * white
                                val drone = 0.18 * sin(2.0 * PI * 55.0 * timeSec) +
                                    0.12 * sin(2.0 * PI * 82.4 * timeSec)
                                if (rng.nextInt(48000) == 0) dripEnv = 0.65
                                dripEnv *= 0.9985
                                val drip = dripEnv * sin(2.0 * PI * (620.0 + dripEnv * 240.0) * timeSec) * 0.32
                                (lp1 * 1.2 + drone + drip) * 0.75
                            }
                            AmbientSoundscape.OFF -> 0.0
                        }
                        val scaled = (rawSample * vol * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        samples[i] = scaled.toShort()
                        t++
                    }
                    track.write(samples, 0, samples.size)
                }
            } catch (_: Exception) {
                // Ignore AudioTrack write errors on teardown
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }, "KadimZar-Ambient").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        workerThread?.let { thread ->
            runCatching { thread.join(250) }
        }
        workerThread = null
        activeSoundscape = AmbientSoundscape.OFF
    }

    fun release() {
        stop()
    }
}
