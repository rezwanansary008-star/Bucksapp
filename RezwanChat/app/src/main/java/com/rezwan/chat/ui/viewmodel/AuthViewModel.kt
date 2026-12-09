package com.rezwan.chat.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rezwan.chat.data.model.UserProfile
import com.rezwan.chat.data.repository.AuthRepository
import com.rezwan.chat.util.ValidationUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    data object Checking : AuthUiState
    data object SignedOut : AuthUiState
    data class SignedIn(val uid: String, val profile: UserProfile?) : AuthUiState
}

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val authState: StateFlow<AuthUiState> = authRepository.observeAuthUser()
        .flatMapLatest { user ->
            if (user == null) {
                flowOf<AuthUiState>(AuthUiState.SignedOut)
            } else {
                authRepository.observeMyProfile(user.uid)
                    .map<UserProfile?, AuthUiState> { profile ->
                        AuthUiState.SignedIn(user.uid, profile)
                    }
                    .catch { emit(AuthUiState.SignedIn(user.uid, null)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AuthUiState.Checking)

    fun signInWithGoogle(activity: Activity) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            authRepository.signInWithGoogle(activity)
                .onFailure { err ->
                    _errorMessage.value = ValidationUtils.friendlyFirebaseError(err)
                }
            _isBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    companion object {
        fun factory(repo: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(repo) as T
            }
    }
}
