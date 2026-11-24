package com.example.myapplication.data.repository

import android.content.Context
import android.util.Log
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
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private var firebaseAuth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null
    private var storage: FirebaseStorage? = null
    private var isFirebaseAvailable = false

    val isFirebaseConfigured: Boolean
        get() = isFirebaseAvailable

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

    private val _hasPostedToday = MutableStateFlow(false)
    val hasPostedToday = _hasPostedToday.asStateFlow()

    init {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                firebaseAuth = FirebaseAuth.getInstance()
                firestore = FirebaseFirestore.getInstance()
                storage = FirebaseStorage.getInstance()
                isFirebaseAvailable = true
                Log.d(tag, "Firebase initialized successfully.")
            } else {
                Log.w(tag, "FirebaseApp not initialized. Using in-memory demo data.")
            }
        } catch (e: Exception) {
            Log.e(tag, "Firebase initialization error: ${e.message}")
            isFirebaseAvailable = false
        }

        // Initialize fallback/sample data
        initializeSampleData()

        // Restore signed-in Firebase session if present
        restoreSignedInUserFromAuth()
    }

    companion object {
        @Volatile
        private var instance: FirebaseFoodRepository? = null

        val sampleUsers =
            listOf(
                User(
                    uid = "user_marco",
                    username = "chef_marco",
                    displayName = "Marco Rossi",
                    photoUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150",
                    bio = "Artisan Sourdough & Handmade Pasta nerd 🍝",
                    streakCount = 12,
                ),
                User(
                    uid = "user_sophie",
                    username = "sophie_eats",
                    displayName = "Sophie Lin",
                    photoUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                    bio = "Matcha addict & ramen explorer in Tokyo 🍜🍵",
                    streakCount = 8,
                ),
                User(
                    uid = "user_kenji",
                    username = "taco_kenji",
                    displayName = "Kenji Lopez",
                    photoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150",
                    bio = "Street food hunter & homemade carnitas fanatic 🌮",
                    streakCount = 15,
                ),
            )

        fun getInstance(context: Context): FirebaseFoodRepository =
            instance ?: synchronized(this) {
                instance ?: FirebaseFoodRepository(context.applicationContext).also { instance = it }
            }

        fun getTodayDateString(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            return sdf.format(Date())
        }

        fun getFormattedDate(timestamp: Long): String {
            val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }

        fun getDayKey(timestamp: Long): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
    }

    // ==========================================
    // AUTHENTICATION
    // ==========================================

    suspend fun signInWithGoogle(idToken: String): Result<User> =
        try {
            if (isFirebaseAvailable && firebaseAuth != null) {
                require(idToken.isNotBlank()) { "Missing Google ID token." }
                val credential =
                    com.google.firebase.auth.GoogleAuthProvider
                        .getCredential(idToken, null)
                val authResult = firebaseAuth!!.signInWithCredential(credential).await()
                val firebaseUser = authResult.user ?: throw IllegalStateException("Firebase user is null")
                val uid = firebaseUser.uid
                val email = firebaseUser.email ?: "user@google.com"
                val existing = fetchUserFromFirestore(uid)
                val user =
                    existing ?: User(
                        uid = uid,
                        email = email,
                        username = (firebaseUser.displayName?.replace(" ", "_")?.lowercase() ?: email.substringBefore("@")),
                        displayName = firebaseUser.displayName ?: email.substringBefore("@"),
                        photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                    )
                if (existing == null && firestore != null) {
                    firestore!!
                        .collection("users")
                        .document(uid)
                        .set(user)
                        .await()
                }
                _currentUser.value = user
                checkIfUserPostedToday(user.uid)
                Result.success(user)
            } else {
                val user =
                    User(
                        uid = "google_user_1",
                        email = "google_foodie@gmail.com",
                        username = "google_foodie",
                        displayName = "Google Foodie",
                        photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                        streakCount = 2,
                    )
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
            if (isFirebaseAvailable && firebaseAuth != null) {
                val authResult = firebaseAuth!!.signInWithEmailAndPassword(trimmedEmail, pass).await()
                val firebaseUser = authResult.user ?: throw IllegalStateException("User is null")
                val uid = firebaseUser.uid
                val user =
                    fetchUserFromFirestore(uid) ?: User(
                        uid = uid,
                        email = firebaseUser.email ?: trimmedEmail,
                        username = trimmedEmail.substringBefore("@"),
                        displayName =
                            firebaseUser.displayName?.ifBlank { null }
                                ?: trimmedEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
                        photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                    )
                _currentUser.value = user
                checkIfUserPostedToday(user.uid)
                Result.success(user)
            } else {
                // In-memory demo auth
                val user =
                    sampleUsers.find { it.email.equals(trimmedEmail, ignoreCase = true) }
                        ?: User(
                            uid = "user_current",
                            email = trimmedEmail,
                            username = trimmedEmail.substringBefore("@"),
                            displayName = trimmedEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
                            streakCount = 3,
                        )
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
            if (isFirebaseAvailable && firebaseAuth != null && firestore != null) {
                val authResult = firebaseAuth!!.createUserWithEmailAndPassword(trimmedEmail, pass).await()
                val uid = authResult.user?.uid ?: throw IllegalStateException("UID is null")
                val user =
                    User(
                        uid = uid,
                        username = cleanUsername,
                        displayName = cleanDisplayName,
                        email = trimmedEmail,
                        streakCount = 0,
                        friendIds = emptyList(),
                    )
                firestore!!
                    .collection("users")
                    .document(uid)
                    .set(user)
                    .await()
                _currentUser.value = user
                checkIfUserPostedToday(user.uid)
                Result.success(user)
            } else {
                val user =
                    User(
                        uid = "user_${System.currentTimeMillis()}",
                        username = cleanUsername,
                        displayName = cleanDisplayName,
                        email = trimmedEmail,
                        streakCount = 1,
                    )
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

    private fun restoreSignedInUserFromAuth() {
        val firebaseUser = firebaseAuth?.currentUser ?: return
        val email = firebaseUser.email ?: ""
        val fallbackUsername =
            firebaseUser.displayName
                ?.trim()
                ?.replace(" ", "_")
                ?.lowercase()
                ?.ifBlank { null }
                ?: email.substringBefore("@").ifBlank { "foodie" }
        val restored =
            User(
                uid = firebaseUser.uid,
                email = email,
                username = fallbackUsername,
                displayName = firebaseUser.displayName?.ifBlank { null } ?: fallbackUsername,
                photoUrl = firebaseUser.photoUrl?.toString() ?: "",
            )
        _currentUser.value = restored
        checkIfUserPostedToday(restored.uid)
    }

    suspend fun refreshCurrentUserProfile() {
        val firebaseUser = firebaseAuth?.currentUser ?: return
        val fetched = fetchUserFromFirestore(firebaseUser.uid) ?: return
        _currentUser.value = fetched
        checkIfUserPostedToday(fetched.uid)
    }

    fun signInAsGuest(demoUsername: String = "tasty_foodie") {
        val guest =
            User(
                uid = "guest_101",
                username = demoUsername,
                displayName = "Alex Gourmet",
                email = "$demoUsername@bitereal.app",
                photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                bio = "Always hunting for the best truffle pasta 🍝",
                streakCount = 4,
                friendIds = listOf("user_marco", "user_sophie", "user_kenji"),
            )
        _currentUser.value = guest
        checkIfUserPostedToday(guest.uid)
    }

    fun signOut() {
        if (isFirebaseAvailable) {
            firebaseAuth?.signOut()
        }
        _currentUser.value = null
        _hasPostedToday.value = false
    }

    private suspend fun fetchUserFromFirestore(uid: String): User? =
        try {
            val doc =
                firestore
                    ?.collection("users")
                    ?.document(uid)
                    ?.get()
                    ?.await()
            doc?.toObject(User::class.java)
        } catch (e: Exception) {
            null
        }

    // ==========================================
    // FOOD POSTS & MEMORIES
    // ==========================================

    fun checkIfUserPostedToday(userId: String) {
        val today = getTodayDateString()
        val hasPosted =
            _feedPosts.value.any { it.userId == userId && it.dateString == today } ||
                _userPosts.value.any { it.userId == userId && it.dateString == today }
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
        val today = getTodayDateString()
        val postId = UUID.randomUUID().toString()

        val newPost =
            FoodPost(
                id = postId,
                userId = user.uid,
                username = user.username,
                userDisplayName = user.displayName,
                userPhotoUrl = user.photoUrl,
                foodImageUrl = foodImageUri,
                selfieImageUrl = selfieImageUri,
                timestamp = System.currentTimeMillis(),
                dateString = today,
                isLate = false,
                caption = caption,
                foodType = foodType,
                restaurantInfo = if (foodType == FoodType.RESTAURANT) restaurantInfo else null,
                recipeInfo = if (foodType == FoodType.HOMEMADE) recipeInfo else null,
                locationTag = locationTag,
            )

        return try {
            if (isFirebaseAvailable && firestore != null) {
                firestore!!
                    .collection("posts")
                    .document(postId)
                    .set(newPost)
                    .await()
            }
            // Update in-memory state
            val currentFeed = _feedPosts.value.toMutableList()
            currentFeed.add(0, newPost)
            _feedPosts.value = currentFeed

            val currentDiscovery = _discoveryPosts.value.toMutableList()
            currentDiscovery.add(0, newPost)
            _discoveryPosts.value = currentDiscovery

            val userHistory = _userPosts.value.toMutableList()
            userHistory.add(0, newPost)
            _userPosts.value = userHistory

            // Increase streak
            val updatedUser = user.copy(streakCount = user.streakCount + 1)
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
        val newReaction =
            FoodReaction(
                userId = user.uid,
                username = user.username,
                emoji = emoji,
            )

        val updatedFeed =
            _feedPosts.value.map { post ->
                if (post.id == postId) {
                    val existing = post.reactions.filterNot { it.userId == user.uid }
                    post.copy(reactions = existing + newReaction)
                } else {
                    post
                }
            }
        _feedPosts.value = updatedFeed

        val updatedDiscovery =
            _discoveryPosts.value.map { post ->
                if (post.id == postId) {
                    val existing = post.reactions.filterNot { it.userId == user.uid }
                    post.copy(reactions = existing + newReaction)
                } else {
                    post
                }
            }
        _discoveryPosts.value = updatedDiscovery

        if (isFirebaseAvailable && firestore != null) {
            try {
                firestore!!
                    .collection("posts")
                    .document(postId)
                    .update("reactions", updatedFeed.find { it.id == postId }?.reactions)
            } catch (e: Exception) {
                Log.e(tag, "Failed to update reaction in firestore: ${e.message}")
            }
        }
        return Result.success(Unit)
    }

    // Memories lookup: Returns posts for a given date or user history
    fun getMemories(): List<FoodPost> {
        val user = _currentUser.value ?: return emptyList()
        return _userPosts.value.filter { it.userId == user.uid }.sortedByDescending { it.timestamp }
    }

    fun getMemoryForDate(dateString: String): FoodPost? {
        val user = _currentUser.value ?: return null
        return _userPosts.value.firstOrNull { it.userId == user.uid && it.dateString == dateString }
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
            if (isFirebaseAvailable && firebaseAuth != null && firestore != null) {
                val posts =
                    firestore!!
                        .collection("posts")
                        .whereEqualTo("userId", user.uid)
                        .get()
                        .await()
                val batch = firestore!!.batch()
                posts.documents.forEach { batch.delete(it.reference) }
                batch.delete(firestore!!.collection("users").document(user.uid))
                batch.commit().await()
                firebaseAuth!!.currentUser?.delete()?.await()
            }
            signOut()
            _feedPosts.value = _feedPosts.value.filterNot { it.userId == user.uid }
            _discoveryPosts.value = _discoveryPosts.value.filterNot { it.userId == user.uid }
            _userPosts.value = _userPosts.value.filterNot { it.userId == user.uid }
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
        if (targetUsername.equals(user.username, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("You cannot add yourself as a friend!"))
        }

        val target = sampleUsers.find { it.username.equals(targetUsername, ignoreCase = true) }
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

        val pending = _pendingRequests.value.toMutableList()
        pending.add(req)
        _pendingRequests.value = pending
        return Result.success("Friend request sent to @$targetUsername!")
    }

    suspend fun acceptFriendRequest(requestId: String): Result<Unit> {
        val request =
            _pendingRequests.value.find { it.id == requestId }
                ?: return Result.failure(IllegalStateException("Request not found"))

        // Add to friends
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

        // Remove from pending
        _pendingRequests.value = _pendingRequests.value.filterNot { it.id == requestId }
        return Result.success(Unit)
    }

    suspend fun declineFriendRequest(requestId: String) {
        _pendingRequests.value = _pendingRequests.value.filterNot { it.id == requestId }
    }

    // ==========================================
    // SAMPLE / SEEDED DATA
    // ==========================================

    private fun initializeSampleData() {
        val today = getTodayDateString()

        // Dates for previous days
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = sdf.format(cal.time)

        cal.add(Calendar.DAY_OF_YEAR, -1)
        val twoDaysAgo = sdf.format(cal.time)

        cal.add(Calendar.DAY_OF_YEAR, -1)
        val threeDaysAgo = sdf.format(cal.time)

        val feed =
            listOf(
                FoodPost(
                    id = "post_1",
                    userId = "user_marco",
                    username = "chef_marco",
                    userDisplayName = "Marco Rossi",
                    userPhotoUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1551183053-bf91a1d81141?w=800", // Truffle Cacio e Pepe
                    selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 35, // 35 min ago
                    dateString = today,
                    isLate = false,
                    caption = "Freshly rolled tagliolini with black summer truffle and aged Pecorino Romano! 🧀",
                    foodType = FoodType.HOMEMADE,
                    recipeInfo =
                        RecipeInfo(
                            title = "Artisan Truffle Tagliolini",
                            prepTimeMinutes = 20,
                            cookTimeMinutes = 10,
                            difficulty = "Medium",
                            ingredients = listOf("Semolina flour (200g)", "2 whole eggs", "Fresh black truffle", "Pecorino Romano (80g)", "Black pepper"),
                            instructions = "Emulsify crushed black pepper with pasta water and grated pecorino. Swirl hot pasta until silky cream forms.",
                            chefTip = "Never add cream! The starch water + pecorino makes the magic emulsion.",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("guest_101", "tasty_foodie", "🤤"),
                            FoodReaction("user_sophie", "sophie_eats", "🧑‍🍳"),
                            FoodReaction("user_kenji", "taco_kenji", "🔥"),
                        ),
                ),
                FoodPost(
                    id = "post_2",
                    userId = "user_sophie",
                    username = "sophie_eats",
                    userDisplayName = "Sophie Lin",
                    userPhotoUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?w=800", // Tonkotsu Ramen
                    selfieImageUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 120, // 2 hrs ago
                    dateString = today,
                    isLate = true,
                    lateMinutes = 24,
                    caption = "Waited 45 mins in the rain for this rich 18-hour broth tonkotsu. Beyond worth it!",
                    foodType = FoodType.RESTAURANT,
                    restaurantInfo =
                        RestaurantInfo(
                            name = "Ichiran Shibuya",
                            location = "Tokyo, Japan",
                            priceTier = "$$",
                            rating = 5,
                            mustTryDish = "Signature Spicy Tonkotsu with Ajitama egg",
                            cuisine = "Japanese Ramen",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_marco", "chef_marco", "🤌"),
                            FoodReaction("user_kenji", "taco_kenji", "😋"),
                        ),
                ),
                FoodPost(
                    id = "post_3",
                    userId = "user_kenji",
                    username = "taco_kenji",
                    userDisplayName = "Kenji Lopez",
                    userPhotoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?w=800", // Street Tacos
                    selfieImageUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 240,
                    dateString = today,
                    isLate = false,
                    caption = "Birria quesatacos with rich consommé dipping broth. Crisp exterior, tender beef!",
                    foodType = FoodType.RESTAURANT,
                    restaurantInfo =
                        RestaurantInfo(
                            name = "La Taqueria del Sol",
                            location = "Austin, TX",
                            priceTier = "$",
                            rating = 5,
                            mustTryDish = "Birria Tacos with Consomé",
                            cuisine = "Mexican",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_marco", "chef_marco", "🔥"),
                        ),
                ),
            )

        _feedPosts.value = feed
        _friends.value = sampleUsers

        // Seed distinct global discovery feed for exploration
        val discovery =
            listOf(
                FoodPost(
                    id = "disc_1",
                    userId = "user_tokyo",
                    username = "tokyo_souffle",
                    userDisplayName = "Haruto Tanaka",
                    userPhotoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1528207776546-365bb710ee93?w=800", // Fluffy Pancakes
                    selfieImageUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 15,
                    dateString = today,
                    isLate = false,
                    caption = "Ultra jiggle soufflé pancakes with pure Uji matcha dusting! 🥞🍵",
                    foodType = FoodType.HOMEMADE,
                    recipeInfo =
                        RecipeInfo(
                            title = "Japanese Soufflé Pancakes",
                            prepTimeMinutes = 20,
                            cookTimeMinutes = 15,
                            difficulty = "Hard",
                            ingredients = listOf("Egg whites (whipped stiff)", "Cake flour", "Milk", "Matcha powder", "Powdered sugar"),
                            instructions = "Gently fold meringue into yolk batter. Cook low and slow with a splash of steam in the pan.",
                            chefTip = "Don't open the lid too early or the soufflé will deflate!",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_sophie", "sophie_eats", "🤤"),
                            FoodReaction("user_kenji", "taco_kenji", "🔥"),
                        ),
                ),
                FoodPost(
                    id = "disc_2",
                    userId = "user_napoli",
                    username = "napoli_pizzeria",
                    userDisplayName = "Gennaro Esposito",
                    userPhotoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=800", // Neapolitan Pizza
                    selfieImageUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 75,
                    dateString = today,
                    isLate = false,
                    caption = "90 seconds at 900°F in our oak wood oven. San Marzano tomatoes & fresh fior di latte 🍕",
                    foodType = FoodType.RESTAURANT,
                    restaurantInfo =
                        RestaurantInfo(
                            name = "Pizzeria Da Attilio",
                            location = "Naples, Italy",
                            priceTier = "$$",
                            rating = 5,
                            mustTryDish = "Pizza Margherita con Mozzarella di Bufala",
                            cuisine = "Neapolitan Pizza",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_marco", "chef_marco", "🤌"),
                        ),
                ),
                FoodPost(
                    id = "disc_3",
                    userId = "user_sydney",
                    username = "sydney_brunch",
                    userDisplayName = "Chloe Williams",
                    userPhotoUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1525351484163-7529414344d8?w=800", // Avocado toast
                    selfieImageUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 180,
                    dateString = today,
                    isLate = false,
                    caption = "Morning quick fuel! Toasted sourdough, ripe hass avocado, poached egg, and dukkah crunch 🥑✨",
                    foodType = FoodType.QUICK_BITE,
                    reactions =
                        listOf(
                            FoodReaction("guest_101", "tasty_foodie", "❤️"),
                            FoodReaction("user_sophie", "sophie_eats", "😋"),
                        ),
                ),
                FoodPost(
                    id = "disc_4",
                    userId = "user_paris",
                    username = "paris_boulangerie",
                    userDisplayName = "Lucie Martin",
                    userPhotoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                    foodImageUrl = "https://images.unsplash.com/photo-1555507036-ab1f4038808a?w=800", // Croissant
                    selfieImageUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400",
                    timestamp = System.currentTimeMillis() - 1000 * 60 * 300,
                    dateString = today,
                    isLate = true,
                    lateMinutes = 18,
                    caption = "Straight out of the oven! 72 layers of pure Normandy butter flakiness 🥐☕",
                    foodType = FoodType.QUICK_BITE,
                    reactions =
                        listOf(
                            FoodReaction("user_marco", "chef_marco", "🤤"),
                        ),
                ),
            )
        _discoveryPosts.value = discovery

        // Seed current user memory history for past days
        val memories =
            listOf(
                FoodPost(
                    id = "mem_1",
                    userId = "guest_101",
                    username = "tasty_foodie",
                    userDisplayName = "Alex Gourmet",
                    foodImageUrl = "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=800", // Rainbow Acai Bowl
                    selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                    timestamp = cal.apply { add(Calendar.DAY_OF_YEAR, 0) }.timeInMillis,
                    dateString = yesterday,
                    isLate = false,
                    caption = "Tropical dragonfruit & berry bowl with chia seeds and raw honey 🍓🍍",
                    foodType = FoodType.HOMEMADE,
                    recipeInfo =
                        RecipeInfo(
                            title = "Antioxidant Superfood Acai Bowl",
                            prepTimeMinutes = 10,
                            cookTimeMinutes = 0,
                            difficulty = "Easy",
                            ingredients = listOf("Frozen organic acai packet", "1 frozen banana", "Almond milk (100ml)", "Granola", "Blueberries", "Honey"),
                            instructions = "Blend frozen acai and banana until thick soft-serve consistency. Top with crunchy granola and fresh fruit.",
                            chefTip = "Keep the liquid minimal so your toppings don't sink!",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_sophie", "sophie_eats", "❤️"),
                            FoodReaction("user_marco", "chef_marco", "😋"),
                        ),
                ),
                FoodPost(
                    id = "mem_2",
                    userId = "guest_101",
                    username = "tasty_foodie",
                    userDisplayName = "Alex Gourmet",
                    foodImageUrl = "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=800", // Gourmet Cheeseburger
                    selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                    timestamp = cal.apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis,
                    dateString = twoDaysAgo,
                    isLate = true,
                    lateMinutes = 15,
                    caption = "Smash burger with caramelized onions and house smoked gouda cheese melt 🍔",
                    foodType = FoodType.RESTAURANT,
                    restaurantInfo =
                        RestaurantInfo(
                            name = "The Heritage Burger Bar",
                            location = "Downtown San Francisco",
                            priceTier = "$$",
                            rating = 5,
                            mustTryDish = "Double Truffle Smash Burger",
                            cuisine = "American Gourmet",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_kenji", "taco_kenji", "🤤"),
                            FoodReaction("user_marco", "chef_marco", "🔥"),
                        ),
                ),
                FoodPost(
                    id = "mem_3",
                    userId = "guest_101",
                    username = "tasty_foodie",
                    userDisplayName = "Alex Gourmet",
                    foodImageUrl = "https://images.unsplash.com/photo-1579871494447-9811cf80d66c?w=800", // Sushi platter
                    selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                    timestamp = cal.apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis,
                    dateString = threeDaysAgo,
                    isLate = false,
                    caption = "Chef's Omakase: Otoro, Uni, and fresh Tasmanian salmon nigiri 🍣",
                    foodType = FoodType.RESTAURANT,
                    restaurantInfo =
                        RestaurantInfo(
                            name = "Sushi Omakase Jin",
                            location = "San Francisco, CA",
                            priceTier = "$$$$",
                            rating = 5,
                            mustTryDish = "Aburi Otoro with Caviar",
                            cuisine = "Japanese Sushi",
                        ),
                    reactions =
                        listOf(
                            FoodReaction("user_sophie", "sophie_eats", "🤌"),
                        ),
                ),
            )

        _userPosts.value = memories

        _pendingRequests.value =
            listOf(
                FriendRequest(
                    id = "req_1",
                    fromUserId = "user_elena",
                    fromUsername = "baker_elena",
                    fromDisplayName = "Elena Rostova",
                    fromPhotoUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150",
                    status = FriendRequestStatus.PENDING,
                ),
            )
    }
}
