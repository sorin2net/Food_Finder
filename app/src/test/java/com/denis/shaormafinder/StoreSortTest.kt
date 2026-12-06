package com.denis.shaormafinder

import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.domain.StoreSort
import com.denis.shaormafinder.domain.priceText
import org.junit.Assert.assertEquals
import org.junit.Test

class StoreSortTest {

    private fun s(key: String, distance: Float, price: Int = 0, rating: Double = 0.0, count: Int = 0) =
        StoreModel(firebaseKey = key, AvgPrice = price, Rating = rating, RatingCount = count)
            .apply { distanceToUser = distance }

    private val stores = listOf(
        s("far_cheap", 5_000f, price = 30, rating = 4.2, count = 100),
        s("near_noprice", 100f, rating = 4.8, count = 10),
        s("mid", 1_000f, price = 40, rating = 4.8, count = 500),
        s("unknown_location", -1f, price = 35)
    )

    @Test
    fun byDistanceUnknownLocationLast() {
        assertEquals(listOf("near_noprice", "mid", "far_cheap", "unknown_location"),
            StoreSort.DISTANCE.sort(stores).map { it.firebaseKey })
    }

    @Test
    fun byPriceCheapestFirstMissingPriceLast() {
        assertEquals(listOf("far_cheap", "unknown_location", "mid", "near_noprice"),
            StoreSort.PRICE.sort(stores).map { it.firebaseKey })
    }

    @Test
    fun byRatingThenReviewCount() {
        assertEquals(listOf("mid", "near_noprice", "far_cheap", "unknown_location"),
            StoreSort.RATING.sort(stores).map { it.firebaseKey })
    }

    @Test
    fun priceLabel() {
        assertEquals("Shaorma de pui: 38 lei", StoreModel(AvgPrice = 38, PriceLabel = "Shaorma de pui").priceText())
        assertEquals("Shaorma: 40 lei", StoreModel(AvgPrice = 40).priceText())
        assertEquals(StoreSort.DISTANCE, StoreSort.fromName("gunoi"))
    }
}
