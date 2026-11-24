package com.example.myapplication.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.data.model.User
import com.example.myapplication.data.repository.FirebaseFoodRepository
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
    val feedPosts: List<FoodPost> = emptyList(),
    val discoveryPosts: List<FoodPost> = emptyList(),
    val userMemories: List<FoodPost> = emptyList(),
    val friends: List<User> = emptyList(),
    val pendingRequests: List<FriendRequest> = emptyList(),
    val hasPostedToday: Boolean = false,
    val selectedMemory: FoodPost? = null,
    val feedTab: FeedTab = FeedTab.FRIENDS,
    val isLoading: Boolean = false,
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

    private val _uiState = MutableStateFlow(BiteRealUiState())
    val uiState = _uiState.asStateFlow()

    init {
        // Collect repository flows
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
            _uiState.update { it.copy(isLoading = true) }
            val result = repository.signInWithGoogle(idToken)
            result
                .onSuccess {
                    _uiState.update { state -> state.copy(isLoading = false, message = "Signed in with Google as ${it.displayName}!") }
                }.onFailure { err ->
                    _uiState.update { state -> state.copy(isLoading = false, message = err.message ?: "Google Sign-In failed") }
                }
        }
    }

    fun signIn(
        email: String,
        pass: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = repository.signIn(email, pass)
            result
                .onSuccess {
                    _uiState.update { state -> state.copy(isLoading = false, message = "Welcome back, ${it.displayName}!") }
                }.onFailure { err ->
                    _uiState.update { state -> state.copy(isLoading = false, message = err.message ?: "Sign in failed") }
                }
        }
    }

    fun signUp(
        email: String,
        pass: String,
        username: String,
        displayName: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = repository.signUp(email, pass, username, displayName)
            result
                .onSuccess {
                    _uiState.update { state -> state.copy(isLoading = false, message = "Account created! Welcome, @${it.username}!") }
                }.onFailure { err ->
                    _uiState.update { state -> state.copy(isLoading = false, message = err.message ?: "Sign up failed") }
                }
        }
    }

    fun signInAsGuest() {
        repository.signInAsGuest()
        _uiState.update { it.copy(message = "Logged in as @tasty_foodie (Demo)") }
    }

    fun signOut() {
        repository.signOut()
        _uiState.update { it.copy(message = "Signed out") }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository
                .deleteAccount()
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, message = "Account deleted") }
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
            repository.acceptFriendRequest(requestId)
            _uiState.update { it.copy(message = "Friend request accepted! 🤝") }
        }
    }

    fun declineFriendRequest(requestId: String) {
        viewModelScope.launch {
            repository.declineFriendRequest(requestId)
        }
    }

    fun selectMemory(post: FoodPost?) {
        _uiState.update { it.copy(selectedMemory = post) }
    }

    private fun refreshMemories() {
        val memories = repository.getMemories()
        _uiState.update { it.copy(userMemories = memories) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
