package com.example.myapplication.data.repository

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object DailyBiteEvaluator {
    const val ON_TIME_WINDOW_MINUTES = 120
    private const val EARLIEST_PROMPT_HOUR = 11
    private const val PROMPT_HOUR_SPAN = 9 // 11:00 .. 19:59 local time

    /**
     * Computes a deterministic daily BiteReal prompt timestamp for [dateString] (`yyyy-MM-dd`)
     * in [timeZone], falling between 11:00 and 19:59 local time.
     */
    fun getDailyPromptTimestampMillis(
        dateString: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val sdf =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                this.timeZone = timeZone
                isLenient = false
            }
        val date = sdf.parse(dateString) ?: throw IllegalArgumentException("Invalid date: $dateString")
        val hash = abs(dateString.hashCode())
        val hour = EARLIEST_PROMPT_HOUR + (hash % PROMPT_HOUR_SPAN)
        val minute = (hash / PROMPT_HOUR_SPAN) % 60

        return Calendar
            .getInstance(timeZone, Locale.US)
            .apply {
                time = date
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
    }

    /**
     * Returns `(isLate, lateMinutes)` relative to the daily prompt window for [dateString].
     * Posts made before or within [ON_TIME_WINDOW_MINUTES] of the prompt are on time.
     */
    fun evaluateTimeliness(
        nowMillis: Long,
        dateString: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Pair<Boolean, Int> {
        val promptStartMillis = getDailyPromptTimestampMillis(dateString, timeZone)
        val windowEndMillis = promptStartMillis + ON_TIME_WINDOW_MINUTES * 60_000L
        return if (nowMillis > windowEndMillis) {
            val lateMinutes = ((nowMillis - windowEndMillis) / 60_000L).toInt().coerceAtLeast(1)
            true to lateMinutes
        } else {
            false to 0
        }
    }

    /**
     * Computes the user's updated streak without double-counting multiple posts on the same day.
     */
    fun computeNextStreak(
        currentStreak: Int,
        lastPostDate: String,
        existingPostDates: Set<String>,
        today: String,
        yesterday: String,
    ): Int {
        val alreadyPostedToday = lastPostDate == today || existingPostDates.contains(today)
        if (alreadyPostedToday) {
            return currentStreak.coerceAtLeast(1)
        }
        val postedYesterday = lastPostDate == yesterday || existingPostDates.contains(yesterday)
        return if (postedYesterday) {
            currentStreak.coerceAtLeast(0) + 1
        } else {
            1
        }
    }
}
