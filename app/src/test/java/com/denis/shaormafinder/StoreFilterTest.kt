package com.denis.shaormafinder

import com.denis.shaormafinder.domain.OpeningHours
import com.denis.shaormafinder.domain.StoreFilter
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.domain.StoreSort
import org.junit.Assert.assertEquals
import org.junit.Test

class StoreFilterTest {

    private fun s(key: String, distance: Float, cat: String = "0", tags: List<String> = emptyList(), title: String = key) =
        StoreModel(
            firebaseKey = key, Title = title, Address = "Strada Ștefan cel Mare 1",
            Latitude = 47.1, Longitude = 27.5, CategoryIds = listOf(cat), Tags = tags
        ).apply { distanceToUser = distance }

    private val stores = listOf(
        s("open_far", 900f, tags = listOf("Pui")),
        s("closed_near", 100f, tags = listOf("Pui")),
        s("open_near", 200f, tags = listOf("Vita"), title = "Șaorma Iași"),
        s("closing_soon", 300f),
        s("no_hours", 400f),
        s("other_category", 50f, cat = "1")
    )

    private val status: (StoreModel) -> OpeningHours.Status? = {
        when (it.firebaseKey) {
            "closed_near" -> OpeningHours.Status.CLOSED
            "closing_soon" -> OpeningHours.Status.CLOSING_SOON
            "no_hours" -> null
            else -> OpeningHours.Status.OPEN
        }
    }

    private fun keys(f: StoreFilter) = f.apply(stores, StoreSort.DISTANCE, status).map { it.firebaseKey }

    @Test
    fun categoryOnly() {
        assertEquals(listOf("closed_near", "open_near", "closing_soon", "no_hours", "open_far"), keys(StoreFilter("0")))
    }

    @Test
    fun openNowKeepsOpenAndClosingSoonOnly() {
        assertEquals(listOf("open_near", "closing_soon", "open_far"), keys(StoreFilter("0", openNowOnly = true)))
    }

    @Test
    fun tagAndOpenNowTogether() {
        assertEquals(listOf("open_far"), keys(StoreFilter("0", tag = "pui", openNowOnly = true)))
    }

    @Test
    fun searchIgnoresDiacritics() {
        assertEquals(listOf("open_near"), keys(StoreFilter("0", query = "saorma iasi")))
    }

    @Test
    fun invalidStoresAreDropped() {
        val broken = StoreModel(firebaseKey = "broken", CategoryIds = listOf("0"))
        assertEquals(emptyList<String>(), StoreFilter("0").apply(listOf(broken), StoreSort.DISTANCE, status).map { it.firebaseKey })
    }
}
