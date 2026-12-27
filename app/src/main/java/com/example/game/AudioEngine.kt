package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural audio engine synthesizing city ambience and foley SFX
 * without relying on external audio files.
 */
class AudioEngine {
    private val sampleRate = 22050
    @Volatile private var running = false
    @Volatile private var masterVol = 0.8f
    @Volatile private var sfxVol = 0.85f
    @Volatile private var ambienceVol = 0.65f
    @Volatile private var nightFactor = 0.2f

    private var ambienceThread: Thread? = null
    private var ambienceTrack: AudioTrack? = null

    fun updateVolumes(master: Float, sfx: Float, ambience: Float) {
        masterVol = master.coerceIn(0f, 1f)
        sfxVol = sfx.coerceIn(0f, 1f)
        ambienceVol = ambience.coerceIn(0f, 1f)
    }

    fun setNightFactor(factor: Float) {
        nightFactor = factor.coerceIn(0f, 1f)
    }

    fun startAmbience() {
        if (running) return
        running = true
        ambienceThread = thread(start = true, isDaemon = true, name = "RyonsAmbience") {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: run {
                running = false
                return@thread
            }

            ambienceTrack = track
            val chunk = ShortArray(1024)
            val rng = Random(42)
            var lp1 = 0f
            var lp2 = 0f
            var phase = 0f
            var windPhase = 0f

            runCatching { track.play() }

            while (running) {
                val targetGain = masterVol * ambienceVol * (0.045f + (1f - nightFactor) * 0.03f)
                if (targetGain < 0.001f) {
                    chunk.fill(0)
                } else {
                    for (i in chunk.indices) {
                        val white = rng.nextFloat() * 2f - 1f
                        // Low-pass filtered city hum + gentle breeze
                        lp1 += 0.025f * (white - lp1)
                        lp2 += 0.008f * (lp1 - lp2)
                        phase += (2f * PI.toFloat() * 58f) / sampleRate
                        windPhase += (2f * PI.toFloat() * 0.17f) / sampleRate
                        val breeze = 0.65f + 0.35f * sin(windPhase)
                        val hum = sin(phase) * 0.18f + sin(phase * 1.498f) * 0.06f
                        val sample = (lp2 * 2.2f * breeze + hum * 0.25f) * targetGain
                        chunk[i] = (sample.coerceIn(-0.85f, 0.85f) * Short.MAX_VALUE).toInt().toShort()
                    }
                }
                val written = runCatching { track.write(chunk, 0, chunk.size) }.getOrDefault(-1)
                if (written < 0) break
            }

            runCatching {
                track.stop()
                track.release()
            }
            ambienceTrack = null
        }
    }

    fun stopAmbience() {
        running = false
        ambienceThread?.interrupt()
        ambienceThread = null
    }

    fun playFootstep(isSprint: Boolean) {
        val gain = masterVol * sfxVol * if (isSprint) 0.22f else 0.13f
        if (gain < 0.005f) return
        playBuffer(durationMs = 55) { t, rng ->
            val env = exp(-t * 58f)
            val noise = (rng.nextFloat() * 2f - 1f) * 0.7f
            val thud = sin(2f * PI.toFloat() * (if (isSprint) 115f else 92f) * t) * 0.6f
            (noise * 0.45f + thud) * env * gain
        }
    }

    fun playJump() {
        val gain = masterVol * sfxVol * 0.22f
        if (gain < 0.005f) return
        playBuffer(durationMs = 110) { t, _ ->
            val env = exp(-t * 20f)
            val freq = 140f + t * 520f
            sin(2f * PI.toFloat() * freq * t) * env * gain
        }
    }

    fun playLand() {
        val gain = masterVol * sfxVol * 0.26f
        if (gain < 0.005f) return
        playBuffer(durationMs = 120) { t, rng ->
            val env = exp(-t * 28f)
            val thud = sin(2f * PI.toFloat() * 68f * t)
            val grit = (rng.nextFloat() * 2f - 1f) * 0.35f
            (thud + grit) * env * gain
        }
    }

    fun playUiClick() {
        val gain = masterVol * sfxVol * 0.16f
        if (gain < 0.005f) return
        playBuffer(durationMs = 45) { t, _ ->
            val env = exp(-t * 85f)
            sin(2f * PI.toFloat() * 680f * t) * env * gain
        }
    }

