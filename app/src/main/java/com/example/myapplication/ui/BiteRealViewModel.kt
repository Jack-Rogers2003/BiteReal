package com.example.myapplication.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.data.model.User
import com.example.myapplication.data.repository.FirebaseFoodRepository
import com.example.myapplication.ui.screens.auth.AuthValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FeedTab {
    FRIENDS,
    DISCOVERY,
}

data class BiteRealUiState(
    val currentUser: User? = null,
    val isFirebaseConfigured: Boolean = false,
    val isDemoMode: Boolean = true,
    val feedPosts: List<FoodPost> = emptyList(),
    val discoveryPosts: List<FoodPost> = emptyList(),
    val userMemories: List<FoodPost> = emptyList(),
    val friends: List<User> = emptyList(),
    val pendingRequests: List<FriendRequest> = emptyList(),
    val blockedUsers: List<BlockedUser> = emptyList(),
    val hasPostedToday: Boolean = false,
    val feedTab: FeedTab = FeedTab.FRIENDS,
    val isLoading: Boolean = false,
    val authError: String? = null,
    val message: String? = null,
) {
    val currentTabPosts: List<FoodPost>
        get() =
            when (feedTab) {
                FeedTab.FRIENDS -> feedPosts
                FeedTab.DISCOVERY -> discoveryPosts
            }
}

class BiteRealViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = FirebaseFoodRepository.getInstance(application)

    private val _uiState =
        MutableStateFlow(
            BiteRealUiState(
                currentUser = repository.currentUser.value,
                isFirebaseConfigured = repository.isFirebaseConfigured,
                isDemoMode = repository.isDemoMode.value,
                hasPostedToday = repository.hasPostedToday.value,
            ),
        )
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.refreshCurrentUserProfile()
        }

        // Collect repository flows
        viewModelScope.launch {
            repository.isDemoMode.collect { demo ->
                _uiState.update { it.copy(isDemoMode = demo) }
            }
        }
        viewModelScope.launch {
            repository.currentUser.collect { user ->
                _uiState.update { it.copy(currentUser = user) }
                if (user != null) {
                    refreshMemories()
                }
            }
        }

        viewModelScope.launch {
            repository.feedPosts.collect { posts ->
                _uiState.update { it.copy(feedPosts = posts) }
            }
        }

        viewModelScope.launch {
            repository.discoveryPosts.collect { discPosts ->
                _uiState.update { it.copy(discoveryPosts = discPosts) }
            }
        }

        viewModelScope.launch {
            repository.userPosts.collect { memories ->
                _uiState.update { it.copy(userMemories = memories) }
            }
        }

        viewModelScope.launch {
            repository.friends.collect { friendsList ->
                _uiState.update { it.copy(friends = friendsList) }
            }
        }

        viewModelScope.launch {
            repository.pendingRequests.collect { reqs ->
                _uiState.update { it.copy(pendingRequests = reqs) }
            }
        }

        viewModelScope.launch {
            repository.blockedUsers.collect { blocked ->
                _uiState.update { it.copy(blockedUsers = blocked) }
            }
        }

        viewModelScope.launch {
            repository.hasPostedToday.collect { posted ->
                _uiState.update { it.copy(hasPostedToday = posted) }
            }
        }
    }

    fun setFeedTab(tab: FeedTab) {
        _uiState.update { it.copy(feedTab = tab) }
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            val result = repository.signInWithGoogle(idToken)
            result
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            authError = null,
                            message = "Signed in with Google as ${it.displayName}!",
                        )
                    }
                }.onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            authError = err.message ?: "Google Sign-In failed.",
                        )
                    }
                }
        }
    }

    fun reportAuthError(errorMessage: String) {
        _uiState.update { it.copy(isLoading = false, authError = errorMessage) }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signIn(
        email: String,
        pass: String,
    ) {
        val validationError = AuthValidator.validateSignIn(email, pass)
        if (validationError != null) {
            _uiState.update { it.copy(authError = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            val result = repository.signIn(email, pass)
            result
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            authError = null,
                            message = "Welcome back, ${it.displayName}!",
                        )
                    }
                }.onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            authError = err.message ?: "Sign in failed. Please check your credentials.",
                        )
                    }
                }
        }
    }

    fun signUp(
        email: String,
        pass: String,
        username: String,
        displayName: String,
    ) {
        val validationError = AuthValidator.validateSignUp(email, pass, username)
        if (validationError != null) {
            _uiState.update { it.copy(authError = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            val result = repository.signUp(email, pass, username, displayName)
            result
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            authError = null,
                            message = "Account created! Welcome, @${it.username}!",
                        )
                    }
                }.onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            authError = err.message ?: "Sign up failed. Please try again.",
                        )
                    }
                }
        }
    }

    fun sendPasswordReset(email: String) {
        val validationError = AuthValidator.validateEmail(email)
        if (validationError != null) {
            _uiState.update { it.copy(authError = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            repository
                .sendPasswordResetEmail(email)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = null,
                            message = "Password reset link sent to ${email.trim()}.",
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = err.message ?: "Could not send password reset email.",
                        )
                    }
                }
        }
    }

    fun signInAsGuest() {
        _uiState.update { it.copy(authError = null) }
        repository.signInAsGuest()
        _uiState.update { it.copy(message = "Logged in as @tasty_foodie (Demo)") }
    }

    fun signOut() {
        repository.signOut()
        _uiState.update { it.copy(authError = null, message = "Signed out") }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository
                .deleteAccount()
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, authError = null, message = "Account deleted") }
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            message = error.message ?: "Account deletion failed. Please sign in again and retry.",
                        )
                    }
                }
        }
    }

    fun createPost(
        foodImageUri: String,
        selfieImageUri: String,
        caption: String,
        foodType: FoodType,
        restaurantInfo: RestaurantInfo?,
        recipeInfo: RecipeInfo?,
        locationTag: String,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result =
                repository.createFoodPost(
                    foodImageUri = foodImageUri,
                    selfieImageUri = selfieImageUri,
                    caption = caption,
                    foodType = foodType,
                    restaurantInfo = restaurantInfo,
                    recipeInfo = recipeInfo,
                    locationTag = locationTag,
                )
            result
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(isLoading = false, message = "Your Daily Bite has been published! 🎉")
                    }
                    onComplete()
                }.onFailure { err ->
                    _uiState.update { state ->
                        state.copy(isLoading = false, message = err.message ?: "Failed to post")
                    }
                }
        }
    }

    fun toggleReaction(
        postId: String,
        emoji: String,
    ) {
        viewModelScope.launch {
            repository.addReaction(postId, emoji).onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "Failed to update reaction") }
            }
        }
    }

    fun refreshFeeds() {
        viewModelScope.launch {
            repository.refreshFeeds()
        }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        photoUri: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository
                .updateUserProfile(displayName = displayName, bio = bio, photoUri = photoUri)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, message = "Profile updated!") }
                    onComplete()
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, message = err.message ?: "Failed to update profile")
                    }
                }
        }
    }

    fun sendFriendRequest(targetUsername: String) {
        viewModelScope.launch {
            val result = repository.sendFriendRequest(targetUsername)
            result
                .onSuccess { msg ->
                    _uiState.update { it.copy(message = msg) }
                }.onFailure { err ->
                    _uiState.update { it.copy(message = err.message ?: "Failed to send request") }
                }
        }
    }

    fun acceptFriendRequest(requestId: String) {
        viewModelScope.launch {
            repository
                .acceptFriendRequest(requestId)
                .onSuccess {
                    _uiState.update { it.copy(message = "Friend request accepted! 🤝") }
                }.onFailure { err ->
                    _uiState.update { it.copy(message = err.message ?: "Failed to accept request") }
                }
        }
    }

    fun declineFriendRequest(requestId: String) {
        viewModelScope.launch {
            repository.declineFriendRequest(requestId).onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "Failed to decline request") }
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository
                .deletePost(postId)
                .onSuccess { _uiState.update { it.copy(message = "Post deleted") } }
                .onFailure { err -> _uiState.update { it.copy(message = err.message ?: "Failed to delete post") } }
        }
    }

    fun reportPost(
        post: FoodPost,
        reason: String,
        details: String = "",
    ) {
        viewModelScope.launch {
            repository
                .reportPost(post, reason, details)
                .onSuccess {
                    _uiState.update { it.copy(message = "Report submitted. Thank you for keeping BiteReal safe.") }
                }.onFailure { err ->
                    _uiState.update { it.copy(message = err.message ?: "Failed to submit report") }
                }
        }
    }

    fun blockUser(
        targetUserId: String,
        targetUsername: String,
    ) {
        viewModelScope.launch {
            repository
                .blockUser(targetUserId, targetUsername)
                .onSuccess {
                    _uiState.update { it.copy(message = "Blocked @$targetUsername. Their posts are now hidden.") }
                }.onFailure { err ->
                    _uiState.update { it.copy(message = err.message ?: "Failed to block user") }
                }
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            repository
                .unblockUser(targetUserId)
                .onSuccess { _uiState.update { it.copy(message = "User unblocked") } }
                .onFailure { err -> _uiState.update { it.copy(message = err.message ?: "Failed to unblock user") } }
        }
    }

    private fun refreshMemories() {
        val memories = repository.getMemories()
        _uiState.update { it.copy(userMemories = memories) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
