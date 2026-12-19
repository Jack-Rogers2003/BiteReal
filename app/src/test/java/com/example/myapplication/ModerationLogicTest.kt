package com.example.myapplication

import com.example.myapplication.data.model.BlockedUser
import com.example.myapplication.data.model.ContentReportTargetType
import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.repository.ModerationLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModerationLogicTest {
    @Test
    fun filterOutBlockedPosts_removesOnlyBlockedUsers() {
        val posts =
            listOf(
                FoodPost(id = "1", userId = "alice", username = "alice"),
                FoodPost(id = "2", userId = "bob", username = "bob"),
                FoodPost(id = "3", userId = "carol", username = "carol"),
            )
        val blockedIds = ModerationLogic.toBlockedUserIds(listOf(BlockedUser(blockedUserId = "bob", username = "bob")))

        val filtered = ModerationLogic.filterOutBlockedPosts(posts, blockedIds)

        assertEquals(listOf("1", "3"), filtered.map { it.id })
    }

    @Test
    fun filterOutBlockedPosts_returnsOriginalListWhenNoUsersBlocked() {
        val posts = listOf(FoodPost(id = "1", userId = "alice", username = "alice"))

        val filtered = ModerationLogic.filterOutBlockedPosts(posts, emptySet())

        assertEquals(posts, filtered)
    }

    @Test
    fun buildPostReport_trimsAndCapsFieldsAndDefaultsBlankReason() {
        val post = FoodPost(id = "post-42", userId = "author-7", username = "author")
        val longDetails = "a".repeat(600)

        val report =
            ModerationLogic.buildPostReport(
                reporterId = "reporter-1",
                post = post,
                reason = "   ",
                details = "  $longDetails  ",
                timestamp = 1_700_000_000_000L,
            )

        assertEquals("reporter-1", report.reporterId)
        assertEquals(ContentReportTargetType.POST.name, report.targetType)
        assertEquals("post-42", report.targetId)
        assertEquals("author-7", report.targetUserId)
        assertEquals("Other", report.reason)
        assertEquals(500, report.details.length)
        assertEquals("OPEN", report.status)
        assertEquals(1_700_000_000_000L, report.timestamp)
    }

    @Test
    fun canBlockUser_disallowsSelfAndBlankIds() {
        assertFalse(ModerationLogic.canBlockUser("u1", "u1"))
        assertFalse(ModerationLogic.canBlockUser("u1", ""))
        assertFalse(ModerationLogic.canBlockUser("u1", "   "))
        assertTrue(ModerationLogic.canBlockUser("u1", "u2"))
    }
}
