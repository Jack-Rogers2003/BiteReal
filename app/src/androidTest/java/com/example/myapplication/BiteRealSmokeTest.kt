package com.example.myapplication

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/**
 * Device-level smoke coverage for the primary user journey.
 *
 * Compose semantics provide stable, accessibility-oriented selectors similar
 * to browser smoke tests without introducing a web runtime into the Android app.
 */
class BiteRealSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestCanReachFeedAndOpenCreatePost() {
        composeRule.onNodeWithText("BiteReal.").assertIsDisplayed()
        composeRule.onNodeWithText("Explore in Demo Mode ⚡").performClick()

        composeRule
            .onNodeWithContentDescription("Post Daily Bite")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
    }
}
