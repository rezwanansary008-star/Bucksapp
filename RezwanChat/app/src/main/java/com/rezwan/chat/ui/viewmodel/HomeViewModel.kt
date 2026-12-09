package com.rezwan.chat.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rezwan.chat.data.model.AppNotification
import com.rezwan.chat.data.model.DirectChat
import com.rezwan.chat.data.model.FriendEdge
import com.rezwan.chat.data.model.FriendRequest
import com.rezwan.chat.data.model.GroupChat
import com.rezwan.chat.data.model.StatusUpdate
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.data.repository.ChatRepository
import com.rezwan.chat.data.repository.FriendsRepository
import com.rezwan.chat.data.repository.GroupRepository
import com.rezwan.chat.data.repository.NotificationRepository
import com.rezwan.chat.data.repository.StatusRepository
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val uid: String,
    private val friendsRepository: FriendsRepository,
    private val chatRepository: ChatRepository,
    private val groupRepository: GroupRepository,
    private val statusRepository: StatusRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<UserProfile>>(emptyList())
    val searchResults: StateFlow<List<UserProfile>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    val directChats: StateFlow<List<DirectChat>> = chatRepository.observeDirectChats(uid)
        .catch { _streamError.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val friends: StateFlow<List<FriendEdge>> = friendsRepository.observeFriends(uid)
        .catch { _streamError.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incomingRequests: StateFlow<List<FriendRequest>> = friendsRepository.observeIncomingRequests(uid)
        .catch { _streamError.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val outgoingRequests: StateFlow<List<FriendRequest>> = friendsRepository.observeOutgoingRequests(uid)
        .catch { /* non-blocking */ }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val groups: StateFlow<List<GroupChat>> = groupRepository.observeGroups(uid)
        .catch { _streamError.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val statuses: StateFlow<List<StatusUpdate>> = statusRepository.observeActiveStatuses(uid)
        .catch { _streamError.value = ValidationUtils.friendlyFirebaseError(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = notificationRepository.observeNotifications(uid)
        .catch { /* non-blocking */ }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
        }
    }

    fun searchUsers() {
        val q = _searchQuery.value.trim()
        if (q.length < 2) {
            _feedback.value = "Type at least 2 characters (name, @handle, or exact email)."
            return
        }
        viewModelScope.launch {
            _isSearching.value = true
            friendsRepository.searchUsers(q)
                .onSuccess { _searchResults.value = it }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isSearching.value = false
        }
    }

    fun sendFriendRequest(target: UserProfile) {
        viewModelScope.launch {
            friendsRepository.sendFriendRequest(target)
                .onSuccess { _feedback.value = "Friend request sent to ${target.displayName}." }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun acceptRequest(request: FriendRequest) {
        viewModelScope.launch {
            friendsRepository.acceptFriendRequest(request)
                .onSuccess { _feedback.value = "${request.fromName} added to your friends." }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun declineRequest(requestId: String) {
        viewModelScope.launch {
            friendsRepository.declineFriendRequest(requestId)
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun startChatWithFriend(friendUid: String, onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            chatRepository.getOrCreateDirectChat(friendUid)
                .onSuccess { onChatReady(it.chatId) }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            notificationRepository.markRead(notificationId)
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    companion object {
        fun factory(
            uid: String,
            friendsRepository: FriendsRepository,
            chatRepository: ChatRepository,
            groupRepository: GroupRepository,
            statusRepository: StatusRepository,
            notificationRepository: NotificationRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(
                uid,
                friendsRepository,
                chatRepository,
                groupRepository,
                statusRepository,
                notificationRepository
            ) as T
        }
    }
}
