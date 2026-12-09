package com.rezwan.chat.data.repository

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.rezwan.chat.data.model.FriendEdge
import com.rezwan.chat.data.model.GroupChat
import com.rezwan.chat.data.model.GroupMember
import com.rezwan.chat.data.model.GroupMessage
import com.rezwan.chat.data.model.GroupRole
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class GroupRepository(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage
) {
    fun observeGroups(uid: String): Flow<List<GroupChat>> = callbackFlow {
        val reg = firestore.collection("groups")
            .whereArrayContains("memberIds", uid)
            .orderBy("lastMessageAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val groups = snap?.documents?.mapNotNull { it.toObject(GroupChat::class.java) }.orEmpty()
                trySend(groups)
            }
        awaitClose { reg.remove() }
    }

    fun observeGroup(groupId: String): Flow<GroupChat?> = callbackFlow {
        val reg = firestore.collection("groups")
            .document(groupId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(GroupChat::class.java))
            }
        awaitClose { reg.remove() }
    }

    fun observeGroupMembers(groupId: String): Flow<List<GroupMember>> = callbackFlow {
        val reg = firestore.collection("groups")
            .document(groupId)
            .collection("members")
            .orderBy("displayName", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val members = snap?.documents?.mapNotNull { it.toObject(GroupMember::class.java) }.orEmpty()
                trySend(members)
            }
        awaitClose { reg.remove() }
    }

    fun observeGroupMessages(groupId: String): Flow<List<GroupMessage>> = callbackFlow {
        val reg = firestore.collection("groups")
            .document(groupId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(200)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val messages = snap?.documents?.mapNotNull { it.toObject(GroupMessage::class.java) }.orEmpty()
                trySend(messages)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createGroup(
        rawName: String,
        selectedFriends: List<FriendEdge>,
        coverUri: Uri?
    ): Result<String> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val name = ValidationUtils.sanitizeSingleLine(rawName, ValidationUtils.MAX_GROUP_NAME)
        require(name.length >= 2) { "Group name must be at least 2 characters." }

        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java) ?: error("Your profile is missing.")

        val groupRef = firestore.collection("groups").document()
        val groupId = groupRef.id

        val memberIds = (listOf(myUid) + selectedFriends.map { it.friendUid }).distinct().take(100)
        val adminIds = listOf(myUid)

        // Create group document first so Storage cross-service admin check succeeds
        val batch = firestore.batch()
        batch.set(
            groupRef,
            mapOf(
                "groupId" to groupId,
                "name" to name,
                "photoUrl" to "",
                "createdBy" to myUid,
                "memberIds" to memberIds,
                "adminIds" to adminIds,
                "lastMessage" to "${myProfile.displayName} created \"$name\"",
                "lastSenderName" to myProfile.displayName,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        batch.set(
            groupRef.collection("members").document(myUid),
            mapOf(
                "uid" to myUid,
                "displayName" to myProfile.displayName,
                "photoUrl" to myProfile.photoUrl,
                "role" to GroupRole.ADMIN.name,
                "joinedAt" to FieldValue.serverTimestamp(),
                "addedBy" to myUid
            )
        )

        selectedFriends.filter { it.friendUid != myUid }.forEach { friend ->
            batch.set(
                groupRef.collection("members").document(friend.friendUid),
                mapOf(
                    "uid" to friend.friendUid,
                    "displayName" to friend.displayName,
                    "photoUrl" to friend.photoUrl,
                    "role" to GroupRole.MEMBER.name,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "addedBy" to myUid
                )
            )
        }
        batch.commit().await()

        if (coverUri != null) {
            val photoUrl = uploadGroupPicture(groupId, coverUri)
            groupRef.update(
                mapOf(
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        groupId
    }

    suspend fun sendGroupMessage(groupId: String, rawText: String): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val text = ValidationUtils.sanitizeMultiline(rawText, ValidationUtils.MAX_MESSAGE)
        require(text.isNotBlank()) { "Message cannot be empty." }

        val myProfile = firestore.collection("user_profiles").document(myUid).get().await()
            .toObject(UserProfile::class.java)
        val senderName = myProfile?.displayName ?: auth.currentUser?.displayName ?: "Member"
        val senderPhoto = myProfile?.photoUrl.orEmpty()

        val groupRef = firestore.collection("groups").document(groupId)
        val msgRef = groupRef.collection("messages").document()

        val batch = firestore.batch()
        batch.set(
            msgRef,
            mapOf(
                "messageId" to msgRef.id,
                "senderId" to myUid,
                "senderName" to senderName,
                "senderPhotoUrl" to senderPhoto,
                "text" to text,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            groupRef,
            mapOf(
                "lastMessage" to text.take(2000),
                "lastSenderName" to senderName,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun updateGroupDetails(
        groupId: String,
        rawName: String,
        newPhotoUri: Uri?
    ): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val name = ValidationUtils.sanitizeSingleLine(rawName, ValidationUtils.MAX_GROUP_NAME)
        require(name.length >= 2) { "Group name must be at least 2 characters." }

        val groupRef = firestore.collection("groups").document(groupId)
        val group = groupRef.get().await().toObject(GroupChat::class.java)
            ?: error("Group not found.")
        require(group.isAdmin(myUid)) { "Only group admins can update group details." }

        val photoUrl = if (newPhotoUri != null) uploadGroupPicture(groupId, newPhotoUri) else group.photoUrl
        groupRef.update(
            mapOf(
                "name" to name,
                "photoUrl" to photoUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun addMember(groupId: String, friend: FriendEdge): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val groupRef = firestore.collection("groups").document(groupId)
        val group = groupRef.get().await().toObject(GroupChat::class.java)
            ?: error("Group not found.")
        require(group.isAdmin(myUid)) { "Only admins can add members." }
        require(!group.memberIds.contains(friend.friendUid)) { "${friend.displayName} is already in this group." }

        val updatedMembers = (group.memberIds + friend.friendUid).distinct()
        val batch = firestore.batch()
        batch.update(
            groupRef,
            mapOf(
                "memberIds" to updatedMembers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            groupRef.collection("members").document(friend.friendUid),
            mapOf(
                "uid" to friend.friendUid,
                "displayName" to friend.displayName,
                "photoUrl" to friend.photoUrl,
                "role" to GroupRole.MEMBER.name,
                "joinedAt" to FieldValue.serverTimestamp(),
                "addedBy" to myUid
            )
        )
        batch.commit().await()
    }

    suspend fun setMemberRole(groupId: String, targetUid: String, role: GroupRole): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val groupRef = firestore.collection("groups").document(groupId)
        val group = groupRef.get().await().toObject(GroupChat::class.java)
            ?: error("Group not found.")
        require(group.isAdmin(myUid)) { "Only admins can change member roles." }

        val updatedAdmins = when (role) {
            GroupRole.ADMIN -> (group.adminIds + targetUid).distinct()
            GroupRole.MEMBER -> {
                val filtered = group.adminIds.filterNot { it == targetUid }
                require(filtered.isNotEmpty()) { "A group must have at least one admin." }
                filtered
            }
        }

        val batch = firestore.batch()
        batch.update(
            groupRef,
            mapOf(
                "adminIds" to updatedAdmins,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            groupRef.collection("members").document(targetUid),
            mapOf("role" to role.name)
        )
        batch.commit().await()
    }

    suspend fun removeMember(groupId: String, targetUid: String): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val groupRef = firestore.collection("groups").document(groupId)
        val group = groupRef.get().await().toObject(GroupChat::class.java)
            ?: error("Group not found.")
        require(group.isAdmin(myUid)) { "Only admins can remove members." }
        require(targetUid != myUid) { "Use Leave Group to remove yourself." }

        val updatedMembers = group.memberIds.filterNot { it == targetUid }
        val updatedAdmins = group.adminIds.filterNot { it == targetUid }
        require(updatedAdmins.isNotEmpty()) { "Group must keep at least one admin." }

        val batch = firestore.batch()
        batch.update(
            groupRef,
            mapOf(
                "memberIds" to updatedMembers,
                "adminIds" to updatedAdmins,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.delete(groupRef.collection("members").document(targetUid))
        batch.commit().await()
    }

    suspend fun leaveGroup(groupId: String): Result<Unit> = runCatching {
        val myUid = auth.currentUser?.uid ?: error("Not signed in.")
        val groupRef = firestore.collection("groups").document(groupId)
        val group = groupRef.get().await().toObject(GroupChat::class.java)
            ?: error("Group not found.")

        val remainingMembers = group.memberIds.filterNot { it == myUid }
        val remainingAdmins = group.adminIds.filterNot { it == myUid }
        if (remainingMembers.isNotEmpty() && remainingAdmins.isEmpty()) {
            error("Promote another member to admin before leaving this group.")
        }

        val batch = firestore.batch()
        batch.update(
            groupRef,
            mapOf(
                "memberIds" to remainingMembers,
                "adminIds" to remainingAdmins,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.delete(groupRef.collection("members").document(myUid))
        batch.commit().await()
    }

    private suspend fun uploadGroupPicture(groupId: String, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty()
        require(mime.startsWith("image/")) { "Selected file must be an image." }
        val ref = storage.reference.child("group_pictures/$groupId/cover_${System.currentTimeMillis()}.jpg")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString().take(1024)
    }
}
