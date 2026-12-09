package com.rezwan.chat.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.rezwan.chat.data.model.FriendEdge
import com.rezwan.chat.data.model.FriendRequest
import com.rezwan.chat.data.model.FriendRequestStatus
import com.rezwan.chat.data.model.NotificationType
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

class FriendsRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    fun observeFriends(uid: String): Flow<List<FriendEdge>> = callbackFlow {
        val reg = firestore.collection("users_friends")
            .document(uid)
            .collection("friends")
            .orderBy("displayName", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { it.toObject(FriendEdge::class.java) }.orEmpty()
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeIncomingRequests(uid: String): Flow<List<FriendRequest>> = callbackFlow {
        val reg = firestore.collection("friend_requests")
            .whereEqualTo("toUid", uid)
            .whereEqualTo("status", FriendRequestStatus.PENDING.name)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(FriendRequest::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeOutgoingRequests(uid: String): Flow<List<FriendRequest>> = callbackFlow {
        val reg = firestore.collection("friend_requests")
            .whereEqualTo("fromUid", uid)
            .whereEqualTo("status", FriendRequestStatus.PENDING.name)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(FriendRequest::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun searchUsers(queryInput: String): Result<List<UserProfile>> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val raw = queryInput.trim()
        require(raw.length >= 2) { "Enter at least 2 characters to search." }

        val results = linkedMapOf<String, UserProfile>()

        // 1. Exact email lookup via SHA-256 hash (keeps raw emails private)
        if (ValidationUtils.isValidEmail(raw)) {
            val hash = ValidationUtils.sha256Email(raw)
            val lookup = firestore.collection("email_lookup").document(hash).get().await()
            val foundUid = lookup.getString("uid")
            if (!foundUid.isNullOrBlank() && foundUid != myUid) {
                firestore.collection("user_profiles").document(foundUid).get().await()
                    .toObject(UserProfile::class.java)
                    ?.let { results[it.uid] = it }
            }
        }

        // 2. Prefix search on handle
        val handleQuery = ValidationUtils.sanitizeHandle(raw)
        if (handleQuery.length >= 2) {
            val handleSnap = firestore.collection("user_profiles")
                .whereGreaterThanOrEqualTo("handle", handleQuery)
                .whereLessThanOrEqualTo("handle", handleQuery + "\uf8ff")
                .limit(15)
                .get()
                .await()
            handleSnap.documents.mapNotNull { it.toObject(UserProfile::class.java) }
                .filter { it.uid != myUid }
                .forEach { results[it.uid] = it }
        }

        // 3. Prefix search on displayNameLower
        val lowerName = raw.lowercase(Locale.US)
        val nameSnap = firestore.collection("user_profiles")
            .whereGreaterThanOrEqualTo("displayNameLower", lowerName)
            .whereLessThanOrEqualTo("displayNameLower", lowerName + "\uf8ff")
            .limit(15)
            .get()
            .await()
        nameSnap.documents.mapNotNull { it.toObject(UserProfile::class.java) }
            .filter { it.uid != myUid }
            .forEach { results[it.uid] = it }

        results.values.toList()
    }

    suspend fun isFriend(friendUid: String): Boolean {
        val myUid = auth.currentUser?.uid ?: return false
        return firestore.collection("users_friends")
            .document(myUid)
            .collection("friends")
            .document(friendUid)
            .get()
            .await()
            .exists()
    }

    suspend fun sendFriendRequest(target: UserProfile): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        require(target.uid != myUid) { "You cannot add yourself as a friend." }

        if (isFriend(target.uid)) {
            error("You are already friends with ${target.displayName}.")
        }

        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java)
            ?: error("Your profile is not ready yet.")

        val requestId = "${myUid}_${target.uid}"
        val reverseRequestId = "${target.uid}_${myUid}"

        val reverseSnap = firestore.collection("friend_requests").document(reverseRequestId).get().await()
        if (reverseSnap.exists() && reverseSnap.getString("status") == FriendRequestStatus.PENDING.name) {
            val reverseReq = reverseSnap.toObject(FriendRequest::class.java)
            if (reverseReq != null) {
                acceptFriendRequest(reverseReq).getOrThrow()
                return@runCatching
            }
        }

        val batch = firestore.batch()
        val reqRef = firestore.collection("friend_requests").document(requestId)
        batch.set(
            reqRef,
            mapOf(
                "requestId" to requestId,
                "fromUid" to myUid,
                "toUid" to target.uid,
                "fromName" to myProfile.displayName,
                "fromPhotoUrl" to myProfile.photoUrl,
                "toName" to target.displayName,
                "toPhotoUrl" to target.photoUrl,
                "status" to FriendRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val notifRef = firestore.collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "notificationId" to notifRef.id,
                "recipientId" to target.uid,
                "senderId" to myUid,
                "senderName" to myProfile.displayName,
                "senderPhotoUrl" to myProfile.photoUrl,
                "type" to NotificationType.FRIEND_REQUEST.name,
                "title" to "New Friend Request",
                "body" to "${myProfile.displayName} wants to connect on Rezwan Chat.",
                "targetId" to requestId,
                "isRead" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        batch.commit().await()
    }

    suspend fun acceptFriendRequest(request: FriendRequest): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        require(request.toUid == myUid) { "Only the recipient can accept this request." }

        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Profile missing.")
        val fromProfile = firestore.collection("user_profiles").document(request.fromUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Sender profile not found.")

        val batch = firestore.batch()
        val reqRef = firestore.collection("friend_requests").document(request.requestId)
        batch.update(
            reqRef,
            mapOf(
                "status" to FriendRequestStatus.ACCEPTED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val myFriendRef = firestore.collection("users_friends").document(myUid)
            .collection("friends").document(fromProfile.uid)
        batch.set(
            myFriendRef,
            mapOf(
                "friendUid" to fromProfile.uid,
                "displayName" to fromProfile.displayName,
                "handle" to fromProfile.handle,
                "photoUrl" to fromProfile.photoUrl,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        val theirFriendRef = firestore.collection("users_friends").document(fromProfile.uid)
            .collection("friends").document(myUid)
        batch.set(
            theirFriendRef,
            mapOf(
                "friendUid" to myUid,
                "displayName" to myProfile.displayName,
                "handle" to myProfile.handle,
                "photoUrl" to myProfile.photoUrl,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        batch.commit().await()
    }

    suspend fun declineFriendRequest(requestId: String): Result<Unit> = runCatching {
        firestore.collection("friend_requests").document(requestId)
            .update(
                mapOf(
                    "status" to FriendRequestStatus.DECLINED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val batch = firestore.batch()
        batch.delete(
            firestore.collection("users_friends").document(myUid)
                .collection("friends").document(friendUid)
        )
        batch.delete(
            firestore.collection("users_friends").document(friendUid)
                .collection("friends").document(myUid)
        )
        batch.commit().await()
    }
}
