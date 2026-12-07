package com.zonepulse.app.audio

import android.media.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure local PCM DSP processor for intelligible walkie-talkie style voice callouts.
 *
 * Operates exclusively on local PCM samples:
 * - Downmixes multi-channel PCM (8-bit, 16-bit, or 32-bit float) to mono
 * - Applies a speech-preserving band-pass (~300 Hz – 3,800 Hz) + gentle 2.4 kHz presence boost
 * - Applies gentle feed-forward compression and soft tanh saturation without adding static under speech
 * - Optionally frames speech with short original synthesized PTT open/close chirps
 */
internal object RadioAudioProcessor {

    private const val HIGH_PASS_HZ = 300.0
    private const val LOW_PASS_HZ = 3800.0
    private const val PRESENCE_HZ = 2400.0
    private const val PRESENCE_GAIN_DB = 3.0
    private const val PRESENCE_Q = 1.0
    private const val BUTTERWORTH_Q = 0.7071067811865476

    private const val COMP_THRESHOLD = 0.14
    private const val COMP_RATIO = 2.8
    private const val COMP_MAKEUP = 1.35
    private const val SATURATION_DRIVE = 1.25

    data class DecodedPcm(
        val sampleRateHz: Int,
        val monoSamples: FloatArray,
    )

    fun decodeRawPcmToMono(
        bytes: ByteArray,
        sampleRateHz: Int,
        audioFormat: Int,
        channelCount: Int,
    ): DecodedPcm? {
        if (bytes.isEmpty() || sampleRateHz < 8000 || channelCount !in 1..8) return null
        val mono = when (audioFormat) {
            AudioFormat.ENCODING_PCM_16BIT -> decodePcm16(bytes, channelCount)
            AudioFormat.ENCODING_PCM_8BIT -> decodePcm8(bytes, channelCount)
            AudioFormat.ENCODING_PCM_FLOAT -> decodePcmFloat(bytes, channelCount)
            else -> return null
        }
        if (mono.isEmpty()) return null
        return DecodedPcm(sampleRateHz = sampleRateHz, monoSamples = mono)
    }

    fun parseWavToMono(wavBytes: ByteArray): DecodedPcm? {
        if (wavBytes.size < 44) return null
        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)

        // Check RIFF / WAVE header
        if (buf.getInt(0) != FOURCC_RIFF || buf.getInt(8) != FOURCC_WAVE) return null

