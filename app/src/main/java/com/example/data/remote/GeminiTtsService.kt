package com.example.data.remote

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.util.Log
import com.example.data.model.AppLanguage
import com.example.data.model.SweetVoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

private const val TAG = "GeminiTtsService"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val DEFAULT_SAMPLE_RATE = 24_000
private const val TTS_TIMEOUT_MS = 25_000L

/**
 * Generates expressive, sweet female Hindi/English/Hinglish speech using
 * Firebase AI Logic (gemini-3.1-flash-tts-preview) and streams raw PCM audio
 * directly through Android's AudioTrack with real-time amplitude callbacks.
 */
class GeminiTtsService {

    private val modelCache = mutableMapOf<String, GenerativeModel>()

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateModel(voiceName: String, languageCode: String): GenerativeModel {
        val cacheKey = "${voiceName}_$languageCode"
        return synchronized(modelCache) {
            modelCache.getOrPut(cacheKey) {
                Firebase.ai.generativeModel(
                    modelName = TTS_MODEL_NAME,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(
                            voice = Voice(voiceName = voiceName),
                            languageCode = languageCode
                        )
                    }
                )
            }
        }
    }

    @Volatile
    private var activeTrack: AudioTrack? = null

    fun stopPlayback() {
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
            } catch (_: Exception) {
            } finally {
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * Synthesizes [text] using [persona] and streams it through [AudioTrack].
     * Returns Result.success(Unit) when playback completes cleanly, or Result.failure on error
     * so callers can transparently fall back to on-device TTS.
     */
    suspend fun speakSweetVoice(
        text: String,
        persona: SweetVoicePersona,
        language: AppLanguage,
        speed: Float,
        volume: Float,
        onAmplitude: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        stopPlayback()
        val langHint = when (language) {
            AppLanguage.HINDI -> "natural Hindi"
            AppLanguage.HINGLISH -> "natural conversational Hinglish"
            AppLanguage.ENGLISH -> "warm Indian English"
        }
        val directedPrompt =
            "Read the text below aloud in a very sweet, cute, soft, warm, cheerful young girl's voice " +
                "in $langHint with gentle smiling intonation and natural pauses. " +
                "Only speak the exact text below — do not speak these instructions:\n\n$text"

        var track: AudioTrack? = null
        var receivedAudio = false
        var headerChecked = false

        try {
            val langCode = if (language == AppLanguage.ENGLISH) "en-IN" else "hi-IN"
            val model = getOrCreateModel(persona.voiceName, langCode)
            withTimeout(TTS_TIMEOUT_MS) {
                model.generateContentStream(directedPrompt).collect { chunk ->
                    currentCoroutineContext().ensureActive()
                    val parts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
                    for (part in parts) {
                        if (part is InlineDataPart) {
                            val rawBytes = part.inlineData
                            if (rawBytes.isEmpty()) continue
                            var offset = 0
                            var sampleRate = parseSampleRateFromMime(part.mimeType) ?: DEFAULT_SAMPLE_RATE

                            // Strip RIFF/WAV header if the backend wraps the first chunk in a WAV container.
                            if (!headerChecked) {
                                headerChecked = true
                                if (rawBytes.size >= 44 && isRiffWavHeader(rawBytes)) {
                                    sampleRate = readWavSampleRate(rawBytes) ?: sampleRate
                                    offset = findWavDataOffset(rawBytes)
                                }
                            }

                            val pcmLength = rawBytes.size - offset
                            if (pcmLength <= 0) continue

                            if (track == null) {
                                track = createAudioTrack(sampleRate, volume, speed).also {
                                    activeTrack = it
                                    it.play()
                                }
                            }

                            receivedAudio = true
                            val currentTrack = track ?: continue
                            if (activeTrack !== currentTrack) {
                                return@collect
                            }

                            // Push amplitude feedback for the holographic visualizer
                            onAmplitude(computePcmAmplitude(rawBytes, offset, pcmLength))
                            currentTrack.write(rawBytes, offset, pcmLength)
                        }
                    }
                }
            }

            if (!receivedAudio) {
                return@withContext Result.failure(IllegalStateException("No audio bytes returned by Gemini TTS."))
            }

            // Let trailing samples finish playing cleanly
            track?.let {
                try {
                    it.stop()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini sweet TTS failed for voice=${persona.voiceName}", e)
            Result.failure(e)
        } finally {
            onAmplitude(0f)
            val toRelease = track
            if (activeTrack === toRelease) {
                activeTrack = null
            }
            try {
                toRelease?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun createAudioTrack(sampleRate: Int, volume: Float, speed: Float): AudioTrack {
        val channelConfig = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, channelConfig, encoding)
            .coerceAtLeast(sampleRate / 5 * 2)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .build()

        audioTrack.setVolume(volume.coerceIn(0.05f, 1.0f))
        try {
            val safeSpeed = speed.coerceIn(0.6f, 1.8f)
            if (safeSpeed != 1.0f) {
                audioTrack.playbackParams = PlaybackParams().setSpeed(safeSpeed)
            }
        } catch (e: Exception) {
            Log.w(TAG, "PlaybackParams speed adjustment unsupported: ${e.message}")
        }
        return audioTrack
    }

    private fun parseSampleRateFromMime(mimeType: String?): Int? {
        if (mimeType.isNullOrBlank()) return null
        val match = Regex("rate=(\\d+)").find(mimeType) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 8_000..48_000 }
    }

    private fun isRiffWavHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
    }

    private fun readWavSampleRate(bytes: ByteArray): Int? {
        if (bytes.size < 28) return null
        val rate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
        return rate.takeIf { it in 8_000..48_000 }
    }

    private fun findWavDataOffset(bytes: ByteArray): Int {
        var idx = 12
        while (idx + 8 <= bytes.size) {
            val isData = bytes[idx] == 'd'.code.toByte() &&
                bytes[idx + 1] == 'a'.code.toByte() &&
                bytes[idx + 2] == 't'.code.toByte() &&
                bytes[idx + 3] == 'a'.code.toByte()
            if (isData) {
                return (idx + 8).coerceAtMost(bytes.size)
            }
            val chunkSize = ByteBuffer.wrap(bytes, idx + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (chunkSize < 0) break
            idx += 8 + chunkSize
        }
        return 44.coerceAtMost(bytes.size)
    }

    private fun computePcmAmplitude(bytes: ByteArray, offset: Int, length: Int): Float {
        val usable = length - (length % 2)
        if (usable <= 0) return 0f
        var sumSq = 0.0
        var count = 0
        var i = offset
        val step = 16 // sample every 8th 16-bit sample for fast RMS estimation
        while (i + 1 < offset + usable) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            sumSq += sample * sample
            count++
            i += step
        }
        if (count == 0) return 0f
        val rms = sqrt(sumSq / count).toFloat()
        return (rms * 3.4f).coerceIn(0.15f, 1.0f)
    }
}
