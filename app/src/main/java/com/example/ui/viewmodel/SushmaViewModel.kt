package com.example.ui.viewmodel

import android.app.Application
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalHistoryEntity
import com.example.data.local.LocalNoteEntity
import com.example.data.local.LocalReminderEntity
import com.example.data.local.OfflineTaskEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.SushmaDatabase
import com.example.data.model.AiModule
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.ChatHistoryItem
import com.example.data.model.ChatMessageUi
import com.example.data.model.MemoryEntry
import com.example.data.model.MessageRole
import com.example.data.model.Note
import com.example.data.model.NoteCategory
import com.example.data.model.Reminder
import com.example.data.model.ReminderPriority
import com.example.data.model.SweetVoicePersona
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.GeminiAiService
import com.example.service.ConnectivityObserver
import com.example.service.ReminderReceiver
import com.example.service.SmartPhoneActions
import com.example.service.VoiceAssistantManager
import com.example.service.VoiceOption
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "SushmaViewModel"

sealed interface PendingDeviceAction {
    data class OpenApp(val label: String, val packageName: String) : PendingDeviceAction
    data class OpenWebsite(val url: String) : PendingDeviceAction
    data class WebSearch(val query: String) : PendingDeviceAction
    data class DraftSms(val phone: String, val message: String) : PendingDeviceAction
    data class OpenSetting(val label: String, val action: String) : PendingDeviceAction
    data class CalendarEvent(val title: String, val description: String, val startMillis: Long) : PendingDeviceAction
}

