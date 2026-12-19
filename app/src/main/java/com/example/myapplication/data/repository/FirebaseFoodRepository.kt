package com.example.myapplication.data.repository

import android.content.Context
import android.util.Log
import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodReaction
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.FriendRequestStatus
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.data.model.User
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class FirebaseFoodRepository private constructor(
    context: Context,
) {
    private val tag = "FirebaseFoodRepo"
    private val appContext = context.applicationContext
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var firebaseAuth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null
    private var isFirebaseAvailable = false
    private var isDemoSession = false
    private val firestoreSync = FirestoreSyncManager(syncScope)

    private val isCloudSyncActive: Boolean
        get() = !isDemoSession && isFirebaseAvailable

    @Volatile
    private var latestAllPosts: List<FoodPost> = emptyList()

    val isFirebaseConfigured: Boolean
        get() = isFirebaseAvailable

    private val _isDemoMode = MutableStateFlow(true)
    val isDemoMode = _isDemoMode.asStateFlow()

    // State flows for real-time reactivity
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser = _currentUser.asStateFlow()

    private val _feedPosts = MutableStateFlow<List<FoodPost>>(emptyList())
    val feedPosts = _feedPosts.asStateFlow()

    private val _discoveryPosts = MutableStateFlow<List<FoodPost>>(emptyList())
    val discoveryPosts = _discoveryPosts.asStateFlow()

    private val _userPosts = MutableStateFlow<List<FoodPost>>(emptyList())
    val userPosts = _userPosts.asStateFlow()

    private val _friends = MutableStateFlow<List<User>>(emptyList())
    val friends = _friends.asStateFlow()

    private val _pendingRequests = MutableStateFlow<List<FriendRequest>>(emptyList())
    val pendingRequests = _pendingRequests.asStateFlow()

    private val _blockedUsers = MutableStateFlow<List<BlockedUser>>(emptyList())
    val blockedUsers = _blockedUsers.asStateFlow()

    private val _hasPostedToday = MutableStateFlow(false)
    val hasPostedToday = _hasPostedToday.asStateFlow()

    init {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                firebaseAuth = FirebaseAuth.getInstance()
                firestore = FirebaseFirestore.getInstance()
                isFirebaseAvailable = true
                Log.d(tag, "Firebase initialized successfully.")
            } else {
                Log.w(tag, "FirebaseApp not initialized. Using in-memory demo data.")
            }
        } catch (e: Exception) {
            Log.e(tag, "Firebase initialization error: ${e.message}")
            isFirebaseAvailable = false
        }

        if (!isFirebaseAvailable) {
            setDemoMode(true)
            initializeSampleData()
        } else {
            setDemoMode(false)
            restoreSignedInSession()
        }
    }

    private fun setDemoMode(demo: Boolean) {
        isDemoSession = demo
        _isDemoMode.value = demo || !isFirebaseAvailable
    }

    companion object {
        @Volatile
        private var instance: FirebaseFoodRepository? = null

        val sampleUsers: List<User> = DemoSeedData.sampleUsers

        fun getInstance(context: Context): FirebaseFoodRepository =
            instance ?: synchronized(this) {
                instance ?: FirebaseFoodRepository(context.applicationContext).also { instance = it }
            }

        fun getTodayDateString(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun getYesterdayDateString(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun getFormattedDate(timestamp: Long): String = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(timestamp))
    }

    // ==========================================
    // AUTHENTICATION & SESSION SYNC
    // ==========================================

    private fun restoreSignedInSession() {
        val firebaseUser = firebaseAuth?.currentUser ?: return
        val user = FirebaseAuthOperations.buildSessionUser(firebaseUser)
        setDemoMode(false)
        _currentUser.value = user
        startFirestoreSync(user.uid)
    }

    suspend fun signInWithGoogle(idToken: String): Result<User> =
        try {
            val auth = firebaseAuth
            if (isFirebaseAvailable && auth != null) {
                val user = FirebaseAuthOperations.signInWithGoogle(auth, firestore, idToken)
                setDemoMode(false)
                _currentUser.value = user
                startFirestoreSync(user.uid)
                Result.success(user)
            } else {
                setDemoMode(true)
                initializeSampleData()
                val user = FirebaseAuthOperations.createDemoGoogleUser()
                _currentUser.value = user
                checkIfUserPostedToday(user.uid)
                Result.success(user)
            }
        } catch (e: Exception) {
            Log.e(tag, "Google sign in failed: ${e.message}", e)
            Result.failure(e)
        }

    suspend fun signIn(
        email: String,
        pass: String,
    ): Result<User> =
        try {
            val trimmedEmail = email.trim()
            val auth = firebaseAuth
            if (isFirebaseAvailable && auth != null) {
                val user = FirebaseAuthOperations.signInWithEmail(auth, firestore, trimmedEmail, pass)
                setDemoMode(false)
                _currentUser.value = user
                startFirestoreSync(user.uid)
                Result.success(user)
            } else {
                setDemoMode(true)
                initializeSampleData()
                val user = FirebaseAuthOperations.createDemoEmailSignInUser(trimmedEmail, sampleUsers)
                _currentUser.value = user
                checkIfUserPostedToday(user.uid)
                Result.success(user)
            }
        } catch (e: Exception) {
            Log.e(tag, "Sign in failed: ${e.message}", e)
            Result.failure(e)
        }

    suspend fun signUp(
        email: String,
        pass: String,
        username: String,
        displayName: String,
    ): Result<User> =
        try {
            val trimmedEmail = email.trim()
            val cleanUsername = username.trim().removePrefix("@").lowercase()
            val cleanDisplayName = displayName.trim().ifBlank { cleanUsername }
            val auth = firebaseAuth
            val db = firestore
            if (isFirebaseAvailable && auth != null && db != null) {
                val user =
                    FirebaseAuthOperations.signUpWithEmail(
                        auth = auth,
                        db = db,
                        trimmedEmail = trimmedEmail,
                        pass = pass,
                        cleanUsername = cleanUsername,
                        cleanDisplayName = cleanDisplayName,
                    )
                setDemoMode(false)
                _currentUser.value = user
                startFirestoreSync(user.uid)
                Result.success(user)
            } else {
                setDemoMode(true)
                initializeSampleData()
                val user = FirebaseAuthOperations.createDemoSignUpUser(cleanUsername, cleanDisplayName, trimmedEmail)
                _currentUser.value = user
                checkIfUserPostedToday(user.uid)
                Result.success(user)
            }
        } catch (e: Exception) {
            Log.e(tag, "Sign up failed: ${e.message}", e)
            Result.failure(e)
        }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
        try {
            val trimmedEmail = email.trim()
            require(trimmedEmail.isNotBlank()) { "Please enter your email address." }
            if (isFirebaseAvailable && firebaseAuth != null) {
                firebaseAuth!!.sendPasswordResetEmail(trimmedEmail).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Password reset failed: ${e.message}", e)
            Result.failure(e)
        }

    suspend fun refreshCurrentUserProfile() {
        val firebaseUser = firebaseAuth?.currentUser ?: return
        val db = firestore ?: return
        val fetched = FirestoreOperations.fetchUser(db, firebaseUser.uid, firebaseUser.email ?: "") ?: return
        setDemoMode(false)
        _currentUser.value = fetched
        partitionPostsForUser(fetched, latestAllPosts)
        refreshFriendsList(fetched.friendIds)
        checkIfUserPostedToday(fetched.uid)
    }

    fun signInAsGuest(demoUsername: String = "tasty_foodie") {
        firestoreSync.stop()
        setDemoMode(true)
        initializeSampleData()
        val guest = FirebaseAuthOperations.createGuestUser(demoUsername, getYesterdayDateString())
        _currentUser.value = guest
        checkIfUserPostedToday(guest.uid)
    }

    fun signOut() {
        firestoreSync.stop()
        if (isFirebaseAvailable) {
            firebaseAuth?.signOut()
        }
        setDemoMode(!isFirebaseAvailable)
        latestAllPosts = emptyList()
        _currentUser.value = null
        _feedPosts.value = emptyList()
        _discoveryPosts.value = emptyList()
        _userPosts.value = emptyList()
        _friends.value = emptyList()
        _pendingRequests.value = emptyList()
        _blockedUsers.value = emptyList()
        _hasPostedToday.value = false
    }

    private fun startFirestoreSync(uid: String) {
        val db = firestore ?: return
        firestoreSync.start(
            db = db,
            uid = uid,
            onRemoteUser = { remoteUser ->
                val email = firebaseAuth?.currentUser?.email ?: _currentUser.value?.email.orEmpty()
                val hydratedUser = remoteUser.copy(email = email)
                val previousFriendIds = _currentUser.value?.friendIds
                _currentUser.value = hydratedUser
                partitionPostsForUser(hydratedUser, latestAllPosts)

                if (previousFriendIds != hydratedUser.friendIds || _friends.value.isEmpty()) {
                    syncScope.launch { refreshFriendsList(hydratedUser.friendIds) }
                }
            },
            onBlockedUsersUpdated = { blocked ->
                _blockedUsers.value = blocked
                _currentUser.value?.let { partitionPostsForUser(it, latestAllPosts) }
            },
            onAllPostsUpdated = { postsWithReactions ->
                latestAllPosts = postsWithReactions
                _currentUser.value?.let { activeUser ->
                    partitionPostsForUser(activeUser, postsWithReactions)
                    checkIfUserPostedToday(activeUser.uid)
                }
            },
            onUserPostsUpdated = { postsWithReactions ->
                _userPosts.value = postsWithReactions
                checkIfUserPostedToday(uid)
            },
            onPendingRequestsUpdated = { requests ->
                _pendingRequests.value = requests
            },
            onAcceptedFriendIds = { acceptedFriendIds ->
                syncScope.launch { reconcileAcceptedFriends(uid, acceptedFriendIds) }
            },
        )
    }

    private suspend fun reconcileAcceptedFriends(
        uid: String,
        acceptedFriendIds: List<String>,
    ) {
        val db = firestore ?: return
        val activeUser = _currentUser.value?.takeIf { it.uid == uid } ?: return
        val missingIds = acceptedFriendIds.filterNot { it in activeUser.friendIds }
        if (missingIds.isEmpty()) return
        try {
            FirestoreOperations.addFriendIds(db, uid, missingIds)
            val updatedFriendIds = (activeUser.friendIds + missingIds).distinct()
            val updatedUser = activeUser.copy(friendIds = updatedFriendIds)
            _currentUser.value = updatedUser
            refreshFriendsList(updatedFriendIds)
            partitionPostsForUser(updatedUser, latestAllPosts)
        } catch (e: Exception) {
            Log.w(tag, "Failed to reconcile accepted friends: ${e.message}")
        }
    }

    private fun partitionPostsForUser(
        user: User,
        allPosts: List<FoodPost>,
    ) {
        val blockedIds = ModerationLogic.toBlockedUserIds(_blockedUsers.value)
        val visiblePosts = ModerationLogic.filterOutBlockedPosts(allPosts, blockedIds)
        val friendSet = user.friendIds.toSet()
        _feedPosts.value = visiblePosts.filter { it.userId == user.uid || it.userId in friendSet }
        _discoveryPosts.value = visiblePosts.filter { it.userId != user.uid && it.userId !in friendSet }
    }

    private suspend fun refreshFriendsList(friendIds: List<String>) {
        val db = firestore ?: return
        try {
            _friends.value = FirestoreOperations.fetchUsersByIds(db, friendIds)
        } catch (e: Exception) {
            Log.w(tag, "Failed to refresh friends list: ${e.message}")
        }
    }

    suspend fun refreshFeeds() {
        val user = _currentUser.value ?: return
        val db = firestore ?: return
        if (!isCloudSyncActive) return
        try {
            val snapshot = FirestoreOperations.fetchRefreshSnapshot(db, user)
            _currentUser.value = snapshot.user
            _friends.value = snapshot.friends
            _blockedUsers.value = snapshot.blockedUsers
            latestAllPosts = snapshot.allPosts
            partitionPostsForUser(snapshot.user, snapshot.allPosts)
            _userPosts.value = snapshot.ownPosts
            checkIfUserPostedToday(snapshot.user.uid)
        } catch (e: Exception) {
            Log.w(tag, "Refresh feeds failed: ${e.message}")
        }
    }

    // ==========================================
    // FOOD POSTS & MEMORIES
    // ==========================================

    fun checkIfUserPostedToday(userId: String) {
        val today = getTodayDateString()
        val hasPosted =
            _feedPosts.value.any { it.userId == userId && it.dateString == today } ||
                _userPosts.value.any { it.userId == userId && it.dateString == today } ||
                _currentUser.value?.let { it.uid == userId && it.lastPostDate == today } == true
        _hasPostedToday.value = hasPosted
    }

    suspend fun createFoodPost(
        foodImageUri: String,
        selfieImageUri: String,
        caption: String,
        foodType: FoodType,
        restaurantInfo: RestaurantInfo?,
        recipeInfo: RecipeInfo?,
        locationTag: String = "",
    ): Result<FoodPost> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val nowMillis = System.currentTimeMillis()
        val today = getTodayDateString()
        val postId = UUID.randomUUID().toString()
        val (isLate, lateMinutes) = DailyBiteEvaluator.evaluateTimeliness(nowMillis, today)
        val existingPostDates =
            (_userPosts.value + _feedPosts.value)
                .filter { it.userId == user.uid }
                .map { it.dateString }
                .toSet()
        val nextStreak =
            DailyBiteEvaluator.computeNextStreak(
                currentStreak = user.streakCount,
                lastPostDate = user.lastPostDate,
                existingPostDates = existingPostDates,
                today = today,
                yesterday = getYesterdayDateString(),
            )

        return try {
            val resolvedFoodUrl =
                if (isCloudSyncActive) ImageDataUriEncoder.encodeIfLocal(appContext, foodImageUri, 768, 300_000) else foodImageUri
            val resolvedSelfieUrl =
                if (isCloudSyncActive) ImageDataUriEncoder.encodeIfLocal(appContext, selfieImageUri, 420, 130_000) else selfieImageUri
            val newPost =
                ModerationLogic.buildFoodPost(
                    postId = postId,
                    user = user,
                    timestamp = nowMillis,
                    dateString = today,
                    timeliness = isLate to lateMinutes,
                    details =
                        NewPostDetails(
                            foodImageUrl = resolvedFoodUrl,
                            selfieImageUrl = resolvedSelfieUrl,
                            caption = caption,
                            foodType = foodType,
                            restaurantInfo = restaurantInfo,
                            recipeInfo = recipeInfo,
                            locationTag = locationTag,
                        ),
                )
            val updatedUser = user.copy(streakCount = nextStreak, lastPostDate = today)

            val db = firestore
            if (isCloudSyncActive && db != null) {
                FirestoreOperations.savePostAndUserStreak(db, newPost, updatedUser)
            }

            latestAllPosts = listOf(newPost) + latestAllPosts.filterNot { it.id == postId }
            _feedPosts.value = listOf(newPost) + _feedPosts.value.filterNot { it.id == postId }
            _userPosts.value = listOf(newPost) + _userPosts.value.filterNot { it.id == postId }
            if (isDemoSession) {
                _discoveryPosts.value = listOf(newPost) + _discoveryPosts.value.filterNot { it.id == postId }
            }
            _currentUser.value = updatedUser
            _hasPostedToday.value = true
            Result.success(newPost)
        } catch (e: Exception) {
            Log.e(tag, "Failed to create post: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun addReaction(
        postId: String,
        emoji: String,
    ): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val existingPost =
            (_feedPosts.value + _discoveryPosts.value + _userPosts.value).firstOrNull { it.id == postId }
        val isRemoving = existingPost?.reactions?.firstOrNull { it.userId == user.uid }?.emoji == emoji
        val newReaction = FoodReaction(userId = user.uid, username = user.username, emoji = emoji)

        val previousFeed = _feedPosts.value
        val previousDiscovery = _discoveryPosts.value
        val previousUserPosts = _userPosts.value

        _feedPosts.value = ModerationLogic.applyReaction(previousFeed, postId, user.uid, newReaction, isRemoving)
        _discoveryPosts.value = ModerationLogic.applyReaction(previousDiscovery, postId, user.uid, newReaction, isRemoving)
        _userPosts.value = ModerationLogic.applyReaction(previousUserPosts, postId, user.uid, newReaction, isRemoving)

        return try {
            val db = firestore
            if (isCloudSyncActive && db != null) {
                FirestoreOperations.updateReaction(db, postId, user.uid, newReaction, isRemoving)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to update reaction in firestore: ${e.message}", e)
            _feedPosts.value = previousFeed
            _discoveryPosts.value = previousDiscovery
            _userPosts.value = previousUserPosts
            Result.failure(e)
        }
    }

    fun getMemories(): List<FoodPost> {
        val user = _currentUser.value ?: return emptyList()
        return _userPosts.value.filter { it.userId == user.uid }.sortedByDescending { it.timestamp }
    }

    suspend fun updateUserProfile(
        displayName: String,
        bio: String,
        photoUri: String,
    ): Result<User> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val cleanDisplayName = displayName.trim()
        val cleanBio = bio.trim()
        ModerationLogic.validateProfileUpdate(cleanDisplayName, cleanBio)?.let {
            return Result.failure(IllegalArgumentException(it))
        }

        return try {
            val resolvedPhotoUrl =
                if (isCloudSyncActive && photoUri.isNotBlank() && photoUri != user.photoUrl) {
                    ImageDataUriEncoder.encodeIfLocal(appContext, photoUri, 360, 110_000)
                } else if (photoUri.isNotBlank() && photoUri != user.photoUrl) {
                    photoUri
                } else {
                    user.photoUrl
                }
            val updatedUser = user.copy(displayName = cleanDisplayName, bio = cleanBio, photoUrl = resolvedPhotoUrl)
            val db = firestore
            if (isCloudSyncActive && db != null) {
                FirestoreOperations.saveUserProfile(db, updatedUser, merge = true)
            }
            _currentUser.value = updatedUser
            Result.success(updatedUser)
        } catch (e: Exception) {
            Log.e(tag, "Profile update failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes the signed-in user's account and app-owned data.
     *
     * Firebase Authentication requires a recent sign-in for some accounts. The
     * caller should surface the failure and ask the user to reauthenticate.
     */
    suspend fun deleteAccount(): Result<Unit> =
        try {
            val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
            val auth = firebaseAuth
            val db = firestore
            if (isCloudSyncActive && auth != null && db != null) {
                FirestoreOperations.deleteAllUserData(db, user.uid)
                auth.currentUser?.delete()?.await()
            }
            signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Account deletion failed", e)
            Result.failure(e)
        }

    // ==========================================
    // FRIENDS SYSTEM
    // ==========================================

    suspend fun sendFriendRequest(targetUsername: String): Result<String> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val cleanUsername = targetUsername.trim().removePrefix("@").lowercase()
        val validationError =
            when {
                cleanUsername.isBlank() -> "Please enter a username."
                cleanUsername == user.username.lowercase() -> "You cannot add yourself as a friend!"
                else -> null
            }
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }

        val db = firestore
        if (isCloudSyncActive && db != null) {
            return try {
                FirestoreOperations.sendFriendRequest(db, user, cleanUsername, _pendingRequests.value)
            } catch (e: Exception) {
                Log.e(tag, "Failed to send friend request: ${e.message}", e)
                Result.failure(e)
            }
        }

        val target = sampleUsers.find { it.username.equals(cleanUsername, ignoreCase = true) }
        val req =
            FriendRequest(
                id = UUID.randomUUID().toString(),
                fromUserId = user.uid,
                fromUsername = user.username,
                fromDisplayName = user.displayName,
                fromPhotoUrl = user.photoUrl,
                toUserId = target?.uid ?: "target_${UUID.randomUUID()}",
                status = FriendRequestStatus.PENDING,
            )
        _pendingRequests.value = _pendingRequests.value + req
        return Result.success("Friend request sent to @$cleanUsername!")
    }

    suspend fun acceptFriendRequest(requestId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val request =
            _pendingRequests.value.find { it.id == requestId }
                ?: return Result.failure(IllegalStateException("Request not found"))

        val db = firestore
        if (isCloudSyncActive && db != null) {
            return try {
                FirestoreOperations.acceptFriendRequest(db, user.uid, requestId, request.fromUserId)
                val updatedFriendIds = (user.friendIds + request.fromUserId).distinct()
                val updatedUser = user.copy(friendIds = updatedFriendIds)
                _currentUser.value = updatedUser
                _pendingRequests.value = _pendingRequests.value.filterNot { it.id == requestId }
                refreshFriendsList(updatedFriendIds)
                partitionPostsForUser(updatedUser, latestAllPosts)
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(tag, "Failed to accept friend request: ${e.message}", e)
                Result.failure(e)
            }
        }

        val newFriend =
            sampleUsers.find { it.uid == request.fromUserId } ?: User(
                uid = request.fromUserId,
                username = request.fromUsername,
                displayName = request.fromDisplayName,
                photoUrl = request.fromPhotoUrl,
            )
        val currentFriends = _friends.value.toMutableList()
        if (currentFriends.none { it.uid == newFriend.uid }) {
            currentFriends.add(newFriend)
            _friends.value = currentFriends
        }
        _pendingRequests.value = _pendingRequests.value.filterNot { it.id == requestId }
        return Result.success(Unit)
    }

    suspend fun declineFriendRequest(requestId: String): Result<Unit> {
        val previousPending = _pendingRequests.value
        _pendingRequests.value = previousPending.filterNot { it.id == requestId }

        val db = firestore
        if (isCloudSyncActive && db != null) {
            return try {
                FirestoreOperations.declineFriendRequest(db, requestId)
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(tag, "Failed to decline friend request: ${e.message}", e)
                _pendingRequests.value = previousPending
                Result.failure(e)
            }
        }
        return Result.success(Unit)
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val target = (_userPosts.value + _feedPosts.value).firstOrNull { it.id == postId }
        if (target != null && target.userId != user.uid) {
            return Result.failure(IllegalStateException("You can only delete your own posts."))
        }
        return runCatching {
            val db = firestore
            if (isCloudSyncActive && db != null) FirestoreModerationOperations.deletePost(db, postId)
            latestAllPosts = latestAllPosts.filterNot { it.id == postId }
            _feedPosts.value = _feedPosts.value.filterNot { it.id == postId }
            _discoveryPosts.value = _discoveryPosts.value.filterNot { it.id == postId }
            _userPosts.value = _userPosts.value.filterNot { it.id == postId }
            checkIfUserPostedToday(user.uid)
        }.onFailure { Log.e(tag, "Failed to delete post $postId", it) }
    }

    suspend fun reportPost(
        post: FoodPost,
        reason: String,
        details: String = "",
    ): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val report = ModerationLogic.buildPostReport(user.uid, post, reason, details)
        return runCatching {
            val db = firestore
            if (isCloudSyncActive && db != null) FirestoreModerationOperations.submitReport(db, report)
        }.onFailure { Log.e(tag, "Failed to submit report for post ${post.id}", it) }
    }

    suspend fun blockUser(
        targetUserId: String,
        targetUsername: String,
    ): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        if (!ModerationLogic.canBlockUser(user.uid, targetUserId)) {
            return Result.failure(IllegalArgumentException("You cannot block yourself."))
        }
        val blocked = BlockedUser(blockedUserId = targetUserId, username = targetUsername.trim().take(40))
        return runCatching {
            val db = firestore
            if (isCloudSyncActive && db != null) FirestoreModerationOperations.blockUser(db, user.uid, blocked)
            _blockedUsers.value = listOf(blocked) + _blockedUsers.value.filterNot { it.blockedUserId == targetUserId }
            partitionPostsForUser(user, latestAllPosts)
        }.onFailure { Log.e(tag, "Failed to block user $targetUserId", it) }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        return runCatching {
            val db = firestore
            if (isCloudSyncActive && db != null) FirestoreModerationOperations.unblockUser(db, user.uid, targetUserId)
            _blockedUsers.value = _blockedUsers.value.filterNot { it.blockedUserId == targetUserId }
            partitionPostsForUser(user, latestAllPosts)
        }.onFailure { Log.e(tag, "Failed to unblock user $targetUserId", it) }
    }

    private fun initializeSampleData() {
        val snapshot = DemoSeedData.createDemoSnapshot()
        latestAllPosts = (snapshot.feed + snapshot.discovery).distinctBy { it.id }
        _feedPosts.value = snapshot.feed
        _discoveryPosts.value = snapshot.discovery
        _userPosts.value = snapshot.memories
        _friends.value = snapshot.friends
        _pendingRequests.value = snapshot.pendingRequests
        _blockedUsers.value = emptyList()
    }
}
