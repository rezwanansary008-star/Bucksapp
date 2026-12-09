package com.rezwan.chat.data.model

import com.google.firebase.Timestamp

data class UserProfile(
    val uid: String = "",
    val handle: String = "",
    val displayName: String = "",
    val displayNameLower: String = "",
    val photoUrl: String = "",
    val bio: String = "",
    val updatedAt: Timestamp? = null
)

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

data class FriendRequest(
    val requestId: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromName: String = "",
    val fromPhotoUrl: String = "",
    val toName: String = "",
    val toPhotoUrl: String = "",
    val status: FriendRequestStatus = FriendRequestStatus.PENDING,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class FriendEdge(
    val friendUid: String = "",
    val displayName: String = "",
    val handle: String = "",
    val photoUrl: String = "",
    val createdAt: Timestamp? = null
)

data class DirectChat(
    val chatId: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val lastMessageAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun otherParticipantId(currentUid: String): String =
        participantIds.firstOrNull { it != currentUid }.orEmpty()

    fun otherParticipantName(currentUid: String): String =
        participantNames[otherParticipantId(currentUid)].orEmpty().ifBlank { "Friend" }

    fun otherParticipantPhoto(currentUid: String): String =
        participantPhotos[otherParticipantId(currentUid)].orEmpty()
}

enum class DirectMessageType {
    TEXT,
    STATUS_REPLY
}

data class DirectMessage(
    val messageId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: DirectMessageType = DirectMessageType.TEXT,
    val statusId: String = "",
    val statusPreview: String = "",
    val createdAt: Timestamp? = null
)

enum class GroupRole {
    ADMIN,
    MEMBER
}

data class GroupChat(
    val groupId: String = "",
    val name: String = "",
    val photoUrl: String = "",
    val createdBy: String = "",
    val memberIds: List<String> = emptyList(),
    val adminIds: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderName: String = "",
    val lastMessageAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun isAdmin(uid: String): Boolean = adminIds.contains(uid)
}

data class GroupMember(
    val uid: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: GroupRole = GroupRole.MEMBER,
    val joinedAt: Timestamp? = null,
    val addedBy: String = ""
)

data class GroupMessage(
    val messageId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)

enum class StatusType {
    TEXT,
    IMAGE
}

data class StatusUpdate(
    val statusId: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerPhotoUrl: String = "",
    val type: StatusType = StatusType.TEXT,
    val text: String = "",
    val imageUrl: String = "",
    val backgroundColorHex: String = "#0E4D64",
    val visibleToIds: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAt?.toDate()?.time ?: return true
        return exp <= nowMillis
    }
}

data class StatusResponse(
    val responseId: String = "",
    val statusId: String = "",
    val responderId: String = "",
    val responderName: String = "",
    val responderPhotoUrl: String = "",
    val emoji: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)

enum class NotificationType {
    STATUS_REACTION,
    STATUS_REPLY,
    FRIEND_REQUEST,
    CHAT_MESSAGE
}

data class AppNotification(
    val notificationId: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String = "",
    val type: NotificationType = NotificationType.CHAT_MESSAGE,
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val isRead: Boolean = false,
    val createdAt: Timestamp? = null
)
