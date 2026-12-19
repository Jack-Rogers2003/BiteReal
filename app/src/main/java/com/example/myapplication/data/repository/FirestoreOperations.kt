package com.example.myapplication.data.repository

import android.util.Log
import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodReaction
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.FriendRequestStatus
import com.example.myapplication.data.model.User
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.UUID

internal data class FirestoreRefreshResult(
    val user: User,
    val friends: List<User>,
    val blockedUsers: List<BlockedUser>,
    val allPosts: List<FoodPost>,
    val ownPosts: List<FoodPost>,
)

internal fun User.toFirestoreMap(): Map<String, Any> =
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

internal object FirestoreOperations {
    private const val TAG = "FirestoreOps"
    private const val FRIEND_LOOKUP_BATCH_SIZE = 10
    private const val FIRESTORE_BATCH_LIMIT = 400
    private const val FEED_QUERY_LIMIT = 40L

    suspend fun fetchUser(
        db: FirebaseFirestore,
        uid: String,
        fallbackEmail: String = "",
    ): User? =
        try {
            val doc =
                db
                    .collection("users")
                    .document(uid)
                    .get()
                    .await()
            doc.toObject(User::class.java)?.let {
                if (it.email.isBlank() && fallbackEmail.isNotBlank()) it.copy(email = fallbackEmail) else it
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch user $uid: ${e.message}")
            null
        }

    suspend fun saveUserProfile(
        db: FirebaseFirestore,
        user: User,
        merge: Boolean = false,
    ) {
        val docRef = db.collection("users").document(user.uid)
        if (merge) {
            docRef.set(user.toFirestoreMap(), SetOptions.merge()).await()
        } else {
            docRef.set(user.toFirestoreMap()).await()
        }
    }

    suspend fun addFriendIds(
        db: FirebaseFirestore,
        uid: String,
        friendIds: List<String>,
    ) {
        if (friendIds.isEmpty()) return
        @Suppress("SpreadOperator") // Firebase FieldValue.arrayUnion requires vararg elements
        db
            .collection("users")
            .document(uid)
            .update("friendIds", FieldValue.arrayUnion(*friendIds.toTypedArray()))
            .await()
    }

    suspend fun fetchRefreshSnapshot(
        db: FirebaseFirestore,
        currentUser: User,
    ): FirestoreRefreshResult {
        val refreshedUser = fetchUser(db, currentUser.uid, currentUser.email) ?: currentUser
        val outgoingSnap =
            db
                .collection("friendRequests")
                .whereEqualTo("fromUserId", currentUser.uid)
                .get()
                .await()
        val acceptedIds =
            outgoingSnap.documents
                .mapNotNull { it.toObject(FriendRequest::class.java) }
                .filter { it.status == FriendRequestStatus.ACCEPTED && it.toUserId.isNotBlank() }
                .map { it.toUserId }
                .distinct()
        val missingIds = acceptedIds.filterNot { it in refreshedUser.friendIds }
        val effectiveUser =
            if (missingIds.isNotEmpty()) {
                addFriendIds(db, currentUser.uid, missingIds)
                refreshedUser.copy(friendIds = (refreshedUser.friendIds + missingIds).distinct())
            } else {
                refreshedUser
            }

        val friends = fetchUsersByIds(db, effectiveUser.friendIds)
        val blockedUsers = FirestoreModerationOperations.fetchBlockedUsers(db, currentUser.uid)
        val postsSnap =
            db
                .collection("posts")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(FEED_QUERY_LIMIT)
                .get()
                .await()
        val allPosts =
            attachSubcollectionReactions(
                db,
                postsSnap.documents.mapNotNull { it.toObject(FoodPost::class.java) },
            )
        val ownSnap =
            db
                .collection("posts")
                .whereEqualTo("userId", currentUser.uid)
                .get()
                .await()
        val ownPosts =
            attachSubcollectionReactions(
                db,
                ownSnap.documents.mapNotNull { it.toObject(FoodPost::class.java) }.sortedByDescending { it.timestamp },
            )
        return FirestoreRefreshResult(
            user = effectiveUser,
            friends = friends,
            blockedUsers = blockedUsers,
            allPosts = allPosts,
            ownPosts = ownPosts,
        )
    }

    suspend fun savePostAndUserStreak(
        db: FirebaseFirestore,
        post: FoodPost,
        updatedUser: User,
    ) {
        db
            .collection("posts")
            .document(post.id)
            .set(post)
            .await()
        saveUserProfile(db, updatedUser, merge = true)
    }

    suspend fun updateReaction(
        db: FirebaseFirestore,
        postId: String,
        userId: String,
        reaction: FoodReaction,
        remove: Boolean,
    ) {
        val reactionRef =
            db
                .collection("posts")
                .document(postId)
                .collection("reactions")
                .document(userId)
        if (remove) {
            reactionRef.delete().await()
        } else {
            reactionRef.set(reaction).await()
        }
    }

    suspend fun attachSubcollectionReactions(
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
                            Log.w(TAG, "Failed loading reactions for ${post.id}: ${e.message}")
                            post
                        }
                    }
                }.awaitAll()
        }

    suspend fun fetchUsersByIds(
        db: FirebaseFirestore,
        userIds: List<String>,
    ): List<User> {
        if (userIds.isEmpty()) return emptyList()
        val loaded = mutableListOf<User>()
        userIds.distinct().chunked(FRIEND_LOOKUP_BATCH_SIZE).forEach { chunk ->
            val snap =
                db
                    .collection("users")
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()
            loaded.addAll(snap.documents.mapNotNull { it.toObject(User::class.java) })
        }
        return loaded
    }

    suspend fun deleteAllUserData(
        db: FirebaseFirestore,
        uid: String,
    ) {
        val posts =
            db
                .collection("posts")
                .whereEqualTo("userId", uid)
                .get()
                .await()
        posts.documents.forEach { postDoc ->
            FirestoreModerationOperations.deleteReactionsForPost(db, postDoc.reference)
        }

        val outgoingReqs =
            db
                .collection("friendRequests")
                .whereEqualTo("fromUserId", uid)
                .get()
                .await()
        val incomingReqs =
            db
                .collection("friendRequests")
                .whereEqualTo("toUserId", uid)
                .get()
                .await()
        val blockedDocs =
            db
                .collection("users")
                .document(uid)
                .collection("blockedUsers")
                .get()
                .await()

        val allRefsToDelete =
            (
                posts.documents.map { it.reference } +
                    outgoingReqs.documents.map { it.reference } +
                    incomingReqs.documents.map { it.reference } +
                    blockedDocs.documents.map { it.reference } +
                    db.collection("users").document(uid)
            ).distinctBy { it.path }

        allRefsToDelete.chunked(FIRESTORE_BATCH_LIMIT).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    suspend fun sendFriendRequest(
        db: FirebaseFirestore,
        sender: User,
        cleanUsername: String,
        pendingRequests: List<FriendRequest>,
    ): Result<String> {
        val target = lookupUserByUsername(db, cleanUsername)
        val validationError =
            when {
                target == null -> {
                    "User @$cleanUsername was not found."
                }

                target.uid == sender.uid -> {
                    "You cannot add yourself as a friend!"
                }

                sender.friendIds.contains(target.uid) -> {
                    "You are already friends with @$cleanUsername!"
                }

                pendingRequests.any { it.fromUserId == target.uid && it.status == FriendRequestStatus.PENDING } -> {
                    "@$cleanUsername already sent you a request — accept it below!"
                }

                hasPendingOutgoingRequest(db, sender.uid, target.uid) -> {
                    "Friend request already sent to @$cleanUsername."
                }

                else -> {
                    null
                }
            }
        if (validationError != null || target == null) {
            return Result.failure(IllegalArgumentException(validationError ?: "User @$cleanUsername was not found."))
        }

        val req =
            FriendRequest(
                id = UUID.randomUUID().toString(),
                fromUserId = sender.uid,
                fromUsername = sender.username,
                fromDisplayName = sender.displayName,
                fromPhotoUrl = sender.photoUrl,
                toUserId = target.uid,
                status = FriendRequestStatus.PENDING,
            )
        db
            .collection("friendRequests")
            .document(req.id)
            .set(req)
            .await()
        return Result.success("Friend request sent to @$cleanUsername!")
    }

    suspend fun acceptFriendRequest(
        db: FirebaseFirestore,
        uid: String,
        requestId: String,
        fromUserId: String,
    ) {
        db
            .collection("friendRequests")
            .document(requestId)
            .update("status", FriendRequestStatus.ACCEPTED.name)
            .await()
        db
            .collection("users")
            .document(uid)
            .update("friendIds", FieldValue.arrayUnion(fromUserId))
            .await()
    }

    suspend fun declineFriendRequest(
        db: FirebaseFirestore,
        requestId: String,
    ) {
        db
            .collection("friendRequests")
            .document(requestId)
            .update("status", FriendRequestStatus.DECLINED.name)
            .await()
    }

    private suspend fun lookupUserByUsername(
        db: FirebaseFirestore,
        cleanUsername: String,
    ): User? {
        val userQuery =
            db
                .collection("users")
                .whereEqualTo("username", cleanUsername)
                .limit(1)
                .get()
                .await()
        return userQuery.documents.firstOrNull()?.toObject(User::class.java)
    }

    private suspend fun hasPendingOutgoingRequest(
        db: FirebaseFirestore,
        fromUid: String,
        toUid: String,
    ): Boolean {
        val existingOutgoing =
            db
                .collection("friendRequests")
                .whereEqualTo("fromUserId", fromUid)
                .get()
                .await()
        return existingOutgoing.documents
            .mapNotNull { it.toObject(FriendRequest::class.java) }
            .any { it.toUserId == toUid && it.status == FriendRequestStatus.PENDING }
    }
}
