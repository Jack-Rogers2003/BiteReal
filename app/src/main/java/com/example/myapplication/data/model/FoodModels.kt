package com.example.myapplication.data.model

enum class FoodType {
    HOMEMADE,
    RESTAURANT,
    QUICK_BITE,
}

data class User(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val bio: String = "Food lover & daily eater 🍽️",
    val streakCount: Int = 0,
    val friendIds: List<String> = emptyList(),
    val lastPostDate: String = "",
)

data class RestaurantInfo(
    val name: String = "",
    val location: String = "",
    val priceTier: String = "$$", // $, $$, $$$, $$$$
    val rating: Int = 5, // 1 to 5
    val mustTryDish: String = "",
    val cuisine: String = "",
)

data class RecipeInfo(
    val title: String = "",
    val prepTimeMinutes: Int = 15,
    val cookTimeMinutes: Int = 25,
    val difficulty: String = "Medium", // Easy, Medium, Hard
    val ingredients: List<String> = emptyList(),
    val instructions: String = "",
    val chefTip: String = "",
)

data class FoodReaction(
    val userId: String = "",
    val username: String = "",
    val emoji: String = "🤤", // 🤤, 😋, 🔥, 🧑‍🍳, 🤌, ❤️
    val timestamp: Long = System.currentTimeMillis(),
)

data class FoodPost(
    val id: String = "",
    val userId: String = "",
    val username: String = "",
    val userDisplayName: String = "",
    val userPhotoUrl: String = "",
    val foodImageUrl: String = "",
    val selfieImageUrl: String = "", // Front camera / foodie reaction
    val timestamp: Long = System.currentTimeMillis(),
    val dateString: String = "", // e.g. "2026-11-16"
    val isLate: Boolean = false,
    val lateMinutes: Int = 0,
    val caption: String = "",
    val foodType: FoodType = FoodType.HOMEMADE,
    val restaurantInfo: RestaurantInfo? = null,
    val recipeInfo: RecipeInfo? = null,
    val reactions: List<FoodReaction> = emptyList(),
    val locationTag: String = "",
)

data class FriendRequest(
    val id: String = "",
    val fromUserId: String = "",
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromPhotoUrl: String = "",
    val toUserId: String = "",
    val status: FriendRequestStatus = FriendRequestStatus.PENDING,
    val timestamp: Long = System.currentTimeMillis(),
)

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
}

data class BlockedUser(
    val blockedUserId: String = "",
    val username: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

enum class ContentReportTargetType {
    POST,
    USER,
}

data class ContentReport(
    val id: String = "",
    val reporterId: String = "",
    val targetType: String = ContentReportTargetType.POST.name,
    val targetId: String = "",
    val targetUserId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val timestamp: Long = System.currentTimeMillis(),
)

val REPORT_REASONS: List<String> =
    listOf(
        "Spam or scam",
        "Harassment or bullying",
        "Inappropriate or graphic content",
        "Hate speech",
        "Impersonation",
        "Other",
    )
