package com.rezwan.chat.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rezwan.chat.data.model.FriendEdge
import com.rezwan.chat.data.model.GroupChat
import com.rezwan.chat.data.model.GroupMember
import com.rezwan.chat.data.model.GroupMessage
import com.rezwan.chat.data.model.GroupRole
import com.rezwan.chat.data.repository.FriendsRepository
import com.rezwan.chat.data.repository.GroupRepository
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GroupViewModel(
    private val myUid: String,
    private val groupId: String,
    private val groupRepository: GroupRepository,
    friendsRepository: FriendsRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val group: StateFlow<GroupChat?> = if (groupId.isNotBlank()) {
        groupRepository.observeGroup(groupId)
            .catch { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    } else {
        MutableStateFlow(null)
    }

    val members: StateFlow<List<GroupMember>> = if (groupId.isNotBlank()) {
        groupRepository.observeGroupMembers(groupId)
            .catch { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val messages: StateFlow<List<GroupMessage>> = if (groupId.isNotBlank()) {
        groupRepository.observeGroupMessages(groupId)
            .catch { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val friends: StateFlow<List<FriendEdge>> = friendsRepository.observeFriends(myUid)
        .catch { /* non-blocking */ }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun createGroup(name: String, selectedFriends: List<FriendEdge>, coverUri: Uri?, onCreated: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            groupRepository.createGroup(name, selectedFriends, coverUri)
                .onSuccess { newId -> onCreated(newId) }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isBusy.value = false
        }
    }

    fun sendMessage(text: String, onSent: () -> Unit) {
        if (groupId.isBlank() || _isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            groupRepository.sendGroupMessage(groupId, text)
                .onSuccess { onSent() }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isBusy.value = false
        }
    }

    fun updateGroupDetails(name: String, newCoverUri: Uri?) {
        if (groupId.isBlank() || _isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            groupRepository.updateGroupDetails(groupId, name, newCoverUri)
                .onSuccess { _feedback.value = "Group details updated." }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
            _isBusy.value = false
        }
    }

    fun addMember(friend: FriendEdge) {
        if (groupId.isBlank()) return
        viewModelScope.launch {
            groupRepository.addMember(groupId, friend)
                .onSuccess { _feedback.value = "${friend.displayName} added to group." }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun setMemberRole(targetUid: String, role: GroupRole) {
        if (groupId.isBlank()) return
        viewModelScope.launch {
            groupRepository.setMemberRole(groupId, targetUid, role)
                .onSuccess {
                    _feedback.value = if (role == GroupRole.ADMIN) {
                        "Promoted to group admin."
                    } else {
                        "Changed role to member."
                    }
                }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun removeMember(targetUid: String) {
        if (groupId.isBlank()) return
        viewModelScope.launch {
            groupRepository.removeMember(groupId, targetUid)
                .onSuccess { _feedback.value = "Member removed." }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun leaveGroup(onLeft: () -> Unit) {
        if (groupId.isBlank()) return
        viewModelScope.launch {
            groupRepository.leaveGroup(groupId)
                .onSuccess { onLeft() }
                .onFailure { _feedback.value = ValidationUtils.friendlyFirebaseError(it) }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    companion object {
        fun factory(
            myUid: String,
            groupId: String,
            groupRepository: GroupRepository,
            friendsRepository: FriendsRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GroupViewModel(myUid, groupId, groupRepository, friendsRepository) as T
        }
    }
}
