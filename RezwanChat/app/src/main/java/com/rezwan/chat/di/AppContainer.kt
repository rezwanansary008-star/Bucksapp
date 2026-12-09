package com.rezwan.chat.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.rezwan.chat.data.repository.AuthRepository
import com.rezwan.chat.data.repository.ChatRepository
import com.rezwan.chat.data.repository.FriendsRepository
import com.rezwan.chat.data.repository.GroupRepository
import com.rezwan.chat.data.repository.NotificationRepository
import com.rezwan.chat.data.repository.StatusRepository

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val firebaseAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }
    val messaging: FirebaseMessaging by lazy { FirebaseMessaging.getInstance() }

    val authRepository: AuthRepository by lazy {
        AuthRepository(appContext, firebaseAuth, firestore, storage, messaging)
    }

    val friendsRepository: FriendsRepository by lazy {
        FriendsRepository(firebaseAuth, firestore)
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepository(firebaseAuth, firestore)
    }

    val groupRepository: GroupRepository by lazy {
        GroupRepository(appContext, firebaseAuth, firestore, storage)
    }

    val statusRepository: StatusRepository by lazy {
        StatusRepository(appContext, firebaseAuth, firestore, storage, chatRepository)
    }

    val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(firebaseAuth, firestore)
    }
}
