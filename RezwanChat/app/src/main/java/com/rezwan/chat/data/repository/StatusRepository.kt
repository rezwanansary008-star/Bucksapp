package com.rezwan.chat.data.repository

import android.content.Context
import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.rezwan.chat.data.model.DirectMessageType
import com.rezwan.chat.data.model.NotificationType
import com.rezwan.chat.data.model.StatusResponse
import com.rezwan.chat.data.model.StatusType
import com.rezwan.chat.data.model.StatusUpdate
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit

class StatusRepository(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val chatRepository: ChatRepository
) {
    fun observeActiveStatuses(uid: String): Flow<List<StatusUpdate>> = callbackFlow {
        val reg = firestore.collection("statuses")
            .whereArrayContains("visibleToIds", uid)
            .orderBy("expiresAt", Query.Direction.ASCENDING)
            .limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val now = System.currentTimeMillis()
                val items = snap?.documents
                    ?.mapNotNull { it.toObject(StatusUpdate::class.java) }
                    ?.filter { !it.isExpired(now) }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeStatus(statusId: String): Flow<StatusUpdate?> = callbackFlow {
        val reg = firestore.collection("statuses")
            .document(statusId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(StatusUpdate::class.java))
            }
        awaitClose { reg.remove() }
    }

    fun observeStatusResponses(statusId: String): Flow<List<StatusResponse>> = callbackFlow {
        val reg = firestore.collection("statuses")
            .document(statusId)
            .collection("responses")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(StatusResponse::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun postTextStatus(rawText: String, backgroundColorHex: String): Result<Unit> = runCatching {
        val text = ValidationUtils.sanitizeMultiline(rawText, ValidationUtils.MAX_STATUS_TEXT)
        require(text.isNotBlank()) { "Status text cannot be empty." }
        createStatus(
            type = StatusType.TEXT,
            text = text,
            imageUri = null,
            backgroundColorHex = backgroundColorHex
        )
    }

    suspend fun postPhotoStatus(imageUri: Uri, rawCaption: String): Result<Unit> = runCatching {
        val caption = ValidationUtils.sanitizeMultiline(rawCaption, ValidationUtils.MAX_STATUS_TEXT)
        createStatus(
            type = StatusType.IMAGE,
            text = caption,
            imageUri = imageUri,
            backgroundColorHex = "#0B131E"
        )
    }

    private suspend fun createStatus(
        type: StatusType,
        text: String,
        imageUri: Uri?,
        backgroundColorHex: String
    ) {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Profile not ready.")

        val friendsSnap = firestore.collection("users_friends")
            .document(myUid)
            .collection("friends")
            .limit(199)
            .get()
            .await()
        val visibleTo = (listOf(myUid) + friendsSnap.documents.map { it.id }).distinct().take(200)

        val statusRef = firestore.collection("statuses").document()
        val imageUrl = if (imageUri != null) uploadStatusImage(myUid, statusRef.id, imageUri) else ""
        val expiresAt = Timestamp(
            Date(System.currentTimeMillis() + TimeUnit.HOURS.toMillis(ValidationUtils.STATUS_EXPIRY_HOURS))
        )

        statusRef.set(
            mapOf(
                "statusId" to statusRef.id,
                "ownerId" to myUid,
                "ownerName" to myProfile.displayName,
                "ownerPhotoUrl" to myProfile.photoUrl,
                "type" to type.name,
                "text" to text,
                "imageUrl" to imageUrl,
                "backgroundColorHex" to backgroundColorHex.take(16),
                "visibleToIds" to visibleTo,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt
            )
        ).await()
    }

    suspend fun respondToStatus(
        status: StatusUpdate,
        emoji: String,
        rawReplyText: String
    ): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        require(status.ownerId != myUid) { "You cannot reply to your own status." }
        require(!status.isExpired()) { "This status has expired." }

        val cleanEmoji = emoji.trim().take(16)
        val cleanText = ValidationUtils.sanitizeMultiline(rawReplyText, ValidationUtils.MAX_STATUS_TEXT)
        require(cleanEmoji.isNotEmpty() || cleanText.isNotEmpty()) {
            "Choose an emoji reaction or type a message."
        }

        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Profile not found.")

        val statusRef = firestore.collection("statuses").document(status.statusId)
        val responseRef = statusRef.collection("responses").document()
        val notifRef = firestore.collection("notifications").document()

        val summaryBody = when {
            cleanEmoji.isNotEmpty() && cleanText.isNotEmpty() -> "$cleanEmoji $cleanText"
            cleanEmoji.isNotEmpty() -> "Reacted $cleanEmoji to your status"
            else -> cleanText
        }

        val batch = firestore.batch()
        batch.set(
            responseRef,
            mapOf(
                "responseId" to responseRef.id,
                "statusId" to status.statusId,
                "responderId" to myUid,
                "responderName" to myProfile.displayName,
                "responderPhotoUrl" to myProfile.photoUrl,
                "emoji" to cleanEmoji,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            notifRef,
            mapOf(
                "notificationId" to notifRef.id,
                "recipientId" to status.ownerId,
                "senderId" to myUid,
                "senderName" to myProfile.displayName,
                "senderPhotoUrl" to myProfile.photoUrl,
                "type" to if (cleanText.isNotEmpty()) {
                    NotificationType.STATUS_REPLY.name
                } else {
                    NotificationType.STATUS_REACTION.name
                },
                "title" to "${myProfile.displayName} responded to your status",
                "body" to summaryBody.take(300),
                "targetId" to status.statusId,
                "isRead" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        // Also deliver as a private 1:1 message to the status owner with status preview context
        val preview = status.text.ifBlank { "Photo status" }.take(120)
        val dmBody = when {
            cleanEmoji.isNotEmpty() && cleanText.isNotEmpty() -> "$cleanEmoji $cleanText"
            cleanEmoji.isNotEmpty() -> "Reacted $cleanEmoji to your status"
            else -> cleanText
        }
        val chatResult = chatRepository.getOrCreateDirectChat(status.ownerId)
        chatResult.getOrNull()?.let { chat ->
            chatRepository.sendMessage(
                chatId = chat.chatId,
                rawText = dmBody,
                type = DirectMessageType.STATUS_REPLY,
                statusId = status.statusId,
                statusPreview = preview,
                sendNotification = false
            )
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> = runCatching {
        firestore.collection("statuses").document(statusId).delete().await()
    }

    private suspend fun uploadStatusImage(uid: String, statusId: String, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty()
        require(mime.startsWith("image/")) { "Selected file must be an image." }
        val ref = storage.reference.child("status_media/$uid/${statusId}.jpg")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString().take(1024)
    }
}
