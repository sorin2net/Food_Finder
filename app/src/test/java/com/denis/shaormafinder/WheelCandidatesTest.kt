package com.denis.shaormafinder

import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.domain.WheelCandidates
import org.junit.Assert.assertEquals
import org.junit.Test

class WheelCandidatesTest {

    private fun store(key: String, distance: Float, open: Boolean = true) =
        StoreModel(firebaseKey = key, Hours = if (open) "open" else "closed").apply { distanceToUser = distance }

    private val isOpen: (StoreModel) -> Boolean = { it.Hours == "open" }

    @Test
    fun keepsOnlyOpenNearbyStores() {
        val stores = listOf(
            store("a", 500f), store("b", 2_000f), store("c", 9_000f),
            store("closed", 100f, open = false), store("cluj", 300_000f)
        )
        assertEquals(listOf("a", "b", "c"), WheelCandidates.pick(stores, isOpen).map { it.firebaseKey })
    }

    @Test
    fun fallsBackToNearestWhenFewNearby() {
        val stores = listOf(store("near", 1_000f), store("far1", 50_000f), store("far2", 20_000f))
        assertEquals(listOf("near", "far2", "far1"), WheelCandidates.pick(stores, isOpen).map { it.firebaseKey })
    }

    @Test
    fun withoutLocationUsesAllOpen() {
        val stores = listOf(store("a", -1f), store("b", -1f), store("x", -1f, open = false))
        assertEquals(listOf("a", "b"), WheelCandidates.pick(stores, isOpen).map { it.firebaseKey })
    }

    @Test
    fun ifEverythingClosedStillReturnsSomething() {
        val stores = listOf(store("a", 100f, open = false), store("b", 200f, open = false))
        assertEquals(2, WheelCandidates.pick(stores, isOpen).size)
    }

    @Test
    fun otherCityIgnoresDistance() {
        // Utilizatorul e în Iași și alege Cluj: toate localurile deschise din Cluj, nu doar cele mai apropiate 20.
        val stores = (1..30).map { store("cluj$it", 300_000f + it) } + store("inchis", 300_000f, open = false)
        assertEquals(30, WheelCandidates.pick(stores, isOpen, useDistance = false).size)
        assertEquals(20, WheelCandidates.pick(stores, isOpen).size)
    }
}
