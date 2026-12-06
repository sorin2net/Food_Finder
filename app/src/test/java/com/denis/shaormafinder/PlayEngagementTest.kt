package com.denis.shaormafinder

import com.denis.shaormafinder.utils.PlayEngagement
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayEngagementTest {
    private val min = 60_000L
    private val day = 24 * 60 * min
    private val now = 1_000 * day

    @Test
    fun asksAfterThreeNavigationsAndHalfHour() {
        assertTrue(PlayEngagement.shouldAskForReview(3, now - 31 * min, 0L, now))
    }

    @Test
    fun doesNotAskTooEarly() {
        assertFalse(PlayEngagement.shouldAskForReview(2, now - 2 * day, 0L, now))      // prea puține navigări
        assertFalse(PlayEngagement.shouldAskForReview(5, now - 10 * min, 0L, now))     // tocmai a plecat spre local
        assertFalse(PlayEngagement.shouldAskForReview(5, now - day, now - 30 * day, now)) // întrebat recent
        assertFalse(PlayEngagement.shouldAskForReview(5, 0L, 0L, now))                 // n-a navigat niciodată
    }

    @Test
    fun asksAgainAfterSixtyDays() {
        assertTrue(PlayEngagement.shouldAskForReview(5, now - day, now - 61 * day, now))
    }
}
