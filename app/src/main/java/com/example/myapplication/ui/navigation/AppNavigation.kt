package com.example.myapplication.ui.navigation

import android.annotation.SuppressLint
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
import androidx.compose.ui.platform.LocalResources
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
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

@SuppressLint("DiscouragedApi")
@Composable
fun AppNavigation(viewModel: BiteRealViewModel = viewModel()) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    // Show toast when transient status message changes
    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    // Automatically synchronize navigation with auth session state
    LaunchedEffect(uiState.currentUser, currentRoute) {
        if (uiState.currentUser != null) {
            if (currentRoute == Screen.Auth.route) {
                navController.navigate(Screen.Feed.route) {
                    popUpTo(Screen.Auth.route) { inclusive = true }
                }
            }
        } else {
            if (currentRoute != null && currentRoute != Screen.Auth.route && currentRoute != Screen.Privacy.route) {
                navController.navigate(Screen.Auth.route) {
                    popUpTo(0) { inclusive = true }
                }
            }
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
                    errorMessage = uiState.authError,
                    onClearError = { viewModel.clearAuthError() },
                    onSignIn = { email, pass ->
                        viewModel.signIn(email, pass)
                    },
                    onSignUp = { email, pass, username, displayName ->
                        viewModel.signUp(email, pass, username, displayName)
                    },
                    onForgotPassword = { email ->
                        viewModel.sendPasswordReset(email)
                    },
                    onGoogleSignIn = {
                        coroutineScope.launch {
                            val webClientIdRes =
                                resources.getIdentifier(
                                    "default_web_client_id",
                                    "string",
                                    context.packageName,
                                )
                            val serverClientId =
                                if (webClientIdRes != 0) resources.getString(webClientIdRes).trim() else ""

                            if (serverClientId.isBlank()) {
                                if (!uiState.isFirebaseConfigured) {
                                    viewModel.signInWithGoogle("demo_google_token")
                                } else {
                                    viewModel.reportAuthError(
                                        "Google Sign-In is not configured yet (missing Web Client ID in google-services.json).",
                                    )
                                }
                                return@launch
                            }

                            try {
                                val credentialManager = CredentialManager.create(context)
                                val googleIdOption =
                                    GetGoogleIdOption
                                        .Builder()
                                        .setServerClientId(serverClientId)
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
                                    viewModel.reportAuthError("Unexpected credential type returned by Google.")
                                }
                            } catch (_: GetCredentialCancellationException) {
                                viewModel.reportAuthError("Google Sign-In was cancelled.")
                            } catch (_: NoCredentialException) {
                                viewModel.reportAuthError("No Google account available on this device.")
                            } catch (e: GetCredentialException) {
                                viewModel.reportAuthError(e.message ?: "Google Sign-In failed.")
                            } catch (e: Exception) {
                                viewModel.reportAuthError(e.message ?: "Google Sign-In failed.")
                            }
                        }
                    },
                    onGuestSignIn = {
                        viewModel.signInAsGuest()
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
                    onDeletePost = { postId -> viewModel.deletePost(postId) },
                    onReportPost = { post, reason, details -> viewModel.reportPost(post, reason, details) },
                    onBlockUser = { userId, username -> viewModel.blockUser(userId, username) },
                )
            }

            composable(Screen.Create.route) {
                CreatePostScreen(
                    isLoading = uiState.isLoading,
                    isDemoMode = uiState.isDemoMode,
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
                    currentUser = uiState.currentUser,
                    friends = uiState.friends,
                    pendingRequests = uiState.pendingRequests,
                    blockedUsers = uiState.blockedUsers,
                    currentUsername = uiState.currentUser?.username ?: "me",
                    isLoading = uiState.isLoading,
                    onBack = { navController.popBackStack() },
                    onSendFriendRequest = { username -> viewModel.sendFriendRequest(username) },
                    onAcceptRequest = { reqId -> viewModel.acceptFriendRequest(reqId) },
                    onDeclineRequest = { reqId -> viewModel.declineFriendRequest(reqId) },
                    onUnblockUser = { userId -> viewModel.unblockUser(userId) },
                    onUpdateProfile = { displayName, bio, photoUri ->
                        viewModel.updateProfile(displayName, bio, photoUri)
                    },
                    onSignOut = { viewModel.signOut() },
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
