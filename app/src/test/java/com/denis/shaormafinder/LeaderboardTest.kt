package com.denis.shaormafinder

import com.denis.shaormafinder.domain.LeaderEntry
import com.denis.shaormafinder.domain.Leaderboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LeaderboardTest {
    private fun e(uid: String, xp: Int, city: String? = "Iași", name: String = uid) = LeaderEntry(uid, name, null, city, xp)

    private val all = listOf(
        e("a", 500, name = "Zoe"), e("b", 900, city = "Cluj"), e("c", 500, name = "Ana"),
        e("d", 20), e("broken", 1_000, name = " ")
    )

    @Test
    fun countryOrderedByXpThenName() {
        assertEquals(listOf("b", "c", "a", "d"), Leaderboard.top(all).map { it.uid })
    }

    @Test
    fun cityFilterIgnoresCase() {
        assertEquals(listOf("c", "a", "d"), Leaderboard.top(all, city = "iași").map { it.uid })
    }

    @Test
    fun onlyFirstFifty() {
        val many = (1..80).map { e("u$it", it) }
        val top = Leaderboard.top(many)
        assertEquals(50, top.size)
        assertEquals("u80", top.first().uid)
    }

    @Test
    fun myPosition() {
        val top = Leaderboard.top(all)
        assertEquals(3, Leaderboard.positionOf("a", top))
        assertNull(Leaderboard.positionOf("zzz", top))
        assertNull(Leaderboard.positionOf(null, top))
    }

    @Test
    fun higherRanksStayHidden() {
        assertEquals("La Dietă", Leaderboard.visibleRank(theirXp = 10, myXp = 200))
        assertEquals("Ciugulitor", Leaderboard.visibleRank(theirXp = 160, myXp = 200))
        assertEquals("???", Leaderboard.visibleRank(theirXp = 5_000, myXp = 200))
    }

    @Test
    fun cityKeyRejectsForbiddenCharacters() {
        assertEquals("Iași", Leaderboard.cityKey(" Iași "))
        assertEquals("Târgu Mureș", Leaderboard.cityKey("Târgu Mureș"))
        assertNull(Leaderboard.cityKey(null))
        assertNull(Leaderboard.cityKey(""))
        assertNull(Leaderboard.cityKey("St. Gheorghe"))
        assertNull(Leaderboard.cityKey("a/b"))
    }
}
