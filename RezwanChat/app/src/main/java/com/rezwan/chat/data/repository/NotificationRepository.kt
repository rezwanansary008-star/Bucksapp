package com.rezwan.chat.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.rezwan.chat.data.model.AppNotification
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class NotificationRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    fun observeNotifications(uid: String): Flow<List<AppNotification>> = callbackFlow {
        val reg = firestore.collection("notifications")
            .whereEqualTo("recipientId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(AppNotification::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun markRead(notificationId: String) {
        if (auth.currentUser == null) return
        runCatching {
            firestore.collection("notifications")
                .document(notificationId)
                .update("isRead", true)
                .await()
        }
    }
}
