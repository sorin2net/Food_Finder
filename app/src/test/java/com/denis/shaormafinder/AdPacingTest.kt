package com.denis.shaormafinder

import com.denis.shaormafinder.domain.AdPacing
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdPacingTest {
    private val min = 60_000L
    private val start = 1_000_000_000L

    @Test
    fun switchedOffNeverShows() {
        assertFalse(AdPacing.canShow(false, start + 60 * min, 0L, start))
    }

    @Test
    fun notInTheFirstMinutesAfterOpening() {
        assertFalse(AdPacing.canShow(true, start + 2 * min, 0L, start))
        assertTrue(AdPacing.canShow(true, start + 3 * min, 0L, start))
    }

    @Test
    fun neverShownBeforeCountsAsLongAgo() {
        // Ceasul real e mare, dar un telefon pornit de curând nu trebuie să blocheze prima reclamă.
        val now = start + 4 * min
        assertTrue(AdPacing.canShow(true, now, 0L, start))
        assertTrue(AdPacing.canShow(true, now, now + 60 * min, start))
    }

    @Test
    fun atMostOneEveryTenMinutes() {
        val shown = start + 5 * min
        assertFalse(AdPacing.canShow(true, shown + 9 * min, shown, start))
        assertTrue(AdPacing.canShow(true, shown + 10 * min, shown, start))
    }
}
