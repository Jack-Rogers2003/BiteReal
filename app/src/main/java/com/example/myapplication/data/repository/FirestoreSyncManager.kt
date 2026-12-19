package com.example.myapplication.data.repository

import android.util.Log
import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.FriendRequestStatus
import com.example.myapplication.data.model.User
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class FirestoreSyncManager(
    private val scope: CoroutineScope,
) {
    private val tag = "FirestoreSync"

    private var userListener: ListenerRegistration? = null
    private var blockedUsersListener: ListenerRegistration? = null
    private var postsListener: ListenerRegistration? = null
    private var userPostsListener: ListenerRegistration? = null
    private var pendingRequestsListener: ListenerRegistration? = null
    private var outgoingRequestsListener: ListenerRegistration? = null

    fun start(
        db: FirebaseFirestore,
        uid: String,
        onRemoteUser: (User) -> Unit,
        onBlockedUsersUpdated: (List<BlockedUser>) -> Unit,
        onAllPostsUpdated: (List<FoodPost>) -> Unit,
        onUserPostsUpdated: (List<FoodPost>) -> Unit,
        onPendingRequestsUpdated: (List<FriendRequest>) -> Unit,
        onAcceptedFriendIds: (List<String>) -> Unit,
    ) {
        stop()

        userListener =
            db
                .collection("users")
                .document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "User listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    snapshot?.toObject(User::class.java)?.let(onRemoteUser)
                }

        blockedUsersListener =
            db
                .collection("users")
                .document(uid)
                .collection("blockedUsers")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Blocked users listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val blocked =
                        snapshot
                            ?.documents
                            ?.mapNotNull { it.toObject(BlockedUser::class.java) }
                            ?.sortedByDescending { it.timestamp }
                            .orEmpty()
                    onBlockedUsersUpdated(blocked)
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
                    scope.launch {
                        val rawPosts = docs.mapNotNull { it.toObject(FoodPost::class.java) }
                        onAllPostsUpdated(FirestoreOperations.attachSubcollectionReactions(db, rawPosts))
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
                    scope.launch {
                        val rawPosts =
                            docs
                                .mapNotNull { it.toObject(FoodPost::class.java) }
                                .sortedByDescending { it.timestamp }
                        onUserPostsUpdated(FirestoreOperations.attachSubcollectionReactions(db, rawPosts))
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
                    onPendingRequestsUpdated(requests)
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
                        onAcceptedFriendIds(acceptedFriendIds)
                    }
                }
    }

    fun stop() {
        userListener?.remove()
        userListener = null
        blockedUsersListener?.remove()
        blockedUsersListener = null
        postsListener?.remove()
        postsListener = null
        userPostsListener?.remove()
        userPostsListener = null
        pendingRequestsListener?.remove()
        pendingRequestsListener = null
        outgoingRequestsListener?.remove()
        outgoingRequestsListener = null
    }
}