        var pos = 12
        var formatTag = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var fmtFound = false
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= wavBytes.size) {
            val chunkId = buf.getInt(pos)
            val rawChunkSize = buf.getInt(pos + 4).toLong() and 0xFFFFFFFFL
            val chunkDataStart = pos + 8
            if (chunkDataStart + rawChunkSize > wavBytes.size) break

            when (chunkId) {
                FOURCC_FMT -> {
                    if (rawChunkSize >= 16) {
                        formatTag = buf.getShort(chunkDataStart).toInt() and 0xFFFF
                        channels = buf.getShort(chunkDataStart + 2).toInt() and 0xFFFF
                        sampleRate = buf.getInt(chunkDataStart + 4)
                        bitsPerSample = buf.getShort(chunkDataStart + 14).toInt() and 0xFFFF

                        // WAVE_FORMAT_EXTENSIBLE (0xFFFE): read SubFormat first 2 bytes at offset 24
                        if (formatTag == 0xFFFE && rawChunkSize >= 40) {
                            formatTag = buf.getShort(chunkDataStart + 24).toInt() and 0xFFFF
                        }
                        fmtFound = true
                    }
                }
                FOURCC_DATA -> {
                    dataOffset = chunkDataStart
                    dataSize = rawChunkSize.toInt()
                    break
                }
            }

            // WAV chunks are word-aligned (padded to even byte boundary)
            val paddedSize = rawChunkSize + (rawChunkSize and 1L)
            val nextPos = chunkDataStart + paddedSize
            if (nextPos > Int.MAX_VALUE) break
            pos = nextPos.toInt()
        }

        if (!fmtFound || dataOffset < 0 || dataSize <= 0) return null
        if (sampleRate < 8000 || channels !in 1..8) return null

        val encoding = when {
            formatTag == 1 && bitsPerSample == 8 -> AudioFormat.ENCODING_PCM_8BIT
            formatTag == 1 && bitsPerSample == 16 -> AudioFormat.ENCODING_PCM_16BIT
            formatTag == 3 && bitsPerSample == 32 -> AudioFormat.ENCODING_PCM_FLOAT
            else -> return null
        }

        val pcmSlice = wavBytes.copyOfRange(dataOffset, dataOffset + dataSize)
        return decodeRawPcmToMono(
            bytes = pcmSlice,
            sampleRateHz = sampleRate,
            audioFormat = encoding,
            channelCount = channels,
        )
    }

    fun processToRadioPcm16(
        monoInput: FloatArray,
        sampleRateHz: Int,
        soundCues: Boolean,
        volume: Float,
    ): ShortArray {
        val clampedVolume = volume.coerceIn(0f, 1f)
        if (monoInput.isEmpty() || clampedVolume <= 0.001f) return ShortArray(0)

        val sr = sampleRateHz.toDouble().coerceAtLeast(8000.0)
        val highPass = Biquad.highPass(sr, HIGH_PASS_HZ, BUTTERWORTH_Q)
        val lowPass = Biquad.lowPass(sr, min(LOW_PASS_HZ, sr * 0.44), BUTTERWORTH_Q)
        val presence = if (sr > PRESENCE_HZ * 2.3) {
            Biquad.peaking(sr, PRESENCE_HZ, PRESENCE_GAIN_DB, PRESENCE_Q)
        } else {
            null
        }

        val attackCoeff = exp(-1.0 / (0.005 * sr))
        val releaseCoeff = exp(-1.0 / (0.075 * sr))
        val satNorm = tanh(SATURATION_DRIVE)
        var envelope = 0.0

        val processedSpeech = FloatArray(monoInput.size)
        for (i in monoInput.indices) {
            val raw = monoInput[i].toDouble()
            if (!raw.isFinite()) {
                processedSpeech[i] = 0f
                continue
            }

            var x = highPass.process(raw)
            x = lowPass.process(x)
            if (presence != null) {
                x = presence.process(x)
            }

            val absX = abs(x)
            envelope = if (absX > envelope) {
                attackCoeff * envelope + (1.0 - attackCoeff) * absX
            } else {
                releaseCoeff * envelope + (1.0 - releaseCoeff) * absX
            }

            val gain = if (envelope > COMP_THRESHOLD) {
                val over = envelope / COMP_THRESHOLD
                val targetEnv = COMP_THRESHOLD * over.pow(1.0 / COMP_RATIO)
                (targetEnv / envelope) * COMP_MAKEUP
            } else {
                COMP_MAKEUP
            }

            val compressed = x * gain
            val saturated = tanh(compressed * SATURATION_DRIVE) / satNorm
            processedSpeech[i] = if (saturated.isFinite()) saturated.toFloat() else 0f
        }

        applyBoundaryFade(processedSpeech, sampleRateHz, fadeMs = 5)

        val openChirp = if (soundCues) synthesizePttOpen(sampleRateHz) else FloatArray(0)
        val closeChirp = if (soundCues) synthesizePttClose(sampleRateHz) else FloatArray(0)

        val totalSize = openChirp.size + processedSpeech.size + closeChirp.size
        val output = ShortArray(totalSize)

        var cursor = 0
        for (s in openChirp) {
            output[cursor++] = floatToPcm16(s * clampedVolume)
        }
        for (s in processedSpeech) {
            output[cursor++] = floatToPcm16(s * clampedVolume)
        }
        for (s in closeChirp) {
            output[cursor++] = floatToPcm16(s * clampedVolume)
        }
        return output
    }

    fun synthesizePttCuePcm16(
        isOpen: Boolean,
        sampleRateHz: Int,
        volume: Float,
    ): ShortArray {
        val clampedVolume = volume.coerceIn(0f, 1f)
        if (clampedVolume <= 0.001f) return ShortArray(0)
        val samples = if (isOpen) synthesizePttOpen(sampleRateHz) else synthesizePttClose(sampleRateHz)
        return ShortArray(samples.size) { idx -> floatToPcm16(samples[idx] * clampedVolume) }
    }

    private fun synthesizePttOpen(sampleRateHz: Int): FloatArray {
        val sr = sampleRateHz.toDouble().coerceAtLeast(8000.0)
        val chirpSamples = ((sr * 0.016).roundToInt()).coerceAtLeast(1)
        val tickSamples = ((sr * 0.008).roundToInt()).coerceAtLeast(1)
        val padSamples = ((sr * 0.022).roundToInt()).coerceAtLeast(1)
        val out = FloatArray(chirpSamples + tickSamples + padSamples)

        var phase = 0.0
        for (i in 0 until chirpSamples) {
            val t = i.toDouble() / chirpSamples
            val freq = 1280.0 + (1760.0 - 1280.0) * t
            phase += (2.0 * PI * freq) / sr
            val env = 0.5 * (1.0 - cos(2.0 * PI * t))
            out[i] = (sin(phase) * env * 0.16).toFloat()
        }

        var tickPhase = 0.0
        for (i in 0 until tickSamples) {
            val t = i.toDouble() / tickSamples
            tickPhase += (2.0 * PI * 2250.0) / sr
            val env = exp(-4.5 * t) * sin(PI * t)
            out[chirpSamples + i] = (sin(tickPhase) * env * 0.09).toFloat()
        }

        return out
    }

    private fun synthesizePttClose(sampleRateHz: Int): FloatArray {
        val sr = sampleRateHz.toDouble().coerceAtLeast(8000.0)
        val leadSilence = ((sr * 0.015).roundToInt()).coerceAtLeast(1)
        val chirpSamples = ((sr * 0.026).roundToInt()).coerceAtLeast(1)
        val tailSilence = ((sr * 0.014).roundToInt()).coerceAtLeast(1)
        val out = FloatArray(leadSilence + chirpSamples + tailSilence)

        var phase = 0.0
        for (i in 0 until chirpSamples) {
            val t = i.toDouble() / chirpSamples
            val freq = 1540.0 - (1540.0 - 1060.0) * t
            phase += (2.0 * PI * freq) / sr
            val env = 0.5 * (1.0 - cos(2.0 * PI * t))
            out[leadSilence + i] = (sin(phase) * env * 0.13).toFloat()
        }

        return out
    }

    private fun applyBoundaryFade(samples: FloatArray, sampleRateHz: Int, fadeMs: Int) {
        val fadeCount = ((sampleRateHz * fadeMs) / 1000).coerceAtMost(samples.size / 2)
        if (fadeCount <= 1) return
        for (i in 0 until fadeCount) {
            val gain = i.toFloat() / fadeCount
            samples[i] *= gain
            samples[samples.size - 1 - i] *= gain
        }
    }

    private fun decodePcm16(bytes: ByteArray, channels: Int): FloatArray {
        val bytesPerFrame = 2 * channels
        val frameCount = bytes.size / bytesPerFrame
        if (frameCount <= 0) return FloatArray(0)

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val mono = FloatArray(frameCount)
        val invChannels = 1f / (channels * 32768f)

        for (frame in 0 until frameCount) {
            var sum = 0f
            val base = frame * bytesPerFrame
            for (ch in 0 until channels) {
                sum += buf.getShort(base + ch * 2).toFloat()
            }
            mono[frame] = sum * invChannels
        }
        return mono
    }

    private fun decodePcm8(bytes: ByteArray, channels: Int): FloatArray {
        val frameCount = bytes.size / channels
        if (frameCount <= 0) return FloatArray(0)

        val mono = FloatArray(frameCount)
        val invChannels = 1f / (channels * 128f)
        for (frame in 0 until frameCount) {
            var sum = 0f
            val base = frame * channels
            for (ch in 0 until channels) {
                val unsigned = (bytes[base + ch].toInt() and 0xFF) - 128
                sum += unsigned.toFloat()
            }
            mono[frame] = sum * invChannels
        }
        return mono
    }

    private fun decodePcmFloat(bytes: ByteArray, channels: Int): FloatArray {
        val bytesPerFrame = 4 * channels
        val frameCount = bytes.size / bytesPerFrame
        if (frameCount <= 0) return FloatArray(0)

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val mono = FloatArray(frameCount)
        val invChannels = 1f / channels

        for (frame in 0 until frameCount) {
            var sum = 0f
            val base = frame * bytesPerFrame
            for (ch in 0 until channels) {
                val s = buf.getFloat(base + ch * 4)
                sum += if (s.isFinite()) s else 0f
            }
            mono[frame] = sum * invChannels
        }
        return mono
    }

    private fun floatToPcm16(sample: Float): Short {
        val safe = if (sample.isFinite()) sample.coerceIn(-0.99f, 0.99f) else 0f
        return (safe * Short.MAX_VALUE).roundToInt().toShort()
    }

    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        companion object {
            fun highPass(sampleRate: Double, cutoffHz: Double, q: Double): Biquad {
                val fc = cutoffHz.coerceIn(20.0, sampleRate * 0.45)
                val w0 = 2.0 * PI * fc / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 + cosW0) * 0.5) / a0,
                    b1 = (-(1.0 + cosW0)) / a0,
                    b2 = ((1.0 + cosW0) * 0.5) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0,
                )
            }

            fun lowPass(sampleRate: Double, cutoffHz: Double, q: Double): Biquad {
                val fc = cutoffHz.coerceIn(20.0, sampleRate * 0.45)
                val w0 = 2.0 * PI * fc / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 - cosW0) * 0.5) / a0,
                    b1 = (1.0 - cosW0) / a0,
                    b2 = ((1.0 - cosW0) * 0.5) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0,
                )
            }

            fun peaking(sampleRate: Double, centerHz: Double, gainDb: Double, q: Double): Biquad {
                val fc = centerHz.coerceIn(20.0, sampleRate * 0.45)
                val w0 = 2.0 * PI * fc / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val aAmp = 10.0.pow(gainDb / 40.0)
                val a0 = 1.0 + alpha / aAmp
                return Biquad(
                    b0 = (1.0 + alpha * aAmp) / a0,
                    b1 = (-2.0 * cosW0) / a0,
                    b2 = (1.0 - alpha * aAmp) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha / aAmp) / a0,
                )
            }
        }
    }

    // Little-endian ASCII FourCC constants
    private const val FOURCC_RIFF = 0x46464952 // "RIFF"
    private const val FOURCC_WAVE = 0x45564157 // "WAVE"
    private const val FOURCC_FMT = 0x20746D66  // "fmt "
    private const val FOURCC_DATA = 0x61746164 // "data"
}
