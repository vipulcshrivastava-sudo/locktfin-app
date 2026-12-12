package com.vipul.locktfin.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.vipul.locktfin.data.AmbientSoundMode
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 100% copyright-free offline PCM synthesizer using Android AudioTrack.
 * Generates 10 distinct procedural brown-noise & ambient soundscapes with zero external audio files.
 */
class AmbientNoiseEngine {

    @Volatile
    private var isRunning = false

    @Volatile
    private var currentMode: AmbientSoundMode = AmbientSoundMode.OFF

    @Volatile
    private var volume: Float = 0.65f

    private var audioThread: Thread? = null

    fun configure(mode: AmbientSoundMode, volumeLevel: Float) {
        volume = volumeLevel.coerceIn(0f, 1f)
        if (mode == AmbientSoundMode.OFF) {
            stop()
            currentMode = AmbientSoundMode.OFF
            return
        }
        val needsStart = !isRunning
        currentMode = mode
        if (needsStart) {
            start()
        }
    }

    @Synchronized
    fun start() {
        if (isRunning || currentMode == AmbientSoundMode.OFF) return
        isRunning = true

        audioThread = Thread {
            val sampleRate = 44_100
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val bufferSamples = minBufferBytes / 2
            val pcmBuffer = ShortArray(bufferSamples)

            val audioTrack = AudioTrack.Builder()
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
                .setBufferSizeInBytes(minBufferBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            try {
                audioTrack.play()
                val rng = Random(System.nanoTime())

                // Brown & lowpass filter state
                var brownOut = 0f
                var lowSmooth = 0f
                var dcPrevIn = 0f
                var dcPrevOut = 0f

                // 7-pole pink noise filter state
                var b0 = 0f
                var b1 = 0f
                var b2 = 0f
                var b3 = 0f
                var b4 = 0f
                var b5 = 0f
                var b6 = 0f

                // Stochastic droplet & night pulse state
                var dropEnv = 0f
                var dropPhase = 0f
                var dropFreq = 1800f
                var lfoPhase = 0.0
                var humPhase = 0.0
                var fadeEnvelope = 0f

                while (isRunning) {
                    val mode = currentMode
                    val targetGain = if (mode == AmbientSoundMode.OFF) 0f else volume

                    for (i in 0 until bufferSamples) {
                        fadeEnvelope += (targetGain - fadeEnvelope) * 0.0008f
                        val white = rng.nextFloat() * 2f - 1f

                        // Shared pink calculation for layered profiles
                        b0 = 0.99886f * b0 + white * 0.0555179f
                        b1 = 0.99332f * b1 + white * 0.0750759f
                        b2 = 0.96900f * b2 + white * 0.1538520f
                        b3 = 0.86650f * b3 + white * 0.3104856f
                        b4 = 0.55000f * b4 + white * 0.5329522f
                        b5 = -0.7616f * b5 - white * 0.0168980f
                        val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f) * 0.055f
                        b6 = white * 0.115926f

                        val sample = when (mode) {
                            AmbientSoundMode.DEEP_BROWN -> {
                                brownOut = (brownOut + 0.016f * white) / 1.016f
                                val hp = brownOut - dcPrevIn + 0.997f * dcPrevOut
                                dcPrevIn = brownOut
                                dcPrevOut = hp
                                lowSmooth = lowSmooth * 0.88f + hp * 0.12f
                                tanh((lowSmooth * 4.4f).toDouble()).toFloat() * 0.58f
                            }

                            AmbientSoundMode.SOFT_BROWN -> {
                                brownOut = (brownOut + 0.025f * white) / 1.025f
                                val hp = brownOut - dcPrevIn + 0.996f * dcPrevOut
                                dcPrevIn = brownOut
                                dcPrevOut = hp
                                tanh((hp * 3.4f).toDouble()).toFloat() * 0.54f
                            }

                            AmbientSoundMode.CABIN_HEARTH -> {
                                brownOut = (brownOut + 0.019f * white) / 1.019f
                                val hp = brownOut - dcPrevIn + 0.996f * dcPrevOut
                                dcPrevIn = brownOut
                                dcPrevOut = hp
                                // Gentle ember crackle pop
                                if (dropEnv < 0.002f && rng.nextFloat() < 0.00022f) {
                                    dropEnv = 0.08f + rng.nextFloat() * 0.10f
                                    dropFreq = 2600f + rng.nextFloat() * 1400f
                                    dropPhase = 0f
                                }
                                val crackle = if (dropEnv > 0.001f) {
                                    dropPhase += (2.0 * PI * dropFreq / sampleRate).toFloat()
                                    val c = sin(dropPhase.toDouble()).toFloat() * dropEnv
                                    dropEnv *= 0.991f
                                    c
                                } else 0f
                                tanh(((hp * 3.2f) + crackle * 0.4f).toDouble()).toFloat() * 0.56f
                            }

                            AmbientSoundMode.STEADY_RAIN -> {
                                brownOut = brownOut * 0.72f + pink * 0.28f
                                if (dropEnv < 0.002f && rng.nextFloat() < 0.00045f) {
                                    dropEnv = 0.12f + rng.nextFloat() * 0.14f
                                    dropFreq = 950f + rng.nextFloat() * 2100f
                                    dropPhase = 0f
                                }
                                val droplet = if (dropEnv > 0.001f) {
                                    dropPhase += (2.0 * PI * dropFreq / sampleRate).toFloat()
                                    val d = sin(dropPhase.toDouble()).toFloat() * dropEnv
                                    dropEnv *= 0.9965f
                                    d
                                } else 0f
                                tanh(((brownOut * 1.4f) + droplet * 0.65f).toDouble()).toFloat() * 0.58f
                            }

                            AmbientSoundMode.MONSOON -> {
                                brownOut = (brownOut + 0.03f * white) / 1.03f
                                val wash = brownOut * 0.55f + pink * 0.45f
                                if (dropEnv < 0.004f && rng.nextFloat() < 0.0012f) {
                                    dropEnv = 0.14f + rng.nextFloat() * 0.16f
                                    dropFreq = 700f + rng.nextFloat() * 2400f
                                    dropPhase = 0f
                                }
                                val drop = if (dropEnv > 0.001f) {
                                    dropPhase += (2.0 * PI * dropFreq / sampleRate).toFloat()
                                    val d = sin(dropPhase.toDouble()).toFloat() * dropEnv
                                    dropEnv *= 0.994f
                                    d
                                } else 0f
                                tanh(((wash * 1.9f) + drop * 0.7f).toDouble()).toFloat() * 0.62f
                            }

                            AmbientSoundMode.OCEAN_SURF -> {
                                brownOut = (brownOut + 0.022f * white) / 1.022f
                                lfoPhase += (2.0 * PI * 0.11 / sampleRate)
                                val swell = (0.45 + 0.55 * (0.5 + 0.5 * sin(lfoPhase))).toFloat()
                                val surf = (brownOut * 1.8f + pink * 0.45f) * swell
                                tanh(surf.toDouble()).toFloat() * 0.6f
                            }

                            AmbientSoundMode.FOREST_WIND -> {
                                brownOut = (brownOut + 0.02f * white) / 1.02f
                                lfoPhase += (2.0 * PI * 0.18 / sampleRate)
                                val gust = (0.35 + 0.65 * (0.5 + 0.5 * sin(lfoPhase))).toFloat()
                                lowSmooth = lowSmooth * (0.94f - 0.12f * gust) + pink * (0.06f + 0.12f * gust)
                                tanh(((brownOut * 1.6f) + lowSmooth * 2.2f * gust).toDouble()).toFloat() * 0.56f
                            }

                            AmbientSoundMode.WATERFALL -> {
                                brownOut = (brownOut + 0.035f * white) / 1.035f
                                lowSmooth = lowSmooth * 0.62f + (pink * 0.7f + brownOut * 0.9f) * 0.38f
                                tanh((lowSmooth * 1.8f).toDouble()).toFloat() * 0.6f
                            }

                            AmbientSoundMode.NIGHT_AMBIENCE -> {
                                brownOut = (brownOut + 0.015f * white) / 1.015f
                                lfoPhase += (2.0 * PI * 0.7 / sampleRate)
                                humPhase += (2.0 * PI * 3200.0 / sampleRate)
                                val chirpGate = (sin(lfoPhase).coerceAtLeast(0.0)).toFloat()
                                val softCricket = sin(humPhase).toFloat() * chirpGate * 0.015f
                                tanh(((brownOut * 2.6f) + softCricket).toDouble()).toFloat() * 0.52f
                            }

                            AmbientSoundMode.LIBRARY_HUM -> {
                                brownOut = (brownOut + 0.014f * white) / 1.014f
                                humPhase += (2.0 * PI * 110.0 / sampleRate)
                                val roomHum = sin(humPhase).toFloat() * 0.025f
                                tanh(((brownOut * 2.2f) + roomHum).toDouble()).toFloat() * 0.45f
                            }

                            AmbientSoundMode.OFF -> 0f
                        }

                        val scaled = (sample * fadeEnvelope * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcmBuffer[i] = scaled.toShort()
                    }

                    audioTrack.write(pcmBuffer, 0, bufferSamples)
                }
            } catch (_: Throwable) {
                // Clean exit on release
            } finally {
                runCatching {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.release()
                }
            }
        }.apply {
            name = "LocktfinAmbientAudio"
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    @Synchronized
    fun stop() {
        isRunning = false
        audioThread?.interrupt()
        audioThread = null
    }
}
