package com.rezwan.chat.data.repository

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

class AuthRepository(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val messaging: FirebaseMessaging
) {
    private val credentialManager by lazy { CredentialManager.create(context) }

    fun observeAuthUser(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val registration = firestore.collection("user_profiles")
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObject(UserProfile::class.java))
            }
        awaitClose { registration.remove() }
    }

    suspend fun getProfile(uid: String): UserProfile? {
        val snap = firestore.collection("user_profiles").document(uid).get().await()
        return snap.toObject(UserProfile::class.java)
    }

    suspend fun signInWithGoogle(activity: Activity): Result<UserProfile> = runCatching {
        val webClientResId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        val webClientId = if (webClientResId != 0) context.getString(webClientResId) else ""
        if (webClientId.isBlank() || webClientId.startsWith("REPLACE_WITH_")) {
            error("Firebase Google Sign-In is not configured yet. Enable Google Sign-In in Firebase Console, place app/google-services.json, and rebuild.")
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            error("Unsupported Google credential returned.")
        }

        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val authResult = auth.signInWithCredential(firebaseCred).await()
        val firebaseUser = authResult.user ?: error("Sign-in succeeded but user account is unavailable.")

        upsertUserOnSignIn(firebaseUser)
    }

    private suspend fun upsertUserOnSignIn(user: FirebaseUser): UserProfile {
        val uid = user.uid
        val profileRef = firestore.collection("user_profiles").document(uid)
        val privateRef = firestore.collection("users_private").document(uid)

        val existingProfileSnap = profileRef.get().await()
        val existingPrivateSnap = privateRef.get().await()

        val existingProfile = existingProfileSnap.toObject(UserProfile::class.java)
        val displayName = ValidationUtils.sanitizeSingleLine(
            existingProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName
                ?: "Rezwan User",
            ValidationUtils.MAX_DISPLAY_NAME
        ).ifBlank { "Rezwan User" }

        val handle = existingProfile?.handle?.takeIf { it.length >= 2 }
            ?: ValidationUtils.deriveHandle(user.email, displayName, uid)
        val photoUrl = existingProfile?.photoUrl?.takeIf { it.isNotBlank() }
            ?: user.photoUrl?.toString()?.take(1024).orEmpty()
        val bio = existingProfile?.bio ?: "Hey there! Using Rezwan Chat."

        val fcmToken = runCatching { messaging.token.await() }.getOrDefault("").take(512)
        val email = user.email.orEmpty().trim().take(254)

        val batch = firestore.batch()
        batch.set(
            profileRef,
            mapOf(
                "uid" to uid,
                "handle" to handle,
                "displayName" to displayName,
                "displayNameLower" to displayName.lowercase(Locale.US),
                "photoUrl" to photoUrl,
                "bio" to bio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        if (existingPrivateSnap.exists()) {
            batch.update(
                privateRef,
                mapOf(
                    "email" to email,
                    "fcmToken" to fcmToken,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                privateRef,
                mapOf(
                    "uid" to uid,
                    "email" to email,
                    "fcmToken" to fcmToken,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (email.isNotBlank()) {
            val emailHash = ValidationUtils.sha256Email(email)
            batch.set(
                firestore.collection("email_lookup").document(emailHash),
                mapOf(
                    "uid" to uid,
                    "handle" to handle,
                    "displayName" to displayName
                )
            )
        }

        batch.commit().await()
        return profileRef.get().await().toObject(UserProfile::class.java)
            ?: UserProfile(
                uid = uid,
                handle = handle,
                displayName = displayName,
                displayNameLower = displayName.lowercase(Locale.US),
                photoUrl = photoUrl,
                bio = bio
            )
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        newAvatarUri: Uri?,
        removeAvatar: Boolean = false
    ): Result<UserProfile> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Not signed in.")
        val sanitizedName = ValidationUtils.sanitizeSingleLine(displayName, ValidationUtils.MAX_DISPLAY_NAME)
        require(sanitizedName.isNotBlank()) { "Display name cannot be empty." }
        val sanitizedBio = ValidationUtils.sanitizeSingleLine(bio, ValidationUtils.MAX_BIO)

        val profileRef = firestore.collection("user_profiles").document(uid)
        val current = profileRef.get().await().toObject(UserProfile::class.java)
            ?: error("Profile not found.")

        val finalPhotoUrl = when {
            removeAvatar -> ""
            newAvatarUri != null -> uploadProfilePicture(uid, newAvatarUri)
            else -> current.photoUrl
        }

        profileRef.update(
            mapOf(
                "displayName" to sanitizedName,
                "displayNameLower" to sanitizedName.lowercase(Locale.US),
                "bio" to sanitizedBio,
                "photoUrl" to finalPhotoUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val email = auth.currentUser?.email.orEmpty().trim()
        if (email.isNotBlank()) {
            firestore.collection("email_lookup")
                .document(ValidationUtils.sha256Email(email))
                .set(
                    mapOf(
                        "uid" to uid,
                        "handle" to current.handle,
                        "displayName" to sanitizedName
                    )
                ).await()
        }

        profileRef.get().await().toObject(UserProfile::class.java)
            ?: current.copy(displayName = sanitizedName, bio = sanitizedBio, photoUrl = finalPhotoUrl)
    }

    private suspend fun uploadProfilePicture(uid: String, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty()
        require(mime.startsWith("image/")) { "Selected file must be an image." }
        val ref = storage.reference.child("profile_pictures/$uid/avatar_${System.currentTimeMillis()}.jpg")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString().take(1024)
    }

    suspend fun signOut() {
        auth.signOut()
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
