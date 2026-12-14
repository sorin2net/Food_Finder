package com.denis.shaormafinder

import com.denis.shaormafinder.domain.Xp
import com.denis.shaormafinder.domain.Xp.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XpTest {

    private val today = "2026-12-10"

    @Test
    fun ranksAndProgress() {
        assertEquals("La Dietă", Xp.rankFor(0).name)
        assertEquals("Ciugulitor", Xp.rankFor(150).name)
        assertEquals("Pofticios", Xp.rankFor(799).name)
        assertEquals("Sultan", Xp.rankFor(50_000).name)
        assertNull(Xp.nextRank(13_000))
        assertEquals(0.5f, Xp.progress(75), 0.001f)
        assertEquals(1f, Xp.progress(20_000), 0.001f)
    }

    @Test
    fun dailyLimitsStopFarming() {
        var day = Xp.Day()
        var total = 0
        repeat(30) { val g = Xp.grant(day, Source.TIME_IN_APP, today); total += g.points; day = g.day }
        assertEquals(10, total)
        // A doua zi se poate din nou.
        assertEquals(1, Xp.grant(day, Source.TIME_IN_APP, "2026-12-11").points)
    }

    @Test
    fun sameStoreCountsOncePerDay() {
        var day = Xp.Day()
        var total = 0
        for (id in listOf("a", "a", "b", "c", "d", "e", "f", "g")) {
            val g = Xp.grant(day, Source.STORE_OPENED, today, id); total += g.points; day = g.day
        }
        assertEquals(5 * 2, total) // 5 localuri diferite
    }

    @Test
    fun favoriteGivesXpOnlyOncePerStore() {
        assertEquals(5, Xp.grant(Xp.Day(), Source.FAVORITE_ADDED, today, "a").points)
        assertEquals(0, Xp.grant(Xp.Day(), Source.FAVORITE_ADDED, today, "a", everFavorited = setOf("a")).points)
    }

    @Test
    fun adsAreLimitedPerDay() {
        var day = Xp.Day()
        assertEquals(4, Xp.adsLeftToday(day, today))
        repeat(4) { day = Xp.grant(day, Source.REWARDED_AD, today).day }
        assertEquals(0, Xp.adsLeftToday(day, today))
        assertEquals(0, Xp.grant(day, Source.REWARDED_AD, today).points)
        assertEquals(4, Xp.adsLeftToday(day, "2026-12-11"))
    }

    @Test
    fun reviewXpOncePerStoreAndThreePerDay() {
        val today = "2026-12-14"
        var day = Xp.Day()
        val first = Xp.grant(day, Source.REVIEW_WRITTEN, today, "iasi/s1")
        assertEquals(10, first.points)
        day = first.day
        // Același local, deja răsplătit (chiar dacă recenzia a fost ștearsă și scrisă din nou).
        assertEquals(0, Xp.grant(day, Source.REVIEW_WRITTEN, today, "iasi/s1", everReviewed = setOf("iasi/s1")).points)
        // Fără local nu se dă nimic.
        assertEquals(0, Xp.grant(day, Source.REVIEW_WRITTEN, today, null).points)
        day = Xp.grant(day, Source.REVIEW_WRITTEN, today, "iasi/s2").day
        day = Xp.grant(day, Source.REVIEW_WRITTEN, today, "iasi/s3").day
        assertEquals(0, Xp.grant(day, Source.REVIEW_WRITTEN, today, "iasi/s4").points)
        assertEquals(10, Xp.grant(day, Source.REVIEW_WRITTEN, "2026-12-15", "iasi/s4").points)
    }
}
