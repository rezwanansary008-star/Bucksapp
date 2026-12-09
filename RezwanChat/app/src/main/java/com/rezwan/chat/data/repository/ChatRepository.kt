package com.rezwan.chat.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.rezwan.chat.data.model.DirectChat
import com.rezwan.chat.data.model.DirectMessage
import com.rezwan.chat.data.model.DirectMessageType
import com.rezwan.chat.data.model.NotificationType
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    fun observeDirectChats(uid: String): Flow<List<DirectChat>> = callbackFlow {
        val reg = firestore.collection("direct_chats")
            .whereArrayContains("participantIds", uid)
            .orderBy("lastMessageAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val chats = snap?.documents?.mapNotNull { it.toObject(DirectChat::class.java) }.orEmpty()
                trySend(chats)
            }
        awaitClose { reg.remove() }
    }

    fun observeMessages(chatId: String): Flow<List<DirectMessage>> = callbackFlow {
        val reg = firestore.collection("direct_chats")
            .document(chatId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(200)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(DirectMessage::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun getOrCreateDirectChat(friendUid: String): Result<DirectChat> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val chatId = ValidationUtils.deterministicChatId(myUid, friendUid)
        val chatRef = firestore.collection("direct_chats").document(chatId)
        val existingSnap = chatRef.get().await()
        if (existingSnap.exists()) {
            return@runCatching existingSnap.toObject(DirectChat::class.java)
                ?: error("Unable to read chat.")
        }

        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Your profile is missing.")
        val friendProfile = firestore.collection("user_profiles").document(friendUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Friend profile not found.")

        val participants = listOf(myUid, friendUid).sorted()
        val data = mapOf(
            "chatId" to chatId,
            "participantIds" to participants,
            "participantNames" to mapOf(
                myUid to myProfile.displayName,
                friendUid to friendProfile.displayName
            ),
            "participantPhotos" to mapOf(
                myUid to myProfile.photoUrl,
                friendUid to friendProfile.photoUrl
            ),
            "lastMessage" to "",
            "lastSenderId" to "",
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        chatRef.set(data).await()
        chatRef.get().await().toObject(DirectChat::class.java)
            ?: DirectChat(chatId = chatId, participantIds = participants)
    }

    suspend fun sendMessage(
        chatId: String,
        rawText: String,
        type: DirectMessageType = DirectMessageType.TEXT,
        statusId: String = "",
        statusPreview: String = "",
        sendNotification: Boolean = true
    ): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val text = ValidationUtils.sanitizeMultiline(rawText, ValidationUtils.MAX_MESSAGE)
        require(text.isNotBlank()) { "Message cannot be empty." }

        val chatRef = firestore.collection("direct_chats").document(chatId)
        val chat = chatRef.get().await().toObject(DirectChat::class.java)
            ?: error("Conversation not found.")
        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java)
        val senderName = myProfile?.displayName ?: auth.currentUser?.displayName ?: "User"
        val senderPhoto = myProfile?.photoUrl.orEmpty()
        val recipientId = chat.otherParticipantId(myUid)

        val msgRef = chatRef.collection("messages").document()
        val batch = firestore.batch()
        batch.set(
            msgRef,
            mapOf(
                "messageId" to msgRef.id,
                "senderId" to myUid,
                "senderName" to senderName,
                "text" to text,
                "type" to type.name,
                "statusId" to statusId.take(128),
                "statusPreview" to statusPreview.take(200),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            chatRef,
            mapOf(
                "lastMessage" to text.take(2000),
                "lastSenderId" to myUid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (sendNotification && recipientId.isNotBlank() && recipientId != myUid) {
            val notifRef = firestore.collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "notificationId" to notifRef.id,
                    "recipientId" to recipientId,
                    "senderId" to myUid,
                    "senderName" to senderName,
                    "senderPhotoUrl" to senderPhoto,
                    "type" to NotificationType.CHAT_MESSAGE.name,
                    "title" to senderName,
                    "body" to text.take(200),
                    "targetId" to chatId,
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }
}
