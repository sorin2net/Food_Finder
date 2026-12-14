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
    fun pagesJoinWithoutDuplicatesInFirebaseOrder() {
        val first = listOf(e("b", 900), e("c", 500), e("a", 500))
        val second = listOf(e("a", 500), e("d", 20), e("broken", 10, name = " "))
        // La egalitate de XP: uid descrescător (ordinea inversă din Firebase).
        assertEquals(listOf("b", "c", "a", "d"), Leaderboard.merge(first, second).map { it.uid })
    }

    @Test
    fun myRowUsesLocalNameAndXp() {
        val list = listOf(e("b", 900), e("me", 100, name = "Vechi"), e("d", 20))
        val me = e("me", 950, name = "Nou")
        val shown = Leaderboard.withMe(list, me, complete = false)
        assertEquals(listOf("me", "b", "d"), shown.map { it.uid })
        assertEquals("Nou", shown.first().name)
    }

    @Test
    fun meOutsideLoadedPagesIsNotGuessed() {
        val list = listOf(e("b", 900), e("d", 500))
        assertEquals(listOf("b", "d"), Leaderboard.withMe(list, e("me", 100), complete = false).map { it.uid })
        assertEquals(listOf("b", "me", "d"), Leaderboard.withMe(list, e("me", 600), complete = false).map { it.uid })
        assertEquals(listOf("b", "d", "me"), Leaderboard.withMe(list, e("me", 100), complete = true).map { it.uid })
        assertEquals(listOf("me"), Leaderboard.withMe(emptyList(), e("me", 0), complete = true).map { it.uid })
    }

    @Test
    fun opensWithThreeAboveMe() {
        assertEquals(0, Leaderboard.firstShown(null))
        assertEquals(0, Leaderboard.firstShown(2))
        assertEquals(7, Leaderboard.firstShown(10))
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
