package com.denis.shaormafinder

import com.denis.shaormafinder.domain.Reply
import com.denis.shaormafinder.domain.Review
import com.denis.shaormafinder.domain.ReviewStats
import com.denis.shaormafinder.domain.Reviews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class ReviewsTest {
    private fun r(uid: String, stars: Int = 4) = Review(uid, uid, null, 0, stars, "", 0, 0)

    @Test
    fun averageWithOneDecimalAndComma() {
        assertEquals("4,3", Reviews.averageLabel(ReviewStats(3, 13)))
        assertEquals("5,0", Reviews.averageLabel(ReviewStats(1, 5)))
        assertNull(Reviews.averageLabel(ReviewStats(0, 0)))
        assertNull(Reviews.averageLabel(null))
    }

    @Test
    fun fullStarsRounded() {
        assertEquals(4, Reviews.fullStars(ReviewStats(3, 13)))
        assertEquals(5, Reviews.fullStars(ReviewStats(2, 9)))
        assertEquals(0, Reviews.fullStars(null))
    }

    @Test
    fun romanianCountWords() {
        assertEquals("1 recenzie", Reviews.countLabel(1))
        assertEquals("5 recenzii", Reviews.countLabel(5))
        assertEquals("19 recenzii", Reviews.countLabel(19))
        assertEquals("20 de recenzii", Reviews.countLabel(20))
        assertEquals("101 recenzii", Reviews.countLabel(101))
        assertEquals("120 de recenzii", Reviews.countLabel(120))
    }

    @Test
    fun hiddenAndMineAreNotInTheList() {
        val page = listOf(r("a"), r("me"), r("spam"), r("broken", stars = 9), r("b"))
        assertEquals(listOf("a", "b"), Reviews.visible(page, setOf("spam"), "me").map { it.uid })
        assertEquals(listOf("a", "me", "spam", "b"), Reviews.visible(page, emptySet(), null).map { it.uid })
    }

    @Test
    fun dateInRomanianTime() {
        // 14.12.2026 11:05 UTC = 13:05 în România (iarna, UTC+2).
        val millis = 1797246300000L
        assertEquals("14 dec. 2026, 13:05", Reviews.dateLabel(millis, TimeZone.getTimeZone("Europe/Bucharest")))
    }

    @Test
    fun statsAfterCreateEditDelete() {
        assertEquals(ReviewStats(1, 4), Reviews.statsAfter(null, null, 4))
        assertEquals(ReviewStats(3, 12), Reviews.statsAfter(ReviewStats(2, 8), null, 4))
        assertEquals(ReviewStats(2, 6), Reviews.statsAfter(ReviewStats(2, 8), 5, 3))
        assertEquals(ReviewStats(1, 3), Reviews.statsAfter(ReviewStats(2, 8), 5, null))
        assertEquals(ReviewStats(0, 0), Reviews.statsAfter(ReviewStats(1, 2), 2, null))
    }

    @Test
    fun cleanTextTrimsAndCuts() {
        assertEquals("bun", Reviews.cleanText("  bun \n"))
        assertEquals(500, Reviews.cleanText("a".repeat(600)).length)
        assertEquals("", Reviews.cleanText("   "))
    }

    @Test
    fun repliesOldestFirstWithoutHidden() {
        fun rep(id: String, at: Long, text: String = "ok") = Reply(id, "alice", "u$id", "U$id", text, at)
        val list = listOf(rep("c", 30), rep("a", 10), rep("h", 20), rep("b", 10), rep("e", 40, "  "))
        assertEquals(listOf("a", "b", "c"), Reviews.visibleReplies(list, setOf("h")).map { it.id })
        assertEquals(emptyList<Reply>(), Reviews.visibleReplies(null, emptySet()))
    }

    @Test
    fun replyTextAndCount() {
        assertEquals("salut", Reviews.cleanReply("  salut  "))
        assertEquals(300, Reviews.cleanReply("a".repeat(400)).length)
        assertEquals("1 răspuns", Reviews.replyCountLabel(1))
        assertEquals("3 răspunsuri", Reviews.replyCountLabel(3))
        assertEquals("20 de răspunsuri", Reviews.replyCountLabel(20))
        assertEquals("113 răspunsuri", Reviews.replyCountLabel(113))
    }

    @Test
    fun blockedUsersAreFilteredOut() {
        val page = listOf(r("a"), r("b"), r("c"), r("me"))
        assertEquals(listOf("a"), Reviews.visible(page, hidden = setOf("c"), myUid = "me", blocked = setOf("b")).map { it.uid })
        val replies = listOf(Reply("x1", "a", "b", "B", "ok", 1), Reply("x2", "a", "c", "C", "ok", 2))
        assertEquals(listOf("x2"), Reviews.visibleReplies(replies, emptySet(), blocked = setOf("b")).map { it.id })
    }
}