    fun playInteract() {
        val gain = masterVol * sfxVol * 0.24f
        if (gain < 0.005f) return
        playBuffer(durationMs = 260) { t, _ ->
            val env1 = exp(-t * 14f)
            val env2 = if (t > 0.07f) exp(-(t - 0.07f) * 12f) else 0f
            val n1 = sin(2f * PI.toFloat() * 523.25f * t) * env1
            val n2 = sin(2f * PI.toFloat() * 659.25f * t) * env2
            (n1 + n2) * 0.5f * gain
        }
    }

    fun playDiscovery() {
        val gain = masterVol * sfxVol * 0.24f
        if (gain < 0.005f) return
        playBuffer(durationMs = 520) { t, _ ->
            val c1 = sin(2f * PI.toFloat() * 440f * t) * exp(-t * 5.0f)
            val c2 = if (t > 0.09f) sin(2f * PI.toFloat() * 554.37f * t) * exp(-(t - 0.09f) * 4.6f) else 0f
            val c3 = if (t > 0.18f) sin(2f * PI.toFloat() * 659.25f * t) * exp(-(t - 0.18f) * 4.2f) else 0f
            (c1 + c2 + c3) * 0.36f * gain
        }
    }

    fun playHorn() {
        val gain = masterVol * sfxVol * 0.24f
        if (gain < 0.005f) return
        playBuffer(durationMs = 280) { t, _ ->
            val env = if (t < 0.02f) t / 0.02f else if (t > 0.22f) (0.28f - t) / 0.06f else 1f
            val tone = sin(2f * PI.toFloat() * 415f * t) * 0.6f + sin(2f * PI.toFloat() * 520f * t) * 0.45f
            tone * env.coerceIn(0f, 1f) * gain
        }
    }

    fun playCash() {
        val gain = masterVol * sfxVol * 0.24f
        if (gain < 0.005f) return
        playBuffer(durationMs = 240) { t, _ ->
            val e1 = exp(-t * 22f)
            val e2 = if (t > 0.06f) exp(-(t - 0.06f) * 16f) else 0f
            (sin(2f * PI.toFloat() * 987.7f * t) * e1 + sin(2f * PI.toFloat() * 1318.5f * t) * e2) * 0.45f * gain
        }
    }

    fun playGunshot(heavy: Boolean = false) {
        val gain = masterVol * sfxVol * if (heavy) 0.42f else 0.30f
        if (gain < 0.005f) return
        val dur = if (heavy) 210 else 130
        playBuffer(durationMs = dur) { t, rng ->
            val crack = (rng.nextFloat() * 2f - 1f) * exp(-t * (if (heavy) 18f else 34f))
            val punch = sin(2f * PI.toFloat() * (if (heavy) 82f else 135f) * t) * exp(-t * (if (heavy) 16f else 28f))
            (crack * 0.78f + punch * 0.55f) * gain
        }
    }

    fun playReload() {
        val gain = masterVol * sfxVol * 0.22f
        if (gain < 0.005f) return
        playBuffer(durationMs = 280) { t, rng ->
            val c1 = if (t < 0.08f) ((rng.nextFloat() * 2f - 1f) * 0.4f + sin(2f * PI.toFloat() * 760f * t) * 0.4f) * exp(-t * 48f) else 0f
            val c2 = if (t > 0.16f) ((rng.nextFloat() * 2f - 1f) * 0.4f + sin(2f * PI.toFloat() * 980f * t) * 0.5f) * exp(-(t - 0.16f) * 52f) else 0f
            (c1 + c2) * gain
        }
    }

    private fun playBuffer(durationMs: Int, sampleGen: (t: Float, rng: Random) -> Float) {
        thread(start = true, isDaemon = true, name = "RyonsSfx") {
            val count = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(count)
            val rng = Random(System.nanoTime())
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                pcm[i] = (sampleGen(t, rng).coerceIn(-0.9f, 0.9f) * Short.MAX_VALUE).toInt().toShort()
            }
            val track = runCatching {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@thread

            runCatching {
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationMs + 40).toLong())
                track.stop()
                track.release()
            }
        }
    }
}
