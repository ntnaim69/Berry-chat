package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.NaimAiRepository
import com.example.model.AiChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NaimAiViewModel(
    private val myUid: String,
    private val appContext: Context,
    private val repository: NaimAiRepository,
) : ViewModel() {

    val messages: StateFlow<List<AiChatMessage>> = repository.observeMessages(myUid)
        .catch { e ->
            if (e is CancellationException && e.cause == null) throw e
            _errorMessage.value = e.message ?: "Unable to load Naim AI history."
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var lastPromptText: String = ""
    private var lastPromptImageUri: Uri? = null

    private var lastPromptSaved: Boolean = false

    fun sendPrompt(rawText: String, imageUri: Uri? = null, saveUserMessage: Boolean = true) {
        if (_isGenerating.value) return
        val cleanText = rawText.trim()
        if (cleanText.isEmpty() && imageUri == null) return

        lastPromptText = cleanText
        lastPromptImageUri = imageUri
        if (saveUserMessage) lastPromptSaved = false
        _errorMessage.value = null
        _streamingText.value = ""
        _isGenerating.value = true

        val priorHistory = if (saveUserMessage) {
            messages.value
        } else {
            messages.value.dropLast(1)
        }

        viewModelScope.launch {
            var bitmapForModel: android.graphics.Bitmap? = null
            try {
                var imageThumbBase64: String? = null
                if (imageUri != null) {
                    val decoded = NaimAiRepository.decodeBitmapForAi(appContext, imageUri)
                        .getOrElse { throw Exception(it.message ?: "Could not load selected image.") }
                    bitmapForModel = decoded.first
                    imageThumbBase64 = decoded.second.takeIf { it.isNotEmpty() }
                }

                if (saveUserMessage) {
                    val savedUser = repository.saveMessage(
                        uid = myUid,
                        role = "user",
                        text = cleanText.ifEmpty { "What's in this image?" },
                        imageData = imageThumbBase64,
                    )
                    if (savedUser.isFailure) {
                        throw savedUser.exceptionOrNull() ?: Exception("Could not send message.")
                    }
                    lastPromptSaved = true
                }

                val reply = repository.streamReply(
                    history = priorHistory,
                    userText = cleanText,
                    userImage = bitmapForModel,
                    onDelta = { partial -> _streamingText.value = partial },
                )

                repository.saveMessage(
                    uid = myUid,
                    role = "model",
                    text = reply,
                ).onFailure { err ->
                    _errorMessage.value = err.message ?: "Reply received, but failed to save to history."
                }
            } catch (e: TimeoutCancellationException) {
                _errorMessage.value = "Naim AI took too long to respond. Please check your connection and retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val raw = e.message.orEmpty()
                _errorMessage.value = when {
                    raw.contains("App Check", ignoreCase = true) ->
                        "Naim AI security verification failed. Make sure this APK's SHA-256 fingerprint is added in Firebase App Check, then retry."
                    raw.isNotBlank() -> raw.take(220)
                    else -> "Naim AI is temporarily unavailable. Please try again."
                }
            } finally {
                bitmapForModel?.recycle()
                _streamingText.value = ""
                _isGenerating.value = false
            }
        }
    }

    fun retryLast() {
        if (lastPromptText.isNotEmpty() || lastPromptImageUri != null) {
            sendPrompt(lastPromptText, lastPromptImageUri, saveUserMessage = !lastPromptSaved)
        }
    }

    fun clearChat() {
        if (_isGenerating.value) return
        viewModelScope.launch {
            repository.clearHistory(myUid)
                .onFailure { _errorMessage.value = it.message ?: "Could not clear chat history." }
        }
    }

    fun dismissError() {
        _errorMessage.value = null
    }

    class Factory(
        private val uid: String,
        private val appContext: Context,
        private val repository: NaimAiRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NaimAiViewModel(uid, appContext, repository) as T
        }
    }
}
