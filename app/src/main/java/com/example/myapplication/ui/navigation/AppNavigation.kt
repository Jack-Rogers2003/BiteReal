package com.example.myapplication.ui.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.myapplication.ui.BiteRealViewModel
import com.example.myapplication.ui.screens.auth.AuthScreen
import com.example.myapplication.ui.screens.auth.PrivacyPolicyScreen
import com.example.myapplication.ui.screens.create.CreatePostScreen
import com.example.myapplication.ui.screens.feed.FeedScreen
import com.example.myapplication.ui.screens.friends.FriendsScreen
import com.example.myapplication.ui.screens.memories.MemoriesScreen
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

sealed class Screen(
    val route: String,
) {
    data object Auth : Screen("auth")

    data object Privacy : Screen("privacy")

    data object Feed : Screen("feed")

    data object Create : Screen("create")

    data object Memories : Screen("memories")

    data object Friends : Screen("friends")
}

@Composable
fun AppNavigation(viewModel: BiteRealViewModel = viewModel()) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Show toast or snackbar when state.message changes
    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = if (uiState.currentUser != null) Screen.Feed.route else Screen.Auth.route,
        ) {
            composable(Screen.Auth.route) {
                AuthScreen(
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.message,
                    onSignIn = { email, pass ->
                        viewModel.signIn(email, pass)
                    },
                    onSignUp = { email, pass, username, displayName ->
                        viewModel.signUp(email, pass, username, displayName)
                    },
                    onGoogleSignIn = {
                        coroutineScope.launch {
                            try {
                                val credentialManager = CredentialManager.create(context)
                                val googleIdOption =
                                    GetGoogleIdOption
                                        .Builder()
                                        .setServerClientId("714000420884.apps.googleusercontent.com")
                                        .setFilterByAuthorizedAccounts(false)
                                        .build()
                                val request =
                                    GetCredentialRequest
                                        .Builder()
                                        .addCredentialOption(googleIdOption)
                                        .build()

                                val result = credentialManager.getCredential(context, request)
                                val credential = result.credential
                                if (credential is CustomCredential &&
                                    credential.type ==
                                    GoogleIdTokenCredential
                                        .TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                ) {
                                    val googleIdTokenCredential =
                                        GoogleIdTokenCredential
                                            .createFrom(credential.data)
                                    val googleIdToken = googleIdTokenCredential.idToken
                                    viewModel.signInWithGoogle(googleIdToken)
                                } else {
                                    viewModel.signInWithGoogle("mock_google_token")
                                }
                            } catch (_: Exception) {
                                viewModel.signInWithGoogle("mock_google_token")
                            }
                        }
                    },
                    onGuestSignIn = {
                        viewModel.signInAsGuest()
                        navController.navigate(Screen.Feed.route) {
                            popUpTo(Screen.Auth.route) { inclusive = true }
                        }
                    },
                    onOpenPrivacyPolicy = { navController.navigate(Screen.Privacy.route) },
                )
            }

            composable(Screen.Privacy.route) {
                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.Feed.route) {
                FeedScreen(
                    state = uiState,
                    onTabSelected = { tab -> viewModel.setFeedTab(tab) },
                    onNavigateToCreate = { navController.navigate(Screen.Create.route) },
                    onNavigateToMemories = { navController.navigate(Screen.Memories.route) },
                    onNavigateToFriends = { navController.navigate(Screen.Friends.route) },
                    onReact = { postId, emoji -> viewModel.toggleReaction(postId, emoji) },
                )
            }

            composable(Screen.Create.route) {
                CreatePostScreen(
                    isLoading = uiState.isLoading,
                    onBack = { navController.popBackStack() },
                    onSubmitPost = { foodUri, selfieUri, caption, foodType, restaurant, recipe, location ->
                        viewModel.createPost(
                            foodImageUri = foodUri,
                            selfieImageUri = selfieUri,
                            caption = caption,
                            foodType = foodType,
                            restaurantInfo = restaurant,
                            recipeInfo = recipe,
                            locationTag = location,
                            onComplete = {
                                navController.popBackStack()
                            },
                        )
                    },
                )
            }

            composable(Screen.Memories.route) {
                MemoriesScreen(
                    memories = uiState.userMemories,
                    streakCount = uiState.currentUser?.streakCount ?: 0,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Screen.Friends.route) {
                FriendsScreen(
                    friends = uiState.friends,
                    pendingRequests = uiState.pendingRequests,
                    currentUsername = uiState.currentUser?.username ?: "me",
                    onBack = { navController.popBackStack() },
                    onSendFriendRequest = { username -> viewModel.sendFriendRequest(username) },
                    onAcceptRequest = { reqId -> viewModel.acceptFriendRequest(reqId) },
                    onDeclineRequest = { reqId -> viewModel.declineFriendRequest(reqId) },
                    onDeleteAccount = { viewModel.deleteAccount() },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
