package com.rezwan.chat.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rezwan.chat.data.model.DirectChat
import com.rezwan.chat.data.model.DirectMessage
import com.rezwan.chat.data.repository.ChatRepository
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    private val myUid: String,
    private val chatId: String,
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    val chatInfo: StateFlow<DirectChat?> = chatRepository.observeDirectChats(myUid)
        .map { list -> list.firstOrNull { it.chatId == chatId } }
        .catch { _error.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val messages: StateFlow<List<DirectMessage>> = chatRepository.observeMessages(chatId)
        .catch { _error.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun sendMessage(text: String, onSent: () -> Unit) {
        if (_isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            chatRepository.sendMessage(chatId, text)
                .onSuccess { onSent() }
                .onFailure { _error.value = ValidationUtils.friendlyFirebaseError(it) }
            _isSending.value = false
        }
    }

    fun clearError() {
        _error.value = null
    }

    companion object {
        fun factory(myUid: String, chatId: String, repo: ChatRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ChatViewModel(myUid, chatId, repo) as T
            }
    }
}
