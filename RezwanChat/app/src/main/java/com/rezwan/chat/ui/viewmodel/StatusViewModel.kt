package com.rezwan.chat.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rezwan.chat.data.model.StatusResponse
import com.rezwan.chat.data.model.StatusUpdate
import com.rezwan.chat.data.repository.StatusRepository
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatusViewModel(
    private val statusId: String,
    private val statusRepository: StatusRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val status: StateFlow<StatusUpdate?> = if (statusId.isNotBlank()) {
        statusRepository.observeStatus(statusId)
            .catch { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    } else {
        MutableStateFlow(null)
    }

    val responses: StateFlow<List<StatusResponse>> = if (statusId.isNotBlank()) {
        statusRepository.observeStatusResponses(statusId)
            .catch { /* non-owner won't list all responses; safe fallback */ }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    fun postTextStatus(text: String, backgroundColorHex: String, onPosted: () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            statusRepository.postTextStatus(text, backgroundColorHex)
                .onSuccess { onPosted() }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isBusy.value = false
        }
    }

    fun postPhotoStatus(imageUri: Uri, caption: String, onPosted: () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            statusRepository.postPhotoStatus(imageUri, caption)
                .onSuccess { onPosted() }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isBusy.value = false
        }
    }

    fun respondToStatus(emoji: String, text: String, onResponded: () -> Unit) {
        val current = status.value ?: return
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            statusRepository.respondToStatus(current, emoji, text)
                .onSuccess {
                    _feedback.value = "Response delivered privately to ${current.ownerName}."
                    onResponded()
                }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isBusy.value = false
        }
    }

    fun deleteStatus(onDeleted: () -> Unit) {
        if (statusId.isBlank()) return
        viewModelScope.launch {
            statusRepository.deleteStatus(statusId)
                .onSuccess { onDeleted() }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    companion object {
        fun factory(statusId: String, repo: StatusRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    StatusViewModel(statusId, repo) as T
            }
    }
}
