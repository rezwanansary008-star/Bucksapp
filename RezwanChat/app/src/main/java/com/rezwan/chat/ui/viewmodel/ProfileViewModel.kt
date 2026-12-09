package com.rezwan.chat.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.data.repository.AuthRepository
import com.rezwan.chat.data.repository.ChatRepository
import com.rezwan.chat.data.repository.FriendsRepository
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val targetUid: String,
    private val authRepository: AuthRepository,
    private val friendsRepository: FriendsRepository,
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _isFriend = MutableStateFlow(false)
    val isFriend: StateFlow<Boolean> = _isFriend.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            _isLoading.value = true
            runCatching {
                val loaded = authRepository.getProfile(targetUid)
                _profile.value = loaded
                _isFriend.value = friendsRepository.isFriend(targetUid)
            }.onFailure {
                _feedback.value = ValidationUtils.friendlyFirebaseError(it)
            }
            _isLoading.value = false
        }
    }

    fun saveMyProfile(displayName: String, bio: String, newAvatarUri: Uri?, removeAvatar: Boolean = false) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            authRepository.updateProfile(displayName, bio, newAvatarUri, removeAvatar)
                .onSuccess { updated ->
                    _profile.value = updated
                    _feedback.value = "Profile saved."
                }
                .onFailure {
                    _feedback.value = ValidationUtils.friendlyFirebaseError(it)
                }
            _isSaving.value = false
        }
    }

    fun startChatWithFriend(onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            chatRepository.getOrCreateDirectChat(targetUid)
                .onSuccess { onChatReady(it.chatId) }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun removeFriend(onRemoved: () -> Unit) {
        viewModelScope.launch {
            friendsRepository.removeFriend(targetUid)
                .onSuccess {
                    _isFriend.value = false
                    onRemoved()
                }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun sendFriendRequest() {
        val target = _profile.value ?: return
        viewModelScope.launch {
            friendsRepository.sendFriendRequest(target)
                .onSuccess { _feedback.value = "Friend request sent." }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    companion object {
        fun factory(
            targetUid: String,
            authRepository: AuthRepository,
            friendsRepository: FriendsRepository,
            chatRepository: ChatRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ProfileViewModel(targetUid, authRepository, friendsRepository, chatRepository) as T
        }
    }
}
