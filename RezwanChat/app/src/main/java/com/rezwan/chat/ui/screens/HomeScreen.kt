package com.rezwan.chat.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WebStories
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rezwan.chat.data.model.DirectChat
import com.rezwan.chat.data.model.FriendEdge
import com.rezwan.chat.data.model.FriendRequest
import com.rezwan.chat.data.model.GroupChat
import com.rezwan.chat.data.model.StatusType
import com.rezwan.chat.data.model.StatusUpdate
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.ui.components.EmptyStateView
import com.rezwan.chat.ui.components.RezwanAvatar
import com.rezwan.chat.ui.viewmodel.HomeViewModel
import com.rezwan.chat.util.ValidationUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    myUid: String,
    myProfile: UserProfile?,
    viewModel: HomeViewModel,
    onOpenDirectChat: (String) -> Unit,
    onOpenFriendProfile: (String) -> Unit,
    onOpenGroupChat: (String) -> Unit,
    onOpenCreateGroup: () -> Unit,
    onOpenStatusViewer: (String) -> Unit,
    onOpenCreateStatus: () -> Unit,
    onOpenMyProfile: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val chats by viewModel.directChats.collectAsState()
    val friends by viewModel.friends.collectAsState()
    val incomingRequests by viewModel.incomingRequests.collectAsState()
    val outgoingRequests by viewModel.outgoingRequests.collectAsState()
    val groups by viewModel.groups.collectAsState()
    val statuses by viewModel.statuses.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    val streamError by viewModel.streamError.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(streamError) {
        streamError?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    val unreadCount = notifications.count { !it.isRead }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Rezwan Chat",
                            style = MaterialTheme.typography.titleLarge
                        )
                        myProfile?.let {
                            Text(
                                text = "@${it.handle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    IconButton(onClick = onOpenNotifications) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications"
                            )
                        }
                    }
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        RezwanAvatar(
                            photoUrl = myProfile?.photoUrl,
                            displayName = myProfile?.displayName ?: "Me",
                            size = 36.dp,
                            onClick = onOpenMyProfile
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            when (selectedTab) {
                2 -> FloatingActionButton(onClick = onOpenCreateGroup) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = "New group")
                }
                3 -> FloatingActionButton(onClick = onOpenCreateStatus) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Post status")
                }
                else -> Unit
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Chats") },
                    label = { Text("Chats") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (incomingRequests.isNotEmpty()) {
                                    Badge { Text(incomingRequests.size.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.People, contentDescription = "Friends")
                        }
                    },
                    label = { Text("Friends") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Groups, contentDescription = "Groups") },
                    label = { Text("Groups") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.WebStories, contentDescription = "Statuses") },
                    label = { Text("Statuses") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> ChatsTabContent(
                    myUid = myUid,
                    chats = chats,
                    onOpenChat = onOpenDirectChat,
                    onGoToFriends = { selectedTab = 1 }
                )
                1 -> FriendsTabContent(
                    friends = friends,
                    incomingRequests = incomingRequests,
                    outgoingRequestUids = outgoingRequests.map { it.toUid }.toSet(),
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    isSearching = isSearching,
                    onQueryChange = viewModel::updateSearchQuery,
                    onSearch = viewModel::searchUsers,
                    onSendRequest = viewModel::sendFriendRequest,
                    onAcceptRequest = viewModel::acceptRequest,
                    onDeclineRequest = viewModel::declineRequest,
                    onOpenFriendProfile = onOpenFriendProfile,
                    onMessageFriend = { friendUid ->
                        viewModel.startChatWithFriend(friendUid, onOpenDirectChat)
                    }
                )
                2 -> GroupsTabContent(
                    myUid = myUid,
                    groups = groups,
                    onOpenGroup = onOpenGroupChat,
                    onCreateGroup = onOpenCreateGroup
                )
                3 -> StatusesTabContent(
                    myUid = myUid,
                    statuses = statuses,
                    onOpenStatus = onOpenStatusViewer,
                    onCreateStatus = onOpenCreateStatus
                )
            }
        }
    }
}

