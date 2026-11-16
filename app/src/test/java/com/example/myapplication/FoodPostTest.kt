package com.example.myapplication

import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodReaction
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.FriendRequestStatus
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.data.repository.FirebaseFoodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodPostTest {
    @Test
    fun testHomemadeFoodPostCreation() {
        val recipe =
            RecipeInfo(
                title = "Handmade Fettuccine",
                prepTimeMinutes = 15,
                cookTimeMinutes = 10,
                difficulty = "Medium",
                ingredients = listOf("Flour", "Eggs", "Butter", "Parmigiano"),
                instructions = "Knead dough, cut ribbons, boil 2 minutes.",
                chefTip = "Use fresh farm eggs for deep golden color.",
            )

        val post =
            FoodPost(
                id = "test_post_1",
                userId = "user_123",
                username = "pasta_chef",
                userDisplayName = "Pasta Chef",
                foodImageUrl = "https://example.com/pasta.jpg",
                selfieImageUrl = "https://example.com/selfie.jpg",
                caption = "Freshly made fettuccine Alfredo 🍝",
                foodType = FoodType.HOMEMADE,
                recipeInfo = recipe,
            )

        assertEquals("test_post_1", post.id)
        assertEquals(FoodType.HOMEMADE, post.foodType)
        assertNotNull(post.recipeInfo)
        assertEquals("Handmade Fettuccine", post.recipeInfo?.title)
        assertEquals(4, post.recipeInfo?.ingredients?.size)
    }

    @Test
    fun testRestaurantFoodPostCreation() {
        val restaurant =
            RestaurantInfo(
                name = "Trattoria del Sol",
                location = "Rome, Italy",
                priceTier = "$$",
                rating = 5,
                mustTryDish = "Carbonara Classica",
                cuisine = "Roman Italian",
            )

        val post =
            FoodPost(
                id = "test_post_2",
                userId = "user_456",
                username = "food_traveler",
                userDisplayName = "Food Traveler",
                foodImageUrl = "https://example.com/carbonara.jpg",
                caption = "Best carbonara in Rome!",
                foodType = FoodType.RESTAURANT,
                restaurantInfo = restaurant,
            )

        assertEquals(FoodType.RESTAURANT, post.foodType)
        assertNotNull(post.restaurantInfo)
        assertEquals("Trattoria del Sol", post.restaurantInfo?.name)
        assertEquals(5, post.restaurantInfo?.rating)
    }

    @Test
    fun testFoodReactionAggregation() {
        val reactions =
            listOf(
                FoodReaction("u1", "user1", "🤤"),
                FoodReaction("u2", "user2", "🤤"),
                FoodReaction("u3", "user3", "🔥"),
                FoodReaction("u4", "user4", "🧑‍🍳"),
            )

        val grouped = reactions.groupBy { it.emoji }.mapValues { it.value.size }
        assertEquals(2, grouped["🤤"])
        assertEquals(1, grouped["🔥"])
        assertEquals(1, grouped["🧑‍🍳"])
    }

    @Test
    fun testFriendRequestStatus() {
        val request =
            FriendRequest(
                id = "req_1",
                fromUserId = "u1",
                fromUsername = "alice",
                toUserId = "u2",
                status = FriendRequestStatus.PENDING,
            )

        assertEquals(FriendRequestStatus.PENDING, request.status)
        val accepted = request.copy(status = FriendRequestStatus.ACCEPTED)
        assertEquals(FriendRequestStatus.ACCEPTED, accepted.status)
    }

    @Test
    fun testDateFormattingHelpers() {
        val todayStr = FirebaseFoodRepository.getTodayDateString()
        assertTrue(todayStr.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))

        val formattedDate = FirebaseFoodRepository.getFormattedDate(1700000000000L)
        assertTrue(formattedDate.isNotEmpty())
    }
}
