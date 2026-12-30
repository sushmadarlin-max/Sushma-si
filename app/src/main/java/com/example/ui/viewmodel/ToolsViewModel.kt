package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiModule
import com.example.data.model.AppLanguage
import com.example.data.model.MemoryEntry
import com.example.data.model.UiState
import com.example.data.remote.GeminiAiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ToolsViewModel(private val geminiService: GeminiAiService) : ViewModel() {

    private val _resultState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val resultState: StateFlow<UiState<String>> = _resultState.asStateFlow()

    private val _selectedBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedBitmap: StateFlow<Bitmap?> = _selectedBitmap.asStateFlow()

    fun reset() {
        _resultState.value = UiState.Idle
        _selectedBitmap.value = null
    }

    fun loadImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                        val decoded = BitmapFactory.decodeStream(stream, null, options)
                        if (decoded != null && (decoded.width > 1280 || decoded.height > 1280)) {
                            val ratio = 1280f / maxOf(decoded.width, decoded.height)
                            Bitmap.createScaledBitmap(
                                decoded,
                                (decoded.width * ratio).toInt().coerceAtLeast(1),
                                (decoded.height * ratio).toInt().coerceAtLeast(1),
                                true
                            )
                        } else decoded
                    }
                } catch (_: Exception) {
                    null
                }
            }
            _selectedBitmap.value = bitmap
        }
    }

    fun clearImage() {
        _selectedBitmap.value = null
    }

    fun runTool(
        module: AiModule,
        prompt: String,
        language: AppLanguage,
        memories: List<MemoryEntry>,
        memoryEnabled: Boolean,
        isOnline: Boolean
    ) {
        if (prompt.isBlank()) {
            _resultState.value = UiState.Error("कृपया अपना प्रश्न या निर्देश लिखें।")
            return
        }
        if (!isOnline) {
            _resultState.value = UiState.Error("Internet connection required for Gemini AI tools.")
            return
        }

        _resultState.value = UiState.Loading
        viewModelScope.launch {
            val result = geminiService.streamToolPrompt(
                prompt = prompt.trim(),
                language = language,
                module = module,
                imageBitmap = if (module == AiModule.VISION) _selectedBitmap.value else null,
                memories = memories,
                memoryEnabled = memoryEnabled,
                onChunk = { accumulated ->
                    _resultState.value = UiState.Streaming(accumulated)
                }
            )
            result.onSuccess { text ->
                _resultState.value = UiState.Success(text)
            }.onFailure { err ->
                _resultState.value = UiState.Error(err.localizedMessage ?: "AI generation failed.")
            }
        }
    }
}