@Composable
private fun ChatsTabContent(
    myUid: String,
    chats: List<DirectChat>,
    onOpenChat: (String) -> Unit,
    onGoToFriends: () -> Unit
) {
    if (chats.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.ChatBubbleOutline,
            title = "No conversations yet",
            subtitle = "Add a friend in the Friends tab and start chatting.",
            actionLabel = "Find Friends",
            onAction = onGoToFriends
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(chats, key = { it.chatId }) { chat ->
            val otherName = chat.otherParticipantName(myUid)
            val otherPhoto = chat.otherParticipantPhoto(myUid)
            val timestamp = chat.lastMessageAt?.toDate()?.time ?: 0L

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenChat(chat.chatId) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RezwanAvatar(photoUrl = otherPhoto, displayName = otherName, size = 50.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = otherName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = ValidationUtils.formatRelativeTime(timestamp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = chat.lastMessage.ifBlank { "Say hello!" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(start = 80.dp), thickness = 0.5.dp)
        }
    }
}

@Composable
private fun FriendsTabContent(
    friends: List<FriendEdge>,
    incomingRequests: List<FriendRequest>,
    outgoingRequestUids: Set<String>,
    searchQuery: String,
    searchResults: List<UserProfile>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSendRequest: (UserProfile) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onOpenFriendProfile: (String) -> Unit,
    onMessageFriend: (String) -> Unit
) {
    val friendUids = friends.map { it.friendUid }.toSet()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search name, @handle, or exact email") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSearch,
                    enabled = !isSearching,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }
            }
        }

        if (searchResults.isNotEmpty()) {
            item {
                Text(
                    text = "Search Results",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(searchResults, key = { "search_${it.uid}" }) { user ->
                val alreadyFriend = friendUids.contains(user.uid)
                val pendingOut = outgoingRequestUids.contains(user.uid)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RezwanAvatar(photoUrl = user.photoUrl, displayName = user.displayName)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "@${user.handle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        when {
                            alreadyFriend -> TextButton(onClick = { onOpenFriendProfile(user.uid) }) {
                                Text("Profile")
                            }
                            pendingOut -> Text(
                                "Pending",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            else -> Button(onClick = { onSendRequest(user) }) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }
            }
        }

        if (incomingRequests.isNotEmpty()) {
            item {
                Text(
                    text = "Friend Requests (${incomingRequests.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(incomingRequests, key = { it.requestId }) { req ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RezwanAvatar(photoUrl = req.fromPhotoUrl, displayName = req.fromName)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.fromName, style = MaterialTheme.typography.titleMedium)
                            Text("Wants to be friends", style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = { onDeclineRequest(req.requestId) }) {
                            Text("Decline")
                        }
                        Button(onClick = { onAcceptRequest(req) }) {
                            Text("Accept")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Your Friends (${friends.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (friends.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No friends yet. Search by name, @handle, or exact email above to send a friend request.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(friends, key = { it.friendUid }) { friend ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable { onOpenFriendProfile(friend.friendUid) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RezwanAvatar(photoUrl = friend.photoUrl, displayName = friend.displayName)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "@${friend.handle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { onMessageFriend(friend.friendUid) }) {
                            Text("Chat")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupsTabContent(
    myUid: String,
    groups: List<GroupChat>,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: () -> Unit
) {
    if (groups.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.Groups,
            title = "No groups yet",
            subtitle = "Create a group chat with your friends and manage member roles.",
            actionLabel = "Create Group",
            onAction = onCreateGroup
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(groups, key = { it.groupId }) { group ->
            val time = group.lastMessageAt?.toDate()?.time ?: 0L
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenGroup(group.groupId) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RezwanAvatar(photoUrl = group.photoUrl, displayName = group.name, size = 50.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (group.isAdmin(myUid)) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Admin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = ValidationUtils.formatRelativeTime(time),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (group.lastMessage.isNotBlank()) {
                            "${group.lastSenderName}: ${group.lastMessage}"
                        } else {
                            "${group.memberIds.size} members"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(start = 80.dp), thickness = 0.5.dp)
        }
    }
}

@Composable
private fun StatusesTabContent(
    myUid: String,
    statuses: List<StatusUpdate>,
    onOpenStatus: (String) -> Unit,
    onCreateStatus: () -> Unit
) {
    val myStatuses = statuses.filter { it.ownerId == myUid }
    val friendStatuses = statuses.filter { it.ownerId != myUid }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.clickable(onClick = onCreateStatus)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Post status",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text("Share a Status", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Post text or a photo (expires automatically in 24 hours)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (myStatuses.isNotEmpty()) {
            item {
                Text(
                    text = "Your Active Statuses",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(myStatuses, key = { it.statusId }) { status ->
                StatusListRow(status = status, isMine = true, onClick = { onOpenStatus(status.statusId) })
            }
        }

        item {
            Text(
                text = "Friends' Statuses",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (friendStatuses.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No active statuses from friends right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(friendStatuses, key = { it.statusId }) { status ->
                StatusListRow(status = status, isMine = false, onClick = { onOpenStatus(status.statusId) })
            }
        }
    }
}

@Composable
private fun StatusListRow(
    status: StatusUpdate,
    isMine: Boolean,
    onClick: () -> Unit
) {
    val expiresMillis = status.expiresAt?.toDate()?.time ?: 0L
    val createdMillis = status.createdAt?.toDate()?.time ?: 0L

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary)
                    .padding(2.5.dp)
            ) {
                RezwanAvatar(
                    photoUrl = status.ownerPhotoUrl,
                    displayName = status.ownerName,
                    size = 49.dp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMine) "${status.ownerName} (You)" else status.ownerName,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = when {
                        status.type == StatusType.IMAGE && status.text.isNotBlank() -> "Photo: ${status.text}"
                        status.type == StatusType.IMAGE -> "Photo status"
                        else -> status.text
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${ValidationUtils.formatRelativeTime(createdMillis)} • ${ValidationUtils.formatExpiryCountdown(expiresMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
