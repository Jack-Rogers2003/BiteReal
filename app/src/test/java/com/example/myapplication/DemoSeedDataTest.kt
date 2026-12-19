package com.example.myapplication

import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.FriendRequestStatus
import com.example.myapplication.data.repository.DemoSeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoSeedDataTest {
    @Test
    fun createDemoSnapshot_populatesAllDemoCollectionsWithValidIdsAndDates() {
        val snapshot = DemoSeedData.createDemoSnapshot(nowMillis = 1_700_000_000_000L)

        assertTrue(snapshot.feed.isNotEmpty())
        assertTrue(snapshot.discovery.isNotEmpty())
        assertTrue(snapshot.memories.isNotEmpty())
        assertTrue(snapshot.friends.isNotEmpty())
        assertTrue(snapshot.pendingRequests.isNotEmpty())

        val allPosts = snapshot.feed + snapshot.discovery + snapshot.memories
        assertEquals(allPosts.size, allPosts.map { it.id }.distinct().size)

        val dateRegex = Regex("\\d{4}-\\d{2}-\\d{2}")
        allPosts.forEach { post ->
            assertTrue("Expected yyyy-MM-dd dateString, got ${post.dateString}", post.dateString.matches(dateRegex))
            assertTrue(post.foodImageUrl.isNotBlank())
            when (post.foodType) {
                FoodType.HOMEMADE -> assertNotNull(post.recipeInfo)
                FoodType.RESTAURANT -> assertNotNull(post.restaurantInfo)
                FoodType.QUICK_BITE -> Unit
            }
        }

        assertTrue(snapshot.pendingRequests.all { it.status == FriendRequestStatus.PENDING })
        assertFalse(snapshot.friends.any { it.username.isBlank() })
    }
}
