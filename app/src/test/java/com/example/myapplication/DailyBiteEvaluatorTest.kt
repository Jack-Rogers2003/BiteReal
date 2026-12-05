package com.example.myapplication

import com.example.myapplication.data.repository.DailyBiteEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DailyBiteEvaluatorTest {
    @Test
    fun sameDayPostDoesNotIncrementStreak() {
        val next =
            DailyBiteEvaluator.computeNextStreak(
                currentStreak = 4,
                lastPostDate = "2026-11-24",
                existingPostDates = setOf("2026-11-24", "2026-11-23"),
                today = "2026-11-24",
                yesterday = "2026-11-23",
            )
        assertEquals(4, next)
    }

    @Test
    fun consecutiveDayPostIncrementsStreak() {
        val next =
            DailyBiteEvaluator.computeNextStreak(
                currentStreak = 4,
                lastPostDate = "2026-11-23",
                existingPostDates = setOf("2026-11-23"),
                today = "2026-11-24",
                yesterday = "2026-11-23",
            )
        assertEquals(5, next)
    }

    @Test
    fun missedYesterdayResetsStreakToOne() {
        val next =
            DailyBiteEvaluator.computeNextStreak(
                currentStreak = 7,
                lastPostDate = "2026-11-20",
                existingPostDates = setOf("2026-11-20"),
                today = "2026-11-24",
                yesterday = "2026-11-23",
            )
        assertEquals(1, next)
    }

    @Test
    fun timelinessEvaluatesOnTimeAndLateWindows() {
        val tz = TimeZone.getTimeZone("UTC")
        val date = "2026-11-24"
        val promptMillis = DailyBiteEvaluator.getDailyPromptTimestampMillis(date, tz)
        val windowMillis = DailyBiteEvaluator.ON_TIME_WINDOW_MINUTES * 60_000L

        val (onTimeBefore, lateBefore) = DailyBiteEvaluator.evaluateTimeliness(promptMillis + 15 * 60_000L, date, tz)
        assertFalse(onTimeBefore)
        assertEquals(0, lateBefore)

        val (onTimeBoundary, lateBoundary) = DailyBiteEvaluator.evaluateTimeliness(promptMillis + windowMillis, date, tz)
        assertFalse(onTimeBoundary)
        assertEquals(0, lateBoundary)

        val (isLateAfter, lateMinutes) = DailyBiteEvaluator.evaluateTimeliness(promptMillis + windowMillis + 25 * 60_000L, date, tz)
        assertTrue(isLateAfter)
        assertEquals(25, lateMinutes)
    }
}
