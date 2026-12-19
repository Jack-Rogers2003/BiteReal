package com.example.myapplication.data.repository

import android.util.Log
import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.ContentReport
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

internal object FirestoreModerationOperations {
    private const val TAG = "FirestoreModerationOps"

    suspend fun deleteReactionsForPost(
        db: FirebaseFirestore,
        postRef: DocumentReference,
    ) {
        val reactionDocs = postRef.collection("reactions").get().await()
        if (reactionDocs.isEmpty) return
        val batch = db.batch()
        reactionDocs.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    suspend fun deletePost(
        db: FirebaseFirestore,
        postId: String,
    ) {
        val postRef = db.collection("posts").document(postId)
        deleteReactionsForPost(db, postRef)
        postRef.delete().await()
    }

    suspend fun submitReport(
        db: FirebaseFirestore,
        report: ContentReport,
    ) {
        db
            .collection("reports")
            .document(report.id)
            .set(report)
            .await()
    }

    suspend fun blockUser(
        db: FirebaseFirestore,
        uid: String,
        blockedUser: BlockedUser,
    ) {
        db
            .collection("users")
            .document(uid)
            .collection("blockedUsers")
            .document(blockedUser.blockedUserId)
            .set(blockedUser)
            .await()
    }

    suspend fun unblockUser(
        db: FirebaseFirestore,
        uid: String,
        blockedUserId: String,
    ) {
        db
            .collection("users")
            .document(uid)
            .collection("blockedUsers")
            .document(blockedUserId)
            .delete()
            .await()
    }

    suspend fun fetchBlockedUsers(
        db: FirebaseFirestore,
        uid: String,
    ): List<BlockedUser> =
        try {
            val snap =
                db
                    .collection("users")
                    .document(uid)
                    .collection("blockedUsers")
                    .get()
                    .await()
            snap.documents
                .mapNotNull { it.toObject(BlockedUser::class.java) }
                .sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching blocked users for $uid: ${e.message}")
            emptyList()
        }
}