class SushmaViewModel(
    private val app: Application,
    private val userId: String
) : ViewModel() {

    private val prefs = PreferencesManager(app)
    private val dao = SushmaDatabase.getInstance(app).sushmaDao()
    private val firestoreRepo = FirestoreRepository(app)
    val geminiService = GeminiAiService()
    val voiceManager = VoiceAssistantManager(app)
    private val connectivity = ConnectivityObserver(app)

    val isOnline: StateFlow<Boolean> = connectivity.isOnline

    val settings: StateFlow<AppSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val voiceAmplitude: StateFlow<Float> = voiceManager.amplitude
    val voicePartialText: StateFlow<String> = voiceManager.partialText
    val voiceError: StateFlow<String?> = voiceManager.voiceError
    val activeVoiceStatus: StateFlow<String> = voiceManager.activeVoiceStatus
    val availableVoices: StateFlow<List<VoiceOption>> = voiceManager.availableVoices

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _reminders = MutableStateFlow<List<Reminder>>(emptyList())
    val reminders: StateFlow<List<Reminder>> = _reminders.asStateFlow()

    private val _history = MutableStateFlow<List<ChatHistoryItem>>(emptyList())
    val history: StateFlow<List<ChatHistoryItem>> = _history.asStateFlow()

    private val _memories = MutableStateFlow<List<MemoryEntry>>(emptyList())
    val memories: StateFlow<List<MemoryEntry>> = _memories.asStateFlow()

    val offlineTasks: StateFlow<List<OfflineTaskEntity>> = dao.observeOfflineTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatMessages = MutableStateFlow<List<ChatMessageUi>>(
        listOf(
            ChatMessageUi(
                id = "greeting_init",
                role = MessageRole.MODEL,
                content = "नमस्ते! मैं SUSHMA AI हूँ। बताइए, आज मैं आपकी क्या मदद कर सकती हूँ?",
                module = AiModule.CHAT
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessageUi>> = _chatMessages.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _lastAiReply = MutableStateFlow("नमस्ते! मैं SUSHMA AI हूँ। बताइए, आज मैं आपकी क्या मदद कर सकती हूँ?")
    val lastAiReply: StateFlow<String> = _lastAiReply.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingDeviceAction?>(null)
    val pendingAction: StateFlow<PendingDeviceAction?> = _pendingAction.asStateFlow()

    private val activeSessionId = UUID.randomUUID().toString().take(12)

    init {
        ReminderReceiver.ensureChannel(app)
        bootstrapProfile()
        observeSettingsToVoice()
        observeOfflineCaches()
        observeCloudData()
        observeConnectivityForSync()
    }

    private fun bootstrapProfile() {
        val user = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile(
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Sushma User",
                email = user.email,
                language = settings.value.language
            )
        }
    }

    private fun observeSettingsToVoice() {
        viewModelScope.launch {
            settings.collect { s ->
                voiceManager.updateSettings(
                    language = s.language,
                    speed = s.speechSpeed,
                    volume = s.speechVolume,
                    voiceName = s.selectedVoiceName,
                    persona = s.sweetVoicePersona,
                    cloudAiVoice = s.useCloudAiVoice
                )
            }
        }
    }

    private fun observeOfflineCaches() {
        viewModelScope.launch {
            dao.observeNotes(userId).collect { list ->
                if (_notes.value.isEmpty() && list.isNotEmpty()) {
                    _notes.value = list.map {
                        Note(
                            id = it.id,
                            userId = it.userId,
                            title = it.title,
                            content = it.content,
                            category = it.category,
                            pinned = it.pinned
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            dao.observeReminders(userId).collect { list ->
                if (_reminders.value.isEmpty() && list.isNotEmpty()) {
                    _reminders.value = list.map {
                        Reminder(
                            id = it.id,
                            userId = it.userId,
                            title = it.title,
                            description = it.description,
                            dueAtMillis = it.dueAtMillis,
                            completed = it.completed,
                            priority = it.priority
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            dao.observeHistory(userId).collect { list ->
                if (_history.value.isEmpty() && list.isNotEmpty()) {
                    _history.value = list.map {
                        ChatHistoryItem(
                            id = it.id,
                            userId = it.userId,
                            sessionId = it.sessionId,
                            role = it.role,
                            content = it.content,
                            module = it.module
                        )
                    }
                }
            }
        }
    }

    private fun observeCloudData() {
        viewModelScope.launch {
            firestoreRepo.observeNotes()
                .catch { e -> handleStreamError("Notes", e) }
                .collect { cloudNotes ->
                    _notes.value = cloudNotes
                    dao.upsertNotes(
                        cloudNotes.map {
                            LocalNoteEntity(
                                id = it.id.ifBlank { UUID.randomUUID().toString() },
                                userId = userId,
                                title = it.title,
                                content = it.content,
                                category = it.category,
                                pinned = it.pinned,
                                updatedAtMillis = (it.updatedAt?.seconds ?: 0L) * 1000L,
                                synced = true
                            )
                        }
                    )
                }
        }

        viewModelScope.launch {
            firestoreRepo.observeReminders()
                .catch { e -> handleStreamError("Reminders", e) }
                .collect { cloudReminders ->
                    _reminders.value = cloudReminders
                    dao.upsertReminders(
                        cloudReminders.map {
                            LocalReminderEntity(
                                id = it.id.ifBlank { UUID.randomUUID().toString() },
                                userId = userId,
                                title = it.title,
                                description = it.description,
                                dueAtMillis = it.dueAtMillis,
                                completed = it.completed,
                                priority = it.priority,
                                updatedAtMillis = (it.updatedAt?.seconds ?: 0L) * 1000L,
                                synced = true
                            )
                        }
                    )
                }
        }

        viewModelScope.launch {
            firestoreRepo.observeHistory()
                .catch { e -> handleStreamError("History", e) }
                .collect { cloudHistory ->
                    _history.value = cloudHistory
                    dao.upsertHistory(
                        cloudHistory.map {
                            LocalHistoryEntity(
                                id = it.id.ifBlank { UUID.randomUUID().toString() },
                                userId = userId,
                                sessionId = it.sessionId,
                                role = it.role,
                                content = it.content,
                                module = it.module,
                                createdAtMillis = (it.createdAt?.seconds ?: 0L) * 1000L
                            )
                        }
                    )
                }
        }

        viewModelScope.launch {
            firestoreRepo.observeMemories()
                .catch { e -> handleStreamError("Memories", e) }
                .collect { cloudMemories ->
                    _memories.value = cloudMemories
                }
        }
    }

    private fun observeConnectivityForSync() {
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    flushOfflineQueue()
                }
            }
        }
    }

    private suspend fun flushOfflineQueue() {
        val pending = offlineTasks.value
        if (pending.isEmpty()) return
        for (task in pending) {
            when (task.taskType) {
                "NOTE_CREATE" -> {
                    val cat = NoteCategory.fromName(task.extra)
                    val result = firestoreRepo.addNote(task.payloadTitle, task.payloadBody, cat)
                    if (result.isSuccess) dao.removeOfflineTask(task.id)
                }
                "REMINDER_CREATE" -> {
                    val parts = task.extra.split("|")
                    val due = parts.getOrNull(0)?.toLongOrNull() ?: (System.currentTimeMillis() + 3_600_000L)
                    val priority = ReminderPriority.fromName(parts.getOrNull(1))
                    val result = firestoreRepo.addReminder(task.payloadTitle, task.payloadBody, due, priority)
                    if (result.isSuccess) dao.removeOfflineTask(task.id)
                }
                else -> dao.removeOfflineTask(task.id)
            }
        }
    }

    private fun handleStreamError(label: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.e(TAG, "$label stream error", root)
        _errorMessage.value = "$label sync error: ${root.localizedMessage ?: "Permission or connection error"}"
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
        voiceManager.clearError()
    }

    // ---- VOICE & CONVERSATION ----
    fun startVoiceCommand(speakReply: Boolean = true) {
        voiceManager.startListening(settings.value.language) { spokenText ->
            if (spokenText.isNotBlank()) {
                sendMessage(text = spokenText, module = AiModule.VOICE, speakReply = speakReply)
            }
        }
    }

    fun stopVoiceListening() {
        voiceManager.stopListening()
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun speakText(text: String) {
        voiceManager.speak(text, isOnline = isOnline.value)
    }

    fun sendMessage(
        text: String,
        module: AiModule = AiModule.CHAT,
        speakReply: Boolean = false
    ) {
        val prompt = text.trim()
        if (prompt.isBlank()) return

        val userMsg = ChatMessageUi(
            id = UUID.randomUUID().toString(),
            role = MessageRole.USER,
            content = prompt,
            module = module
        )
        _chatMessages.value = _chatMessages.value + userMsg
        persistHistoryTurn(MessageRole.USER, prompt, module)

        // Check local instant smart commands first (works online & offline!)
        val localResponse = tryHandleSmartCommand(prompt)
        if (localResponse != null) {
            val botMsg = ChatMessageUi(
                id = UUID.randomUUID().toString(),
                role = MessageRole.MODEL,
                content = localResponse,
                module = module
            )
            _chatMessages.value = _chatMessages.value + botMsg
            _lastAiReply.value = localResponse
            persistHistoryTurn(MessageRole.MODEL, localResponse, module)
            if (speakReply) voiceManager.speak(localResponse, isOnline = isOnline.value)
            return
        }

        if (!isOnline.value) {
            val offlineMsg = "अभी इंटरनेट कनेक्शन उपलब्ध नहीं है (Offline Mode)। आप सेव किए गए नोट्स, हिस्ट्री और लोकल रिमाइंडर उपयोग कर सकते हैं। ऑनलाइन आते ही Gemini AI फिर से सक्रिय हो जाएगा।"
            val botMsg = ChatMessageUi(
                id = UUID.randomUUID().toString(),
                role = MessageRole.MODEL,
                content = offlineMsg,
                module = module
            )
            _chatMessages.value = _chatMessages.value + botMsg
            _lastAiReply.value = offlineMsg
            if (speakReply) voiceManager.speak(offlineMsg, isOnline = false)
            return
        }

        val streamingId = UUID.randomUUID().toString()
        val placeholder = ChatMessageUi(
            id = streamingId,
            role = MessageRole.MODEL,
            content = "",
            module = module,
            isStreaming = true
        )
        _chatMessages.value = _chatMessages.value + placeholder
        _isThinking.value = true

        viewModelScope.launch {
            val result = geminiService.streamChatReply(
                prompt = prompt,
                history = _chatMessages.value.dropLast(2),
                language = settings.value.language,
                module = module,
                memories = _memories.value,
                memoryEnabled = settings.value.memoryEnabled,
                onChunk = { accumulated ->
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == streamingId) msg.copy(content = accumulated, isStreaming = true) else msg
                    }
                    _lastAiReply.value = accumulated
                }
            )
            _isThinking.value = false
            result.onSuccess { finalReply ->
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == streamingId) msg.copy(content = finalReply, isStreaming = false) else msg
                }
                _lastAiReply.value = finalReply
                persistHistoryTurn(MessageRole.MODEL, finalReply, module)
                if (speakReply) {
                    voiceManager.speak(finalReply, isOnline = isOnline.value)
                }
            }.onFailure { error ->
                val msg = error.localizedMessage ?: "Gemini AI connection failed."
                _chatMessages.value = _chatMessages.value.map { item ->
                    if (item.id == streamingId) item.copy(content = "Error: $msg", isStreaming = false, isError = true) else item
                }
                _errorMessage.value = msg
            }
        }
    }

    private fun tryHandleSmartCommand(raw: String): String? {
        val lower = raw.lowercase(Locale.ROOT)
        // Date & Time (Hindi / English / Hinglish)
        if (lower.contains("तारीख") || lower.contains("date") || lower.contains("आज कौन सा दिन") || lower.contains("aaj ki tarikh")) {
            val locale = if (settings.value.language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
            val formatted = SimpleDateFormat("EEEE, dd MMMM yyyy • hh:mm a", locale).format(Date())
            return if (settings.value.language == AppLanguage.ENGLISH) {
                "Today is $formatted."
            } else {
                "आज की तारीख और समय है: $formatted।"
            }
        }
        if (lower.contains("समय") || lower.contains("time") || lower.contains("kitne baje")) {
            val formatted = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return if (settings.value.language == AppLanguage.ENGLISH) {
                "The current time is $formatted."
            } else {
                "अभी समय हो रहा है: $formatted।"
            }
        }

        // Device Settings confirmation
        if (lower.contains("wifi") || lower.contains("वाई-फाई") || lower.contains("वाईफाई")) {
            _pendingAction.value = PendingDeviceAction.OpenSetting("Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS)
            return "मैं Wi-Fi सेटिंग्स खोलने के लिए तैयार हूँ। कृपया कन्फर्म करें।"
        }
        if (lower.contains("bluetooth") || lower.contains("ब्लूटूथ")) {
            _pendingAction.value = PendingDeviceAction.OpenSetting("Bluetooth Settings", Settings.ACTION_BLUETOOTH_SETTINGS)
            return "मैं Bluetooth सेटिंग्स खोलने के लिए तैयार हूँ। कृपया कन्फर्म करें।"
        }

        // Quick SMS Draft confirmation
        if (lower.startsWith("sms ") || lower.startsWith("message ") || lower.contains("मैसेज ड्राफ्ट")) {
            val body = raw.replace(Regex("^(sms|message|मैसेज ड्राफ्ट)\\s*:?\\s*", RegexOption.IGNORE_CASE), "").trim()
            if (body.isNotBlank()) {
                _pendingAction.value = PendingDeviceAction.DraftSms("", body)
                return "मैंने आपके लिए मैसेज ड्राफ्ट तैयार कर लिया है। इसे मैसेजिंग ऐप में खोलने के लिए कृपया कन्फर्म करें।"
            }
        }

        // Open website / YouTube
        if (lower.startsWith("open website ") || lower.startsWith("open url ")) {
            val url = raw.substringAfter(" ").substringAfter(" ").trim()
            if (url.isNotBlank()) {
                _pendingAction.value = PendingDeviceAction.OpenWebsite(url)
                return "मैं वेबसाइट $url खोलने की पुष्टि मांग रही हूँ।"
            }
        }
        if (lower.startsWith("search ") || lower.startsWith("गूगल सर्च ")) {
            val q = raw.substringAfter(" ").trim()
            if (q.isNotBlank()) {
                _pendingAction.value = PendingDeviceAction.WebSearch(q)
                return "\"$q\" को वेब पर खोजने के लिए कृपया कन्फर्म करें।"
            }
        }

        return null
    }

    fun requestDeviceAction(action: PendingDeviceAction) {
        _pendingAction.value = action
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    fun confirmPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        val ok = when (action) {
            is PendingDeviceAction.OpenApp -> SmartPhoneActions.launchApp(app, action.packageName)
            is PendingDeviceAction.OpenWebsite -> SmartPhoneActions.openWebsite(app, action.url)
            is PendingDeviceAction.WebSearch -> SmartPhoneActions.webSearch(app, action.query)
            is PendingDeviceAction.DraftSms -> SmartPhoneActions.draftSms(app, action.phone, action.message)
            is PendingDeviceAction.OpenSetting -> SmartPhoneActions.openDeviceSetting(app, action.action)
            is PendingDeviceAction.CalendarEvent -> SmartPhoneActions.createCalendarEvent(app, action.title, action.description, action.startMillis)
        }
        _statusMessage.value = if (ok) "Action launched." else "Could not perform action on this device."
    }

    fun clearActiveChat() {
        _chatMessages.value = listOf(
            ChatMessageUi(
                id = UUID.randomUUID().toString(),
                role = MessageRole.MODEL,
                content = "नई बातचीत शुरू हो गई है। बताइए, मैं आपकी क्या मदद कर सकती हूँ?",
                module = AiModule.CHAT
            )
        )
    }

    private fun persistHistoryTurn(role: MessageRole, content: String, module: AiModule) {
        val localId = UUID.randomUUID().toString()
        viewModelScope.launch {
            dao.insertHistoryItem(
                LocalHistoryEntity(
                    id = localId,
                    userId = userId,
                    sessionId = activeSessionId,
                    role = role.name,
                    content = content.take(20000),
                    module = module.name,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            if (isOnline.value) {
                firestoreRepo.addHistoryItem(activeSessionId, role, content, module)
            }
        }
    }

    // ---- NOTES ----
    fun saveNote(
        existingId: String? = null,
        title: String,
        content: String,
        category: NoteCategory,
        pinned: Boolean = false
    ) {
        if (title.isBlank() && content.isBlank()) return
        val safeTitle = title.trim().ifBlank { content.trim().take(36) }
        val safeContent = content.trim()
        viewModelScope.launch {
            if (isOnline.value) {
                val res = if (existingId.isNullOrBlank()) {
                    firestoreRepo.addNote(safeTitle, safeContent, category, pinned).map { Unit }
                } else {
                    firestoreRepo.updateNote(existingId, safeTitle, safeContent, category, pinned)
                }
                res.onSuccess {
                    _statusMessage.value = "नोट सुरक्षित कर दिया गया।"
                }.onFailure {
                    _errorMessage.value = it.localizedMessage ?: "Failed to save note."
                }
            } else {
                val id = existingId ?: UUID.randomUUID().toString()
                dao.upsertNote(
                    LocalNoteEntity(
                        id = id,
                        userId = userId,
                        title = safeTitle,
                        content = safeContent,
                        category = category.name,
                        pinned = pinned,
                        updatedAtMillis = System.currentTimeMillis(),
                        synced = false
                    )
                )
                if (existingId == null) {
                    dao.enqueueOfflineTask(
                        OfflineTaskEntity(
                            id = UUID.randomUUID().toString(),
                            taskType = "NOTE_CREATE",
                            payloadTitle = safeTitle,
                            payloadBody = safeContent,
                            extra = category.name
                        )
                    )
                }
                _statusMessage.value = "Saved offline. Will sync when online."
            }
        }
    }

    fun toggleNotePin(note: Note) {
        saveNote(
            existingId = note.id,
            title = note.title,
            content = note.content,
            category = NoteCategory.fromName(note.category),
            pinned = !note.pinned
        )
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            dao.deleteNoteById(noteId)
            if (isOnline.value) {
                firestoreRepo.deleteNote(noteId).onFailure {
                    _errorMessage.value = it.localizedMessage ?: "Failed to delete note."
                }
            }
        }
    }

    // ---- REMINDERS ----
    fun addReminder(
        title: String,
        description: String,
        dueAtMillis: Long,
        priority: ReminderPriority
    ) {
        if (title.isBlank()) return
        val safeTitle = title.trim().take(200)
        val safeDesc = description.trim().take(1000)
        viewModelScope.launch {
            if (isOnline.value) {
                firestoreRepo.addReminder(safeTitle, safeDesc, dueAtMillis, priority)
                    .onSuccess { newId ->
                        if (settings.value.notificationsEnabled) {
                            SmartPhoneActions.scheduleLocalReminder(app, newId, safeTitle, safeDesc, dueAtMillis)
                        }
                        _statusMessage.value = "रिमाइंडर सेट कर दिया गया।"
                    }
                    .onFailure {
                        _errorMessage.value = it.localizedMessage ?: "Failed to save reminder."
                    }
            } else {
                val localId = UUID.randomUUID().toString()
                dao.upsertReminder(
                    LocalReminderEntity(
                        id = localId,
                        userId = userId,
                        title = safeTitle,
                        description = safeDesc,
                        dueAtMillis = dueAtMillis,
                        completed = false,
                        priority = priority.name,
                        updatedAtMillis = System.currentTimeMillis(),
                        synced = false
                    )
                )
                if (settings.value.notificationsEnabled) {
                    SmartPhoneActions.scheduleLocalReminder(app, localId, safeTitle, safeDesc, dueAtMillis)
                }
                dao.enqueueOfflineTask(
                    OfflineTaskEntity(
                        id = UUID.randomUUID().toString(),
                        taskType = "REMINDER_CREATE",
                        payloadTitle = safeTitle,
                        payloadBody = safeDesc,
                        extra = "$dueAtMillis|${priority.name}"
                    )
                )
                _statusMessage.value = "Reminder set offline. Will sync when online."
            }
        }
    }

    fun toggleReminderCompleted(reminder: Reminder) {
        viewModelScope.launch {
            val next = !reminder.completed
            if (next) SmartPhoneActions.cancelLocalReminder(app, reminder.id)
            if (isOnline.value) {
                firestoreRepo.toggleReminderCompleted(reminder.id, next)
                    .onFailure { _errorMessage.value = it.localizedMessage ?: "Update failed." }
            } else {
                dao.upsertReminder(
                    LocalReminderEntity(
                        id = reminder.id,
                        userId = userId,
                        title = reminder.title,
                        description = reminder.description,
                        dueAtMillis = reminder.dueAtMillis,
                        completed = next,
                        priority = reminder.priority,
                        updatedAtMillis = System.currentTimeMillis(),
                        synced = false
                    )
                )
            }
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            SmartPhoneActions.cancelLocalReminder(app, reminderId)
            dao.deleteReminderById(reminderId)
            if (isOnline.value) {
                firestoreRepo.deleteReminder(reminderId)
            }
        }
    }

    // ---- HISTORY & MEMORY ----
    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            dao.deleteHistoryById(id)
            if (isOnline.value) firestoreRepo.deleteHistoryItem(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearHistory(userId)
            if (isOnline.value) firestoreRepo.clearAllHistory()
            _history.value = emptyList()
            _statusMessage.value = "बातचीत का इतिहास साफ़ कर दिया गया।"
        }
    }

    fun addMemory(key: String, value: String) {
        viewModelScope.launch {
            firestoreRepo.addMemory(key, value)
                .onSuccess { _statusMessage.value = "Memory saved." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not save memory." }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteMemory(id)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not delete memory." }
        }
    }

    fun clearAllUserData() {
        viewModelScope.launch {
            dao.clearNotes(userId)
            dao.clearReminders(userId)
            dao.clearHistory(userId)
            dao.clearOfflineTasks()
            if (isOnline.value) firestoreRepo.clearAllUserData()
            _notes.value = emptyList()
            _reminders.value = emptyList()
            _history.value = emptyList()
            _memories.value = emptyList()
            _statusMessage.value = "All personal data cleared."
        }
    }

    // ---- SETTINGS ----
    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(language)
            syncProfilePrefs()
        }
    }

    fun setSpeechSpeed(speed: Float) {
        viewModelScope.launch {
            prefs.setSpeechSpeed(speed)
            syncProfilePrefs()
        }
    }

    fun setSpeechVolume(volume: Float) {
        viewModelScope.launch {
            prefs.setSpeechVolume(volume)
            syncProfilePrefs()
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setDarkMode(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotificationsEnabled(enabled)
            syncProfilePrefs()
        }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setMemoryEnabled(enabled)
            syncProfilePrefs()
        }
    }

    fun setSelectedVoiceName(voiceName: String) {
        viewModelScope.launch { prefs.setSelectedVoiceName(voiceName) }
    }

    fun setSweetVoicePersona(persona: SweetVoicePersona) {
        viewModelScope.launch { prefs.setSweetVoicePersona(persona) }
    }

    fun setUseCloudAiVoice(enabled: Boolean) {
        viewModelScope.launch { prefs.setUseCloudAiVoice(enabled) }
    }

    fun markOnboardingCompleted() {
        viewModelScope.launch { prefs.setOnboardingCompleted(true) }
    }

    private suspend fun syncProfilePrefs() {
        if (!isOnline.value) return
        val s = settings.value
        firestoreRepo.updateProfilePreferences(
            preferredLanguage = s.language,
            speechSpeed = s.speechSpeed.toDouble(),
            speechVolume = s.speechVolume.toDouble(),
            memoryEnabled = s.memoryEnabled,
            notificationsEnabled = s.notificationsEnabled
        )
    }

    override fun onCleared() {
        voiceManager.release()
        connectivity.release()
        super.onCleared()
    }
}
