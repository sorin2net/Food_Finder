package com.denis.shaormafinder

import com.denis.shaormafinder.domain.Cities
import com.denis.shaormafinder.domain.Cities.Selection
import com.denis.shaormafinder.domain.StoreModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CitiesTest {

    private fun store(address: String, city: String = "", distance: Float = -1f) =
        StoreModel(firebaseKey = address, Address = address, City = city).apply { distanceToUser = distance }

    @Test
    fun cityFromAddress() {
        assertEquals("Iași", Cities.fromAddress("Strada Moldovei Nr. 18, Iași"))
        assertEquals("Iași", Cities.fromAddress("Șoseaua Ștefan cel Mare și Sfânt 20, Copou, Iași"))
        assertEquals("", Cities.fromAddress("Strada Lungă 5"))
        assertEquals("", Cities.fromAddress("Str. X, 700001"))
        assertEquals("", Cities.fromAddress(""))
    }

    @Test
    fun explicitCityFieldWins() {
        assertEquals("Cluj-Napoca", Cities.cityOf(store("Strada Memorandumului 1, Cluj", city = "Cluj-Napoca")))
    }

    @Test
    fun availableCitiesSortedBySize() {
        val stores = listOf(
            store("a, Iași"), store("b, Iași"), store("c, Cluj-Napoca"), store("fără oraș 3")
        )
        assertEquals(listOf("Iași" to 2, "Cluj-Napoca" to 1), Cities.available(stores))
    }

    @Test
    fun nearMePicksCityOfNearestStore() {
        val stores = listOf(store("a, Iași", distance = 1_200f), store("b, Cluj-Napoca", distance = 300_000f))
        assertEquals("Iași", Cities.activeCity(Selection.NearMe, stores))
    }

    @Test
    fun nearMeShowsAllWhenFarFromEverything() {
        val stores = listOf(store("a, Iași", distance = 120_000f))
        assertNull(Cities.activeCity(Selection.NearMe, stores))
        assertNull(Cities.activeCity(Selection.NearMe, listOf(store("a, Iași")))) // fără locație
    }

    @Test
    fun filterAndEncoding() {
        val stores = listOf(store("a, Iași"), store("b, Cluj-Napoca"))
        assertEquals(1, Cities.filter(stores, "iași").size)
        assertEquals(2, Cities.filter(stores, null).size)
        for (s in listOf(Selection.NearMe, Selection.All, Selection.Specific("Cluj-Napoca"))) {
            assertEquals(s, Cities.decode(Cities.encode(s)))
        }
        assertEquals(Selection.NearMe, Cities.decode(null))
    }
}
