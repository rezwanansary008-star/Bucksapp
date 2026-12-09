package com.rezwan.chat

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rezwan.chat.ui.components.LoadingStateView
import com.rezwan.chat.ui.components.WatermarkShell
import com.rezwan.chat.ui.navigation.RezwanNavGraph
import com.rezwan.chat.ui.screens.SignInScreen
import com.rezwan.chat.ui.theme.RezwanChatTheme
import com.rezwan.chat.ui.viewmodel.AuthUiState
import com.rezwan.chat.ui.viewmodel.AuthViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as RezwanChatApplication).container

        setContent {
            RezwanChatTheme {
                val authViewModel: AuthViewModel = viewModel(
                    factory = AuthViewModel.factory(container.authRepository)
                )
                val authState by authViewModel.authState.collectAsState()
                val isBusy by authViewModel.isBusy.collectAsState()
                val errorMessage by authViewModel.errorMessage.collectAsState()

                val context = LocalContext.current
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { /* User choice respected */ }

                LaunchedEffect(authState) {
                    if (authState is AuthUiState.SignedIn &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                WatermarkShell {
                    when (val state = authState) {
                        is AuthUiState.Checking -> {
                            LoadingStateView(message = "Starting Rezwan Chat...")
                        }
                        is AuthUiState.SignedOut -> {
                            SignInScreen(
                                isBusy = isBusy,
                                errorMessage = errorMessage,
                                onSignInClick = authViewModel::signInWithGoogle,
                                onDismissError = authViewModel::clearError
                            )
                        }
                        is AuthUiState.SignedIn -> {
                            RezwanNavGraph(
                                myUid = state.uid,
                                myProfile = state.profile,
                                container = container,
                                onSignOut = authViewModel::signOut
                            )
                        }
                    }
                }
            }
        }
    }
}
