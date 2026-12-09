package com.rezwan.chat.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.rezwan.chat.data.model.GroupRole
import com.rezwan.chat.ui.components.ConfirmActionDialog
import com.rezwan.chat.ui.components.LoadingStateView
import com.rezwan.chat.ui.components.RezwanAvatar
import com.rezwan.chat.ui.viewmodel.GroupViewModel
import com.rezwan.chat.util.ValidationUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupProfileScreen(
    myUid: String,
    viewModel: GroupViewModel,
    onBack: () -> Unit,
    onLeftGroup: () -> Unit
) {
    val group by viewModel.group.collectAsState()
    val members by viewModel.members.collectAsState()
    val friends by viewModel.friends.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val feedback by viewModel.feedback.collectAsState()

    var showEditDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var editedName by remember { mutableStateOf("") }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            group?.let { current ->
                viewModel.updateGroupDetails(current.name, uri)
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val currentGroup = group
    val amAdmin = currentGroup?.isAdmin(myUid) == true

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Group Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (amAdmin && currentGroup != null) {
                        IconButton(onClick = {
                            editedName = currentGroup.name
                            showEditDialog = true
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit group name")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (currentGroup == null) {
            LoadingStateView(modifier = Modifier.padding(innerPadding))
            return@Scaffold
        }

        val addableFriends = friends.filter { !currentGroup.memberIds.contains(it.friendUid) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RezwanAvatar(
                        photoUrl = pendingPhotoUri?.toString() ?: currentGroup.photoUrl,
                        displayName = currentGroup.name,
                        size = 96.dp,
                        onClick = if (amAdmin) {
                            {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        } else null
                    )
                    if (amAdmin) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap picture to change",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(currentGroup.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${members.size} members • Your role: ${if (amAdmin) "Admin" else "Member"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (amAdmin) {
                item {
                    Button(
                        onClick = { showAddMemberDialog = true },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Friends to Group")
                    }
                }
            } else {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Only group admins can rename the group, update its picture, or manage members.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Members",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(members, key = { it.uid }) { member ->
                var menuOpen by remember { mutableStateOf(false) }
                val isTargetAdmin = member.role == GroupRole.ADMIN
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RezwanAvatar(
                            photoUrl = member.photoUrl,
                            displayName = member.displayName,
                            size = 42.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (member.uid == myUid) "${member.displayName} (You)" else member.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isTargetAdmin) "Admin" else "Member",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isTargetAdmin) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (amAdmin && member.uid != myUid) {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Manage member")
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                if (isTargetAdmin) {
                                    DropdownMenuItem(
                                        text = { Text("Demote to Member") },
                                        onClick = {
                                            menuOpen = false
                                            viewModel.setMemberRole(member.uid, GroupRole.MEMBER)
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Promote to Admin") },
                                        onClick = {
                                            menuOpen = false
                                            viewModel.setMemberRole(member.uid, GroupRole.ADMIN)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Remove from Group", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.removeMember(member.uid)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showLeaveDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Leave Group", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showEditDialog && currentGroup != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Rename Group") },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it.take(ValidationUtils.MAX_GROUP_NAME) },
                    label = { Text("Group name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEditDialog = false
                        viewModel.updateGroupDetails(editedName, null)
                    },
                    enabled = editedName.trim().length >= 2
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddMemberDialog && currentGroup != null) {
        val addableFriends = friends.filter { !currentGroup.memberIds.contains(it.friendUid) }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Friends") },
            text = {
                if (addableFriends.isEmpty()) {
                    Text("All of your friends are already in this group.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        addableFriends.forEach { friend ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAddMemberDialog = false
                                        viewModel.addMember(friend)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RezwanAvatar(
                                    photoUrl = friend.photoUrl,
                                    displayName = friend.displayName,
                                    size = 36.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Close") }
            }
        )
    }

    if (showLeaveDialog) {
        ConfirmActionDialog(
            title = "Leave Group",
            message = "Are you sure you want to leave ${currentGroup?.name ?: "this group"}?",
            confirmLabel = "Leave",
            isDestructive = true,
            onConfirm = {
                showLeaveDialog = false
                viewModel.leaveGroup(onLeftGroup)
            },
            onDismiss = { showLeaveDialog = false }
        )
    }
}
