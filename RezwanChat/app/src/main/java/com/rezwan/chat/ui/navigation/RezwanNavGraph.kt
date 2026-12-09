package com.rezwan.chat.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.di.AppContainer
import com.rezwan.chat.ui.screens.CreateGroupScreen
import com.rezwan.chat.ui.screens.CreateStatusScreen
import com.rezwan.chat.ui.screens.DirectChatScreen
import com.rezwan.chat.ui.screens.FriendProfileScreen
import com.rezwan.chat.ui.screens.GroupChatScreen
import com.rezwan.chat.ui.screens.GroupProfileScreen
import com.rezwan.chat.ui.screens.HomeScreen
import com.rezwan.chat.ui.screens.NotificationsScreen
import com.rezwan.chat.ui.screens.ProfileScreen
import com.rezwan.chat.ui.screens.StatusViewerScreen
import com.rezwan.chat.ui.viewmodel.ChatViewModel
import com.rezwan.chat.ui.viewmodel.GroupViewModel
import com.rezwan.chat.ui.viewmodel.HomeViewModel
import com.rezwan.chat.ui.viewmodel.ProfileViewModel
import com.rezwan.chat.ui.viewmodel.StatusViewModel

private object Routes {
    const val HOME = "home"
    const val DIRECT_CHAT = "direct_chat/{chatId}"
    const val FRIEND_PROFILE = "friend_profile/{friendUid}"
    const val CREATE_GROUP = "create_group"
    const val GROUP_CHAT = "group_chat/{groupId}"
    const val GROUP_PROFILE = "group_profile/{groupId}"
    const val CREATE_STATUS = "create_status"
    const val STATUS_VIEWER = "status_viewer/{statusId}"
    const val MY_PROFILE = "my_profile"
    const val NOTIFICATIONS = "notifications"
}

