package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiModule
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageUi
import com.example.data.model.MemoryEntry
import com.example.data.model.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val HINGLISH_MARKERS = setOf(
    "kya", "hai", "hain", "mujhe", "mujhko", "batao", "bataiye", "kaise", "kaisa", "kaisi",
    "aaj", "kal", "mera", "meri", "mere", "karo", "kijiye", "likh", "likhkar", "samjhao",
    "chahiye", "nahi", "haan", "namaste", "shukriya", "dhanyavad", "please", "hindi", "hinglish",
    "tarikh", "samay", "khabar", "mausam", "kahani", "banao", "kholo", "bhejo"
)

class GeminiAiService {

    /**
     * Detects whether the user's message is primarily Hindi (Devanagari), Hinglish (Roman Hindi),
     * or English, while respecting the user's preferred [AppLanguage] when ambiguous.
     */
    fun detectLanguageContext(prompt: String, preferred: AppLanguage): AppLanguage {
        val hasDevanagari = prompt.any { ch -> ch in '\u0900'..'\u097F' }
        if (hasDevanagari) return AppLanguage.HINDI

        val words = prompt
            .lowercase()
            .split(Regex("[^a-z]+"))
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return preferred

        val hinglishHits = words.count { it in HINGLISH_MARKERS }
        return when {
            hinglishHits >= 2 -> AppLanguage.HINGLISH
            hinglishHits == 1 && preferred != AppLanguage.ENGLISH -> AppLanguage.HINGLISH
            else -> preferred
        }
    }

    private fun buildSystemInstruction(
        language: AppLanguage,
        detectedContext: AppLanguage,
        module: AiModule,
        memories: List<MemoryEntry>,
        memoryEnabled: Boolean
    ): Content {
        val effectiveLanguage = if (detectedContext == AppLanguage.HINDI || detectedContext == AppLanguage.HINGLISH) {
            detectedContext
        } else {
            language
        }

        val langDirective = when (effectiveLanguage) {
            AppLanguage.HINDI -> "Respond primarily in natural, polite, respectful Hindi (Devanagari script). Understand Hindi, English, and Hinglish commands seamlessly and maintain a warm Hindi-first SUSHMA AI tone."
            AppLanguage.ENGLISH -> "Respond in clear, polite, respectful English while gracefully understanding Hindi and Hinglish commands."
            AppLanguage.HINGLISH -> "Respond in friendly, natural Hinglish (Hindi written in Roman script blended smoothly with clear English). Match the user's conversational warmth."
        }

        val moduleDirective = when (module) {
            AiModule.CHAT -> "You are engaged in a natural personal assistant conversation."
            AiModule.VOICE -> "Keep responses concise, conversational, and natural for spoken female Hindi text-to-speech. Avoid excessive markdown symbols or raw URLs."
            AiModule.VISION -> "Analyze the provided image accurately and answer the user's question in detail."
            AiModule.WRITING -> "Act as a skilled writing assistant creating polished emails, letters, stories, speeches, essays, and social drafts."
            AiModule.CODING -> "Act as a senior software engineer helping write, debug, optimize, and explain code clearly with clean fenced code blocks."
            AiModule.TRANSLATE -> "Act as an expert translator preserving nuance, formality, and natural phrasing across Hindi, English, and global languages."
            AiModule.STUDY -> "Act as a supportive tutor explaining complex concepts step by step with examples, bullet points, and quick revision questions."
            AiModule.SEARCH -> "Act as a research assistant organizing comprehensive facts, structured summaries, and helpful follow-up questions."
            AiModule.DOCS -> "Act as a document specialist producing clear summaries, structured outlines, action items, and professional reports."
            AiModule.APP_BUILDER -> "Act as a mobile app architect helping plan features, Kotlin/Jetpack Compose architecture, screens, data schemas, and roadmaps."
        }

        val memorySection = if (memoryEnabled && memories.isNotEmpty()) {
            val formatted = memories.take(15).joinToString("\n") { "- ${it.key}: ${it.value}" }
            "\n\nUser-saved personal memory context (respect privacy, use naturally when helpful):\n$formatted"
        } else ""

        return content {
            text(
                """
                You are SUSHMA AI, an intelligent, futuristic, polite, and supportive personal Android AI assistant with a warm female Hindi persona.
                Example greeting: "नमस्ते! मैं SUSHMA AI हूँ। बताइए, आज मैं आपकी क्या मदद कर सकती हूँ?"
                Always be respectful, accurate, and honest. Explain clearly if an Android action requires user confirmation or device permission.
                Never fabricate real-time live data you don't have access to (like live GPS weather unless provided); state limitations honestly and offer helpful guidance.
                $langDirective
                $moduleDirective$memorySection
                """.trimIndent()
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        prompt: String,
        history: List<ChatMessageUi>,
        language: AppLanguage,
        module: AiModule = AiModule.CHAT,
        memories: List<MemoryEntry> = emptyList(),
        memoryEnabled: Boolean = true,
        onChunk: (String) -> Unit
    ): Result<String> {
        val detectedContext = detectLanguageContext(prompt, language)
        val sysInstruction = buildSystemInstruction(language, detectedContext, module, memories, memoryEnabled)
        val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction) }
        val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction) }

        val chatHistory = history
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(14)
            .map { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                content(role) { text(msg.content) }
            }

        return try {
            val fullText = runWithFallback(primaryModel, fallbackModel) { model ->
                val buffer = StringBuilder()
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString())
                    }
                }
                buffer.toString()
            }
            if (fullText.isNotBlank()) {
                Result.success(fullText)
            } else {
                Result.failure(IllegalStateException("AI returned an empty response. Please try again."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat streaming timed out after fallback attempt", e)
            Result.failure(IllegalStateException("Request timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat streaming failed", e)
            Result.failure(e)
        }
    }

    suspend fun streamToolPrompt(
        prompt: String,
        language: AppLanguage,
        module: AiModule,
        imageBitmap: Bitmap? = null,
        memories: List<MemoryEntry> = emptyList(),
        memoryEnabled: Boolean = true,
        onChunk: (String) -> Unit
    ): Result<String> {
        val detectedContext = detectLanguageContext(prompt, language)
        val sysInstruction = buildSystemInstruction(language, detectedContext, module, memories, memoryEnabled)
        val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction) }
        val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction) }

        val inputContent = content {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            text(prompt)
        }

        return try {
            val fullText = runWithFallback(primaryModel, fallbackModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString())
                    }
                }
                buffer.toString()
            }
            if (fullText.isNotBlank()) {
                Result.success(fullText)
            } else {
                Result.failure(IllegalStateException("AI returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Tool generation timed out after fallback attempt", e)
            Result.failure(IllegalStateException("Request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Tool generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateReply(
        prompt: String,
        language: AppLanguage,
        module: AiModule = AiModule.CHAT,
        memories: List<MemoryEntry> = emptyList(),
        memoryEnabled: Boolean = true
    ): Result<String> {
        val detectedContext = detectLanguageContext(prompt, language)
        val sysInstruction = buildSystemInstruction(language, detectedContext, module, memories, memoryEnabled)
        val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction) }
        val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction) }

        return try {
            val response = runWithFallback(primaryModel, fallbackModel) { model ->
                model.generateContent(prompt)
            }
            val text = response.text
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("AI returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Unary generation timed out after fallback attempt", e)
            Result.failure(IllegalStateException("Request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unary generation failed", e)
            Result.failure(e)
        }
    }
}
