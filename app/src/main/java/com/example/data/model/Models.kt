package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String, val label: String, val nativeLabel: String, val localeTag: String) {
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN"),
    ENGLISH("en", "English", "English", "en-IN"),
    HINGLISH("hinglish", "Hinglish", "Hinglish", "en-IN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: HINDI
    }
}

enum class SweetVoicePersona(
    val voiceName: String,
    val label: String,
    val labelHi: String,
    val description: String,
    val fallbackPitch: Float
) {
    LEDA("Leda", "Sweet Girl", "प्यारी आवाज़", "Youthful, cute & adorable", 1.20f),
    AOEDE("Aoede", "Soft & Breezy", "कोमल आवाज़", "Melodious, soft & calm", 1.12f),
    ZEPHYR("Zephyr", "Cheerful", "खुशमिज़ाज़", "Bright, bubbly & lively", 1.16f),
    SULAFAT("Sulafat", "Warm & Sweet", "मीठी आवाज़", "Warm, gentle & caring", 1.08f),
    KORE("Kore", "Clear & Crisp", "साफ़ आवाज़", "Clear, friendly & balanced", 1.10f);

    companion object {
        fun fromVoiceName(name: String?): SweetVoicePersona =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) } ?: LEDA
    }
}

enum class NoteCategory(val label: String, val labelHi: String) {
    PERSONAL("Personal", "व्यक्तिगत"),
    WORK("Work", "कार्य"),
    STUDY("Study", "पढ़ाई"),
    IDEA("Idea", "विचार"),
    TODO("To-Do", "कार्य सूची");

    companion object {
        fun fromName(raw: String?): NoteCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class ReminderPriority(val label: String, val labelHi: String) {
    LOW("Low", "कम"),
    MEDIUM("Medium", "मध्यम"),
    HIGH("High", "उच्च");

    companion object {
        fun fromName(raw: String?): ReminderPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class AiModule(val title: String, val titleHi: String, val subtitle: String, val promptHint: String) {
    CHAT("AI Chat", "एआई चैट", "Natural multi-turn conversation", "Ask anything in Hindi, English, or Hinglish..."),
    VOICE("Voice Assistant", "वॉइस असिस्टेंट", "Hands-free Hindi voice talk", "Tap mic to speak naturally..."),
    VISION("Image Understanding", "इमेज विश्लेषण", "Analyze photos & screenshots", "Pick an image and ask a question about it..."),
    WRITING("Writing Assistant", "लेखन सहायक", "Letters, emails, stories & drafts", "Describe what you want me to write..."),
    CODING("Coding Assistant", "कोडिंग सहायक", "Write, debug & explain code", "Describe your code task or paste a snippet..."),
    TRANSLATE("AI Translation", "अनुवाद सहायक", "Hindi, English & global languages", "Enter text to translate and target language..."),
    STUDY("Study Assistant", "अध्ययन सहायक", "Explain concepts, notes & quizzes", "Enter a topic or question to learn..."),
    SEARCH("Search Assistant", "सर्च सहायक", "Deep explanations & web lookup", "Enter what you want to research..."),
    DOCS("Document Assistant", "डॉक्यूमेंट सहायक", "Summaries, outlines & reports", "Paste text to summarize or refine..."),
    APP_BUILDER("App Builder", "ऐप बिल्डर", "Plan & architect mobile apps", "Describe your app idea or feature...");

    companion object {
        fun fromName(raw: String?): AiModule =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

enum class MessageRole {
    USER,
    MODEL;

    companion object {
        fun fromName(raw: String?): MessageRole =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val partialText: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val preferredLanguage: String = AppLanguage.HINDI.code,
    val speechSpeed: Double = 1.0,
    val speechVolume: Double = 1.0,
    val memoryEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Note(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = NoteCategory.PERSONAL.name,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Reminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val dueAtMillis: Long = 0L,
    val completed: Boolean = false,
    val priority: String = ReminderPriority.MEDIUM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "default",
    val role: String = MessageRole.USER.name,
    val content: String = "",
    val module: String = AiModule.CHAT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val key: String = "",
    val value: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ChatMessageUi(
    val id: String,
    val role: MessageRole,
    val content: String,
    val module: AiModule = AiModule.CHAT,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val isError: Boolean = false
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.HINDI,
    val speechSpeed: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val darkMode: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val memoryEnabled: Boolean = true,
    val selectedVoiceName: String = "",
    val sweetVoicePersona: SweetVoicePersona = SweetVoicePersona.LEDA,
    val useCloudAiVoice: Boolean = true,
    val onboardingCompleted: Boolean = false
)
