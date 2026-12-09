package com.rezwan.chat.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rezwan.chat.ui.components.ConfirmActionDialog
import com.rezwan.chat.ui.components.ErrorStateView
import com.rezwan.chat.ui.components.LoadingStateView
import com.rezwan.chat.ui.components.RezwanAvatar
import com.rezwan.chat.ui.viewmodel.ProfileViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendProfileScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    onOpenDirectChat: (String) -> Unit
) {
    val profile by viewModel.profile.collectAsState()
    val isFriend by viewModel.isFriend.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            isLoading -> LoadingStateView(modifier = Modifier.padding(innerPadding))
            profile == null -> ErrorStateView(
                message = "Could not load this user's profile.",
                onRetry = viewModel::loadProfile,
                modifier = Modifier.padding(innerPadding)
            )
            else -> {
                val user = profile!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    RezwanAvatar(
                        photoUrl = user.photoUrl,
                        displayName = user.displayName,
                        size = 104.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(user.displayName, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "@${user.handle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "About",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                user.bio.ifBlank { "No bio added yet." },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (isFriend) {
                        Button(
                            onClick = { viewModel.startChatWithFriend(onOpenDirectChat) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Message ${user.displayName}")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showRemoveConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Remove Friend", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Button(
                            onClick = viewModel::sendFriendRequest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Send Friend Request")
                        }
                    }
                }
            }
        }
    }

    if (showRemoveConfirm) {
        ConfirmActionDialog(
            title = "Remove Friend",
            message = "Remove ${profile?.displayName ?: "this user"} from your friends list?",
            confirmLabel = "Remove",
            isDestructive = true,
            onConfirm = {
                showRemoveConfirm = false
                viewModel.removeFriend(onBack)
            },
            onDismiss = { showRemoveConfirm = false }
        )
    }
}
