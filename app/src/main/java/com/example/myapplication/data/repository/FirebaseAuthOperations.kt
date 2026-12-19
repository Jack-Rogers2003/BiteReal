package com.example.myapplication.data.repository

import com.example.myapplication.data.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

internal object FirebaseAuthOperations {
    fun buildSessionUser(firebaseUser: FirebaseUser): User {
        val email = firebaseUser.email ?: ""
        val fallbackUsername =
            firebaseUser.displayName
                ?.trim()
                ?.replace(" ", "_")
                ?.lowercase()
                ?.ifBlank { null }
                ?: email.substringBefore("@").ifBlank { "foodie" }
        return User(
            uid = firebaseUser.uid,
            email = email,
            username = fallbackUsername,
            displayName = firebaseUser.displayName?.ifBlank { null } ?: fallbackUsername,
            photoUrl = firebaseUser.photoUrl?.toString() ?: "",
        )
    }

    suspend fun signInWithGoogle(
        auth: FirebaseAuth,
        db: FirebaseFirestore?,
        idToken: String,
    ): User {
        require(idToken.isNotBlank()) { "Missing Google ID token." }
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = auth.signInWithCredential(credential).await()
        val firebaseUser = authResult.user ?: error("Firebase user is null")
        val uid = firebaseUser.uid
        val email = firebaseUser.email ?: "user@google.com"
        val existing = db?.let { FirestoreOperations.fetchUser(it, uid, email) }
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
        if (existing == null && db != null) {
            FirestoreOperations.saveUserProfile(db, user)
        }
        return user
    }

    suspend fun signInWithEmail(
        auth: FirebaseAuth,
        db: FirebaseFirestore?,
        trimmedEmail: String,
        pass: String,
    ): User {
        val authResult = auth.signInWithEmailAndPassword(trimmedEmail, pass).await()
        val firebaseUser = authResult.user ?: error("User is null")
        val uid = firebaseUser.uid
        val resolvedEmail = firebaseUser.email ?: trimmedEmail
        val existing = db?.let { FirestoreOperations.fetchUser(it, uid, resolvedEmail) }
        return existing ?: User(
            uid = uid,
            email = resolvedEmail,
            username = trimmedEmail.substringBefore("@").lowercase().ifBlank { "foodie" },
            displayName =
                firebaseUser.displayName?.ifBlank { null }
                    ?: trimmedEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
            photoUrl = firebaseUser.photoUrl?.toString() ?: "",
        ).also { newUser ->
            if (db != null) {
                FirestoreOperations.saveUserProfile(db, newUser)
            }
        }
    }

    suspend fun signUpWithEmail(
        auth: FirebaseAuth,
        db: FirebaseFirestore,
        trimmedEmail: String,
        pass: String,
        cleanUsername: String,
        cleanDisplayName: String,
    ): User {
        val authResult = auth.createUserWithEmailAndPassword(trimmedEmail, pass).await()
        val uid = authResult.user?.uid ?: error("UID is null")
        val user =
            User(
                uid = uid,
                username = cleanUsername,
                displayName = cleanDisplayName,
                email = trimmedEmail,
                streakCount = 0,
                friendIds = emptyList(),
            )
        FirestoreOperations.saveUserProfile(db, user)
        return user
    }

    fun createDemoGoogleUser(): User =
        User(
            uid = "google_user_1",
            email = "google_foodie@gmail.com",
            username = "google_foodie",
            displayName = "Google Foodie",
            photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
            streakCount = 2,
        )

    fun createDemoEmailSignInUser(
        trimmedEmail: String,
        sampleUsers: List<User>,
    ): User =
        sampleUsers.find { it.email.equals(trimmedEmail, ignoreCase = true) }
            ?: User(
                uid = "user_current",
                email = trimmedEmail,
                username = trimmedEmail.substringBefore("@"),
                displayName = trimmedEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
                streakCount = 3,
            )

    fun createDemoSignUpUser(
        cleanUsername: String,
        cleanDisplayName: String,
        trimmedEmail: String,
    ): User =
        User(
            uid = "user_${System.currentTimeMillis()}",
            username = cleanUsername,
            displayName = cleanDisplayName,
            email = trimmedEmail,
            streakCount = 1,
        )

    fun createGuestUser(
        demoUsername: String,
        yesterdayDateString: String,
    ): User =
        User(
            uid = "guest_101",
            username = demoUsername,
            displayName = "Alex Gourmet",
            email = "$demoUsername@bitereal.app",
            photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
            bio = "Always hunting for the best truffle pasta 🍝",
            streakCount = 4,
            lastPostDate = yesterdayDateString,
            friendIds = listOf("user_marco", "user_sophie", "user_kenji"),
        )
}