@Composable
fun RezwanNavGraph(
    myUid: String,
    myProfile: UserProfile?,
    container: AppContainer,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$myUid",
        factory = HomeViewModel.factory(
            uid = myUid,
            friendsRepository = container.friendsRepository,
            chatRepository = container.chatRepository,
            groupRepository = container.groupRepository,
            statusRepository = container.statusRepository,
            notificationRepository = container.notificationRepository
        )
    )

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                myUid = myUid,
                myProfile = myProfile,
                viewModel = homeViewModel,
                onOpenDirectChat = { chatId ->
                    navController.navigate("direct_chat/${Uri.encode(chatId)}")
                },
                onOpenFriendProfile = { friendUid ->
                    navController.navigate("friend_profile/${Uri.encode(friendUid)}")
                },
                onOpenGroupChat = { groupId ->
                    navController.navigate("group_chat/${Uri.encode(groupId)}")
                },
                onOpenCreateGroup = {
                    navController.navigate(Routes.CREATE_GROUP)
                },
                onOpenStatusViewer = { statusId ->
                    navController.navigate("status_viewer/${Uri.encode(statusId)}")
                },
                onOpenCreateStatus = {
                    navController.navigate(Routes.CREATE_STATUS)
                },
                onOpenMyProfile = {
                    navController.navigate(Routes.MY_PROFILE)
                },
                onOpenNotifications = {
                    navController.navigate(Routes.NOTIFICATIONS)
                }
            )
        }

        composable(
            route = Routes.DIRECT_CHAT,
            arguments = listOf(navArgument("chatId") { type = NavType.StringType })
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
            val chatViewModel: ChatViewModel = viewModel(
                key = "chat_${myUid}_$chatId",
                factory = ChatViewModel.factory(myUid, chatId, container.chatRepository)
            )
            DirectChatScreen(
                myUid = myUid,
                viewModel = chatViewModel,
                onBack = { navController.popBackStack() },
                onOpenFriendProfile = { friendUid ->
                    navController.navigate("friend_profile/${Uri.encode(friendUid)}")
                }
            )
        }

        composable(
            route = Routes.FRIEND_PROFILE,
            arguments = listOf(navArgument("friendUid") { type = NavType.StringType })
        ) { backStackEntry ->
            val friendUid = backStackEntry.arguments?.getString("friendUid").orEmpty()
            val profileVm: ProfileViewModel = viewModel(
                key = "friend_profile_$friendUid",
                factory = ProfileViewModel.factory(
                    targetUid = friendUid,
                    authRepository = container.authRepository,
                    friendsRepository = container.friendsRepository,
                    chatRepository = container.chatRepository
                )
            )
            FriendProfileScreen(
                viewModel = profileVm,
                onBack = { navController.popBackStack() },
                onOpenDirectChat = { chatId ->
                    navController.navigate("direct_chat/${Uri.encode(chatId)}")
                }
            )
        }

        composable(Routes.CREATE_GROUP) {
            val groupVm: GroupViewModel = viewModel(
                key = "create_group_$myUid",
                factory = GroupViewModel.factory(
                    myUid = myUid,
                    groupId = "",
                    groupRepository = container.groupRepository,
                    friendsRepository = container.friendsRepository
                )
            )
            CreateGroupScreen(
                viewModel = groupVm,
                onBack = { navController.popBackStack() },
                onGroupCreated = { groupId ->
                    navController.popBackStack()
                    navController.navigate("group_chat/${Uri.encode(groupId)}")
                }
            )
        }

        composable(
            route = Routes.GROUP_CHAT,
            arguments = listOf(navArgument("groupId") { type = NavType.StringType })
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId").orEmpty()
            val groupVm: GroupViewModel = viewModel(
                key = "group_chat_$groupId",
                factory = GroupViewModel.factory(
                    myUid = myUid,
                    groupId = groupId,
                    groupRepository = container.groupRepository,
                    friendsRepository = container.friendsRepository
                )
            )
            GroupChatScreen(
                myUid = myUid,
                viewModel = groupVm,
                onBack = { navController.popBackStack() },
                onOpenGroupProfile = {
                    navController.navigate("group_profile/${Uri.encode(groupId)}")
                }
            )
        }

        composable(
            route = Routes.GROUP_PROFILE,
            arguments = listOf(navArgument("groupId") { type = NavType.StringType })
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId").orEmpty()
            val groupVm: GroupViewModel = viewModel(
                key = "group_profile_$groupId",
                factory = GroupViewModel.factory(
                    myUid = myUid,
                    groupId = groupId,
                    groupRepository = container.groupRepository,
                    friendsRepository = container.friendsRepository
                )
            )
            GroupProfileScreen(
                myUid = myUid,
                viewModel = groupVm,
                onBack = { navController.popBackStack() },
                onLeftGroup = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            )
        }

        composable(Routes.CREATE_STATUS) {
            val statusVm: StatusViewModel = viewModel(
                key = "create_status_$myUid",
                factory = StatusViewModel.factory("", container.statusRepository)
            )
            CreateStatusScreen(
                viewModel = statusVm,
                onBack = { navController.popBackStack() },
                onStatusPosted = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.STATUS_VIEWER,
            arguments = listOf(navArgument("statusId") { type = NavType.StringType })
        ) { backStackEntry ->
            val statusId = backStackEntry.arguments?.getString("statusId").orEmpty()
            val statusVm: StatusViewModel = viewModel(
                key = "status_viewer_$statusId",
                factory = StatusViewModel.factory(statusId, container.statusRepository)
            )
            StatusViewerScreen(
                myUid = myUid,
                viewModel = statusVm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.MY_PROFILE) {
            val profileVm: ProfileViewModel = viewModel(
                key = "my_profile_$myUid",
                factory = ProfileViewModel.factory(
                    targetUid = myUid,
                    authRepository = container.authRepository,
                    friendsRepository = container.friendsRepository,
                    chatRepository = container.chatRepository
                )
            )
            ProfileScreen(
                viewModel = profileVm,
                onBack = { navController.popBackStack() },
                onSignOut = onSignOut
            )
        }

        composable(Routes.NOTIFICATIONS) {
            NotificationsScreen(
                viewModel = homeViewModel,
                onBack = { navController.popBackStack() },
                onOpenDirectChat = { chatId ->
                    navController.navigate("direct_chat/${Uri.encode(chatId)}")
                },
                onOpenStatus = { statusId ->
                    navController.navigate("status_viewer/${Uri.encode(statusId)}")
                }
            )
        }
    }
}
