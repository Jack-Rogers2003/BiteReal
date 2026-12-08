package com.example.myapplication.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.core.graphics.scale
import androidx.core.net.toUri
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
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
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

    private var userListener: ListenerRegistration? = null
    private var postsListener: ListenerRegistration? = null
    private var userPostsListener: ListenerRegistration? = null
    private var pendingRequestsListener: ListenerRegistration? = null
    private var outgoingRequestsListener: ListenerRegistration? = null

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

        fun getYesterdayDateString(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            return sdf.format(cal.time)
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
    // AUTHENTICATION & SESSION SYNC
    // ==========================================

    private fun restoreSignedInSession() {
        val firebaseUser = firebaseAuth?.currentUser ?: return
        val email = firebaseUser.email ?: ""
        val fallbackUsername =
            firebaseUser.displayName
                ?.trim()
                ?.replace(" ", "_")
                ?.lowercase()
                ?.ifBlank { null }
                ?: email.substringBefore("@").ifBlank { "foodie" }
        val user =
            User(
                uid = firebaseUser.uid,
                email = email,
                username = fallbackUsername,
                displayName = firebaseUser.displayName?.ifBlank { null } ?: fallbackUsername,
                photoUrl = firebaseUser.photoUrl?.toString() ?: "",
            )
        setDemoMode(false)
        _currentUser.value = user
        startFirestoreSync(user.uid)
    }

    suspend fun signInWithGoogle(idToken: String): Result<User> =
        try {
            if (isFirebaseAvailable && firebaseAuth != null) {
                require(idToken.isNotBlank()) { "Missing Google ID token." }
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = firebaseAuth!!.signInWithCredential(credential).await()
                val firebaseUser = authResult.user ?: throw IllegalStateException("Firebase user is null")
                val uid = firebaseUser.uid
                val email = firebaseUser.email ?: "user@google.com"
                val existing = fetchUserFromFirestore(uid, email)
                val user =
                    existing ?: User(
                        uid = uid,
                        email = email,
                        username =
                            (
                                firebaseUser.displayName?.replace(" ", "_")?.lowercase()
                                    ?: email.substringBefore("@").lowercase()
                            ).ifBlank { "foodie" },
                        displayName = firebaseUser.displayName ?: email.substringBefore("@"),
                        photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                    )
                if (existing == null && firestore != null) {
                    firestore!!
                        .collection("users")
                        .document(uid)
                        .set(user.toFirestoreMap())
                        .await()
                }
                setDemoMode(false)
                _currentUser.value = user
                startFirestoreSync(user.uid)
                Result.success(user)
            } else {
                setDemoMode(true)
                initializeSampleData()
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
                val resolvedEmail = firebaseUser.email ?: trimmedEmail
                val user =
                    fetchUserFromFirestore(uid, resolvedEmail) ?: User(
                        uid = uid,
                        email = resolvedEmail,
                        username = trimmedEmail.substringBefore("@").lowercase().ifBlank { "foodie" },
                        displayName =
                            firebaseUser.displayName?.ifBlank { null }
                                ?: trimmedEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
                        photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                    ).also { newUser ->
                        firestore
                            ?.collection("users")
                            ?.document(uid)
                            ?.set(newUser.toFirestoreMap())
                            ?.await()
                    }
                setDemoMode(false)
                _currentUser.value = user
                startFirestoreSync(user.uid)
                Result.success(user)
            } else {
                // In-memory demo auth
                setDemoMode(true)
                initializeSampleData()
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
                    .set(user.toFirestoreMap())
                    .await()
                setDemoMode(false)
                _currentUser.value = user
                startFirestoreSync(user.uid)
                Result.success(user)
            } else {
                setDemoMode(true)
                initializeSampleData()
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

    suspend fun refreshCurrentUserProfile() {
        val firebaseUser = firebaseAuth?.currentUser ?: return
        val fetched = fetchUserFromFirestore(firebaseUser.uid, firebaseUser.email ?: "") ?: return
        setDemoMode(false)
        _currentUser.value = fetched
        partitionPostsForUser(fetched, latestAllPosts)
        refreshFriendsList(fetched.friendIds)
        checkIfUserPostedToday(fetched.uid)
    }

    fun signInAsGuest(demoUsername: String = "tasty_foodie") {
        stopFirestoreSync()
        setDemoMode(true)
        initializeSampleData()
        val guest =
            User(
                uid = "guest_101",
                username = demoUsername,
                displayName = "Alex Gourmet",
                email = "$demoUsername@bitereal.app",
                photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                bio = "Always hunting for the best truffle pasta 🍝",
                streakCount = 4,
                lastPostDate = getYesterdayDateString(),
                friendIds = listOf("user_marco", "user_sophie", "user_kenji"),
            )
        _currentUser.value = guest
        checkIfUserPostedToday(guest.uid)
    }

    fun signOut() {
        stopFirestoreSync()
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
        _hasPostedToday.value = false
    }

    private suspend fun fetchUserFromFirestore(
        uid: String,
        fallbackEmail: String = "",
    ): User? =
        try {
            val doc =
                firestore
                    ?.collection("users")
                    ?.document(uid)
                    ?.get()
                    ?.await()
            doc?.toObject(User::class.java)?.let {
                if (it.email.isBlank() && fallbackEmail.isNotBlank()) it.copy(email = fallbackEmail) else it
            }
        } catch (e: Exception) {
            Log.w(tag, "Failed to fetch user $uid: ${e.message}")
            null
        }

    private fun startFirestoreSync(uid: String) {
        stopFirestoreSync()
        val db = firestore ?: return

        userListener =
            db
                .collection("users")
                .document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "User listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val remoteUser = snapshot?.toObject(User::class.java) ?: return@addSnapshotListener
                    val email = firebaseAuth?.currentUser?.email ?: _currentUser.value?.email.orEmpty()
                    val hydratedUser = remoteUser.copy(email = email)
                    val previousFriendIds = _currentUser.value?.friendIds
                    _currentUser.value = hydratedUser
                    partitionPostsForUser(hydratedUser, latestAllPosts)

                    if (previousFriendIds != hydratedUser.friendIds || _friends.value.isEmpty()) {
                        syncScope.launch {
                            refreshFriendsList(hydratedUser.friendIds)
                        }
                    }
                }

        postsListener =
            db
                .collection("posts")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(40)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Posts listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents ?: return@addSnapshotListener
                    syncScope.launch {
                        val rawPosts = docs.mapNotNull { it.toObject(FoodPost::class.java) }
                        val postsWithReactions = attachSubcollectionReactions(db, rawPosts)
                        latestAllPosts = postsWithReactions
                        val activeUser = _currentUser.value
                        if (activeUser != null) {
                            partitionPostsForUser(activeUser, postsWithReactions)
                            checkIfUserPostedToday(activeUser.uid)
                        }
                    }
                }

        userPostsListener =
            db
                .collection("posts")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "User posts listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents ?: return@addSnapshotListener
                    syncScope.launch {
                        val rawPosts =
                            docs
                                .mapNotNull { it.toObject(FoodPost::class.java) }
                                .sortedByDescending { it.timestamp }
                        val postsWithReactions = attachSubcollectionReactions(db, rawPosts)
                        _userPosts.value = postsWithReactions
                        checkIfUserPostedToday(uid)
                    }
                }

        pendingRequestsListener =
            db
                .collection("friendRequests")
                .whereEqualTo("toUserId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Pending requests listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents ?: return@addSnapshotListener
                    val requests =
                        docs
                            .mapNotNull { it.toObject(FriendRequest::class.java) }
                            .filter { it.status == FriendRequestStatus.PENDING }
                            .sortedByDescending { it.timestamp }
                    _pendingRequests.value = requests
                }

        outgoingRequestsListener =
            db
                .collection("friendRequests")
                .whereEqualTo("fromUserId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Outgoing requests listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents ?: return@addSnapshotListener
                    val acceptedFriendIds =
                        docs
                            .mapNotNull { it.toObject(FriendRequest::class.java) }
                            .filter { it.status == FriendRequestStatus.ACCEPTED && it.toUserId.isNotBlank() }
                            .map { it.toUserId }
                            .distinct()
                    if (acceptedFriendIds.isNotEmpty()) {
                        syncScope.launch {
                            reconcileAcceptedFriends(uid, acceptedFriendIds)
                        }
                    }
                }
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
            db
                .collection("users")
                .document(uid)
                .update("friendIds", FieldValue.arrayUnion(*missingIds.toTypedArray()))
                .await()
            val updatedFriendIds = (activeUser.friendIds + missingIds).distinct()
            val updatedUser = activeUser.copy(friendIds = updatedFriendIds)
            _currentUser.value = updatedUser
            refreshFriendsList(updatedFriendIds)
            partitionPostsForUser(updatedUser, latestAllPosts)
        } catch (e: Exception) {
            Log.w(tag, "Failed to reconcile accepted friends: ${e.message}")
        }
    }

    private fun stopFirestoreSync() {
        userListener?.remove()
        userListener = null
        postsListener?.remove()
        postsListener = null
        userPostsListener?.remove()
        userPostsListener = null
        pendingRequestsListener?.remove()
        pendingRequestsListener = null
        outgoingRequestsListener?.remove()
        outgoingRequestsListener = null
    }

    private fun partitionPostsForUser(
        user: User,
        allPosts: List<FoodPost>,
    ) {
        val friendSet = user.friendIds.toSet()
        _feedPosts.value = allPosts.filter { it.userId == user.uid || it.userId in friendSet }
        _discoveryPosts.value = allPosts.filter { it.userId != user.uid && it.userId !in friendSet }
    }

    private suspend fun attachSubcollectionReactions(
        db: FirebaseFirestore,
        posts: List<FoodPost>,
    ): List<FoodPost> =
        coroutineScope {
            posts
                .map { post ->
                    async {
                        try {
                            val reactionSnap =
                                db
                                    .collection("posts")
                                    .document(post.id)
                                    .collection("reactions")
                                    .get()
                                    .await()
                            val subReactions = reactionSnap.documents.mapNotNull { it.toObject(FoodReaction::class.java) }
                            if (subReactions.isNotEmpty() || post.reactions.isEmpty()) {
                                post.copy(reactions = subReactions)
                            } else {
                                post
                            }
                        } catch (e: Exception) {
                            Log.w(tag, "Failed loading reactions for ${post.id}: ${e.message}")
                            post
                        }
                    }
                }.awaitAll()
        }

    private suspend fun refreshFriendsList(friendIds: List<String>) {
        val db = firestore ?: return
        if (friendIds.isEmpty()) {
            _friends.value = emptyList()
            return
        }
        try {
            val loaded = mutableListOf<User>()
            friendIds.distinct().chunked(10).forEach { chunk ->
                val snap =
                    db
                        .collection("users")
                        .whereIn(FieldPath.documentId(), chunk)
                        .get()
                        .await()
                loaded.addAll(snap.documents.mapNotNull { it.toObject(User::class.java) })
            }
            _friends.value = loaded
        } catch (e: Exception) {
            Log.w(tag, "Failed to refresh friends list: ${e.message}")
        }
    }

    suspend fun refreshFeeds() {
        val user = _currentUser.value ?: return
        if (isDemoSession || !isFirebaseAvailable) return
        val db = firestore ?: return
        try {
            val refreshedUser = fetchUserFromFirestore(user.uid, user.email) ?: user
            _currentUser.value = refreshedUser

            val outgoingSnap =
                db
                    .collection("friendRequests")
                    .whereEqualTo("fromUserId", user.uid)
                    .get()
                    .await()
            val acceptedIds =
                outgoingSnap.documents
                    .mapNotNull { it.toObject(FriendRequest::class.java) }
                    .filter { it.status == FriendRequestStatus.ACCEPTED && it.toUserId.isNotBlank() }
                    .map { it.toUserId }
                    .distinct()
            reconcileAcceptedFriends(user.uid, acceptedIds)

            val activeUser = _currentUser.value ?: refreshedUser
            refreshFriendsList(activeUser.friendIds)

            val postsSnap =
                db
                    .collection("posts")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(40)
                    .get()
                    .await()
            val allPosts = attachSubcollectionReactions(db, postsSnap.documents.mapNotNull { it.toObject(FoodPost::class.java) })
            latestAllPosts = allPosts
            partitionPostsForUser(activeUser, allPosts)

            val ownSnap =
                db
                    .collection("posts")
                    .whereEqualTo("userId", user.uid)
                    .get()
                    .await()
            val ownPosts =
                attachSubcollectionReactions(
                    db,
                    ownSnap.documents.mapNotNull { it.toObject(FoodPost::class.java) }.sortedByDescending { it.timestamp },
                )
            _userPosts.value = ownPosts
            checkIfUserPostedToday(user.uid)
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

    private suspend fun uploadImageIfLocal(
        uriString: String,
        maxDimension: Int,
        maxBase64Chars: Int,
    ): String {
        if (uriString.isBlank()) return ""
        val parsed = uriString.toUri()
        val scheme = parsed.scheme.orEmpty()
        if (
            scheme.equals("http", ignoreCase = true) ||
            scheme.equals("https", ignoreCase = true) ||
            scheme.equals("data", ignoreCase = true)
        ) {
            return uriString
        }
        if (isDemoSession || !isFirebaseAvailable) {
            return uriString
        }
        return withContext(Dispatchers.IO) {
            encodeImageToDataUri(
                uri = parsed,
                maxDimension = maxDimension,
                maxBase64Chars = maxBase64Chars,
            ) ?: throw IllegalStateException("Unable to read or compress image.")
        }
    }

    private fun encodeImageToDataUri(
        uri: Uri,
        maxDimension: Int,
        maxBase64Chars: Int,
    ): String? =
        try {
            val orientation =
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                null
            } else {
                var sampleSize = 1
                while ((srcWidth / sampleSize) > maxDimension * 2 || (srcHeight / sampleSize) > maxDimension * 2) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded =
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOptions)
                    } ?: return null

                val oriented = applyExifOrientation(decoded, orientation)
                var currentBitmap = scaleBitmapToMaxDimension(oriented, maxDimension)
                val qualitySteps = listOf(76, 62, 48, 36)
                var encodedResult: String? = null

                for (scalePass in 0..2) {
                    for (quality in qualitySteps) {
                        val jpegBytes =
                            ByteArrayOutputStream().use { out ->
                                currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                                out.toByteArray()
                            }
                        val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                        if (dataUri.length <= maxBase64Chars) {
                            encodedResult = dataUri
                            break
                        }
                    }
                    if (encodedResult != null || scalePass == 2) break
                    val nextMax = (maxOf(currentBitmap.width, currentBitmap.height) * 0.7f).toInt().coerceAtLeast(160)
                    val shrunk = scaleBitmapToMaxDimension(currentBitmap, nextMax)
                    if (shrunk != currentBitmap) currentBitmap.recycle()
                    currentBitmap = shrunk
                }

                currentBitmap.recycle()
                encodedResult
            }
        } catch (e: Exception) {
            Log.w(tag, "Image compression failed for $uri: ${e.message}")
            null
        }

    private fun scaleBitmapToMaxDimension(
        bitmap: Bitmap,
        maxDimension: Int,
    ): Bitmap {
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height))
        if (scale >= 1f) return bitmap
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH).also {
            if (it != bitmap) bitmap.recycle()
        }
    }

    private fun applyExifOrientation(
        bitmap: Bitmap,
        orientation: Int,
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it != bitmap) bitmap.recycle()
        }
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
        val yesterday = getYesterdayDateString()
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
                yesterday = yesterday,
            )

        return try {
            val resolvedFoodUrl =
                uploadImageIfLocal(
                    uriString = foodImageUri,
                    maxDimension = 768,
                    maxBase64Chars = 300_000,
                )
            val resolvedSelfieUrl =
                uploadImageIfLocal(
                    uriString = selfieImageUri,
                    maxDimension = 420,
                    maxBase64Chars = 130_000,
                )

            val cleanCaption = caption.trim().take(500)
            val cleanLocation = locationTag.trim().take(120)

            val newPost =
                FoodPost(
                    id = postId,
                    userId = user.uid,
                    username = user.username,
                    userDisplayName = user.displayName,
                    userPhotoUrl = user.photoUrl,
                    foodImageUrl = resolvedFoodUrl,
                    selfieImageUrl = resolvedSelfieUrl,
                    timestamp = nowMillis,
                    dateString = today,
                    isLate = isLate,
                    lateMinutes = lateMinutes,
                    caption = cleanCaption,
                    foodType = foodType,
                    restaurantInfo = if (foodType == FoodType.RESTAURANT) restaurantInfo else null,
                    recipeInfo = if (foodType == FoodType.HOMEMADE) recipeInfo else null,
                    locationTag = cleanLocation,
                )

            val updatedUser =
                user.copy(
                    streakCount = nextStreak,
                    lastPostDate = today,
                )

            if (!isDemoSession && isFirebaseAvailable && firestore != null) {
                val db = firestore!!
                db
                    .collection("posts")
                    .document(postId)
                    .set(newPost)
                    .await()
                db
                    .collection("users")
                    .document(user.uid)
                    .set(updatedUser.toFirestoreMap(), SetOptions.merge())
                    .await()
            }

            // Update in-memory state immediately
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
        val existingUserReaction = existingPost?.reactions?.firstOrNull { it.userId == user.uid }
        val isRemoving = existingUserReaction?.emoji == emoji
        val newReaction =
            FoodReaction(
                userId = user.uid,
                username = user.username,
                emoji = emoji,
            )

        val previousFeed = _feedPosts.value
        val previousDiscovery = _discoveryPosts.value
        val previousUserPosts = _userPosts.value

        fun applyReactionUpdate(posts: List<FoodPost>): List<FoodPost> =
            posts.map { post ->
                if (post.id == postId) {
                    val withoutUser = post.reactions.filterNot { it.userId == user.uid }
                    val updatedReactions = if (isRemoving) withoutUser else withoutUser + newReaction
                    post.copy(reactions = updatedReactions)
                } else {
                    post
                }
            }

        _feedPosts.value = applyReactionUpdate(previousFeed)
        _discoveryPosts.value = applyReactionUpdate(previousDiscovery)
        _userPosts.value = applyReactionUpdate(previousUserPosts)

        return try {
            if (!isDemoSession && isFirebaseAvailable && firestore != null) {
                val reactionRef =
                    firestore!!
                        .collection("posts")
                        .document(postId)
                        .collection("reactions")
                        .document(user.uid)
                if (isRemoving) {
                    reactionRef.delete().await()
                } else {
                    reactionRef.set(newReaction).await()
                }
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

    // Memories lookup: Returns posts for a given date or user history
    fun getMemories(): List<FoodPost> {
        val user = _currentUser.value ?: return emptyList()
        return _userPosts.value.filter { it.userId == user.uid }.sortedByDescending { it.timestamp }
    }

    fun getMemoryForDate(dateString: String): FoodPost? {
        val user = _currentUser.value ?: return null
        return _userPosts.value.firstOrNull { it.userId == user.uid && it.dateString == dateString }
    }

    suspend fun updateUserProfile(
        displayName: String,
        bio: String,
        photoUri: String,
    ): Result<User> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val cleanDisplayName = displayName.trim()
        val cleanBio = bio.trim()
        if (cleanDisplayName.isBlank()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }
        if (cleanDisplayName.length > 80) {
            return Result.failure(IllegalArgumentException("Display name must be 80 characters or fewer."))
        }
        if (cleanBio.length > 240) {
            return Result.failure(IllegalArgumentException("Bio must be 240 characters or fewer."))
        }

        return try {
            val resolvedPhotoUrl =
                if (photoUri.isNotBlank() && photoUri != user.photoUrl) {
                    uploadImageIfLocal(
                        uriString = photoUri,
                        maxDimension = 360,
                        maxBase64Chars = 110_000,
                    )
                } else {
                    user.photoUrl
                }
            val updatedUser =
                user.copy(
                    displayName = cleanDisplayName,
                    bio = cleanBio,
                    photoUrl = resolvedPhotoUrl,
                )
            if (!isDemoSession && isFirebaseAvailable && firestore != null) {
                firestore!!
                    .collection("users")
                    .document(user.uid)
                    .set(updatedUser.toFirestoreMap(), SetOptions.merge())
                    .await()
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
            if (!isDemoSession && isFirebaseAvailable && firebaseAuth != null && firestore != null) {
                val db = firestore!!

                val posts =
                    db
                        .collection("posts")
                        .whereEqualTo("userId", user.uid)
                        .get()
                        .await()
                for (postDoc in posts.documents) {
                    val reactionDocs =
                        postDoc.reference
                            .collection("reactions")
                            .get()
                            .await()
                    if (!reactionDocs.isEmpty) {
                        val reactionBatch = db.batch()
                        reactionDocs.documents.forEach { reactionBatch.delete(it.reference) }
                        reactionBatch.commit().await()
                    }
                }

                val outgoingReqs =
                    db
                        .collection("friendRequests")
                        .whereEqualTo("fromUserId", user.uid)
                        .get()
                        .await()
                val incomingReqs =
                    db
                        .collection("friendRequests")
                        .whereEqualTo("toUserId", user.uid)
                        .get()
                        .await()

                val allRefsToDelete =
                    (
                        posts.documents.map { it.reference } +
                            outgoingReqs.documents.map { it.reference } +
                            incomingReqs.documents.map { it.reference } +
                            db.collection("users").document(user.uid)
                    ).distinctBy { it.path }

                allRefsToDelete.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }
                firebaseAuth!!.currentUser?.delete()?.await()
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
        if (cleanUsername.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a username."))
        }
        if (cleanUsername == user.username.lowercase()) {
            return Result.failure(IllegalArgumentException("You cannot add yourself as a friend!"))
        }

        if (!isDemoSession && isFirebaseAvailable && firestore != null) {
            return try {
                val db = firestore!!
                val userQuery =
                    db
                        .collection("users")
                        .whereEqualTo("username", cleanUsername)
                        .limit(1)
                        .get()
                        .await()
                val targetDoc =
                    userQuery.documents.firstOrNull()
                        ?: return Result.failure(IllegalArgumentException("User @$cleanUsername was not found."))
                val target =
                    targetDoc.toObject(User::class.java)
                        ?: return Result.failure(IllegalArgumentException("User @$cleanUsername was not found."))

                if (target.uid == user.uid) {
                    return Result.failure(IllegalArgumentException("You cannot add yourself as a friend!"))
                }
                if (user.friendIds.contains(target.uid)) {
                    return Result.failure(IllegalArgumentException("You are already friends with @$cleanUsername!"))
                }
                if (_pendingRequests.value.any { it.fromUserId == target.uid && it.status == FriendRequestStatus.PENDING }) {
                    return Result.failure(IllegalArgumentException("@$cleanUsername already sent you a request — accept it below!"))
                }

                val existingOutgoing =
                    db
                        .collection("friendRequests")
                        .whereEqualTo("fromUserId", user.uid)
                        .get()
                        .await()
                val alreadyPending =
                    existingOutgoing.documents
                        .mapNotNull { it.toObject(FriendRequest::class.java) }
                        .any { it.toUserId == target.uid && it.status == FriendRequestStatus.PENDING }
                if (alreadyPending) {
                    return Result.failure(IllegalArgumentException("Friend request already sent to @$cleanUsername."))
                }

                val req =
                    FriendRequest(
                        id = UUID.randomUUID().toString(),
                        fromUserId = user.uid,
                        fromUsername = user.username,
                        fromDisplayName = user.displayName,
                        fromPhotoUrl = user.photoUrl,
                        toUserId = target.uid,
                        status = FriendRequestStatus.PENDING,
                    )
                db
                    .collection("friendRequests")
                    .document(req.id)
                    .set(req)
                    .await()
                Result.success("Friend request sent to @$cleanUsername!")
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

        val pending = _pendingRequests.value.toMutableList()
        pending.add(req)
        _pendingRequests.value = pending
        return Result.success("Friend request sent to @$cleanUsername!")
    }

    suspend fun acceptFriendRequest(requestId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not logged in"))
        val request =
            _pendingRequests.value.find { it.id == requestId }
                ?: return Result.failure(IllegalStateException("Request not found"))

        if (!isDemoSession && isFirebaseAvailable && firestore != null) {
            return try {
                val db = firestore!!
                db
                    .collection("friendRequests")
                    .document(requestId)
                    .update("status", FriendRequestStatus.ACCEPTED.name)
                    .await()
                db
                    .collection("users")
                    .document(user.uid)
                    .update("friendIds", FieldValue.arrayUnion(request.fromUserId))
                    .await()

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

        // Demo mode in-memory update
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

        if (!isDemoSession && isFirebaseAvailable && firestore != null) {
            return try {
                firestore!!
                    .collection("friendRequests")
                    .document(requestId)
                    .update("status", FriendRequestStatus.DECLINED.name)
                    .await()
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(tag, "Failed to decline friend request: ${e.message}", e)
                _pendingRequests.value = previousPending
                Result.failure(e)
            }
        }
        return Result.success(Unit)
    }

    private fun User.toFirestoreMap(): Map<String, Any> =
        mapOf(
            "uid" to uid,
            "username" to username,
            "displayName" to displayName,
            "photoUrl" to photoUrl,
            "bio" to bio,
            "streakCount" to streakCount,
            "friendIds" to friendIds,
            "lastPostDate" to lastPostDate,
        )

    // ==========================================
    // SAMPLE / SEEDED DATA (DEMO MODE ONLY)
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
