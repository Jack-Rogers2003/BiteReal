package com.example.myapplication.data.repository

import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.ContentReport
import com.example.myapplication.data.model.ContentReportTargetType
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodReaction
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.data.model.User
import java.util.UUID

internal data class NewPostDetails(
    val foodImageUrl: String,
    val selfieImageUrl: String,
    val caption: String,
    val foodType: FoodType,
    val restaurantInfo: RestaurantInfo?,
    val recipeInfo: RecipeInfo?,
    val locationTag: String,
)

internal object ModerationLogic {
    private const val MAX_REASON_LENGTH = 100
    private const val MAX_DETAILS_LENGTH = 500
    private const val MAX_CAPTION_LENGTH = 500
    private const val MAX_LOCATION_LENGTH = 120

    fun filterOutBlockedPosts(
        posts: List<FoodPost>,
        blockedUserIds: Set<String>,
    ): List<FoodPost> =
        if (blockedUserIds.isEmpty()) {
            posts
        } else {
            posts.filterNot { it.userId in blockedUserIds }
        }

    fun buildPostReport(
        reporterId: String,
        post: FoodPost,
        reason: String,
        details: String = "",
        timestamp: Long = System.currentTimeMillis(),
    ): ContentReport {
        val cleanReason = reason.trim().take(MAX_REASON_LENGTH).ifBlank { "Other" }
        return ContentReport(
            id = UUID.randomUUID().toString(),
            reporterId = reporterId,
            targetType = ContentReportTargetType.POST.name,
            targetId = post.id,
            targetUserId = post.userId,
            reason = cleanReason,
            details = details.trim().take(MAX_DETAILS_LENGTH),
            status = "OPEN",
            timestamp = timestamp,
        )
    }

    fun canBlockUser(
        currentUserId: String,
        targetUserId: String,
    ): Boolean = targetUserId.isNotBlank() && targetUserId != currentUserId

    fun toBlockedUserIds(blockedUsers: List<BlockedUser>): Set<String> = blockedUsers.mapTo(mutableSetOf()) { it.blockedUserId }

    fun applyReaction(
        posts: List<FoodPost>,
        postId: String,
        userId: String,
        reaction: FoodReaction,
        remove: Boolean,
    ): List<FoodPost> =
        posts.map { post ->
            if (post.id == postId) {
                val withoutUser = post.reactions.filterNot { it.userId == userId }
                post.copy(reactions = if (remove) withoutUser else withoutUser + reaction)
            } else {
                post
            }
        }

    fun buildFoodPost(
        postId: String,
        user: User,
        timestamp: Long,
        dateString: String,
        timeliness: Pair<Boolean, Int>,
        details: NewPostDetails,
    ): FoodPost =
        FoodPost(
            id = postId,
            userId = user.uid,
            username = user.username,
            userDisplayName = user.displayName,
            userPhotoUrl = user.photoUrl,
            foodImageUrl = details.foodImageUrl,
            selfieImageUrl = details.selfieImageUrl,
            timestamp = timestamp,
            dateString = dateString,
            isLate = timeliness.first,
            lateMinutes = timeliness.second,
            caption = details.caption.trim().take(MAX_CAPTION_LENGTH),
            foodType = details.foodType,
            restaurantInfo = if (details.foodType == FoodType.RESTAURANT) details.restaurantInfo else null,
            recipeInfo = if (details.foodType == FoodType.HOMEMADE) details.recipeInfo else null,
            locationTag = details.locationTag.trim().take(MAX_LOCATION_LENGTH),
        )

    fun validateProfileUpdate(
        displayName: String,
        bio: String,
    ): String? =
        when {
            displayName.isBlank() -> "Display name cannot be empty."
            displayName.length > 80 -> "Display name must be 80 characters or fewer."
            bio.length > 240 -> "Bio must be 240 characters or fewer."
            else -> null
        }
}
