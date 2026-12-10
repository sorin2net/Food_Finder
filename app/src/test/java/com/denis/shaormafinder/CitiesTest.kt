package com.denis.shaormafinder

import com.denis.shaormafinder.domain.Cities
import com.denis.shaormafinder.domain.Cities.Selection
import com.denis.shaormafinder.domain.StoreModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    // ---------- v1.2: descărcare pe orașe ----------

    private val iasi = Cities.CityInfo("iasi", "Iași", 47.1585, 27.6014, 76)
    private val buc = Cities.CityInfo("bucuresti", "București", 44.4268, 26.1025, 300)
    private val index = listOf(buc, iasi)

    @Test
    fun distanceIsRoughlyRight() {
        // Iași - București: ~330 km în linie dreaptă
        val d = Cities.distanceMeters(iasi.latitude, iasi.longitude, buc.latitude, buc.longitude)
        assertTrue(d in 320_000.0..340_000.0)
    }

    @Test
    fun nearMeDownloadsOnlyTheNearestCity() {
        // Copou, Iași
        assertEquals(listOf("iasi"), Cities.slugsToLoad(Selection.NearMe, index, 47.175, 27.57, true))
        // Pipera, București (la ~12 km de centru)
        assertEquals(listOf("bucuresti"), Cities.slugsToLoad(Selection.NearMe, index, 44.53, 26.13, true))
    }

    @Test
    fun nearMeFarFromEverythingDownloadsOnlyTheNearestCity() {
        // Suceava: la peste 100 km de ambele, Iași e mai aproape
        assertEquals(listOf("iasi"), Cities.slugsToLoad(Selection.NearMe, index, 47.65, 26.25, true))
        assertNull(Cities.cityOfUser(index, 47.65, 26.25))
        assertEquals(iasi, Cities.cityOfUser(index, 47.175, 27.57))
    }

    @Test
    fun noPermissionDownloadsNothingUntilACityIsChosen() {
        assertEquals(emptyList<String>(), Cities.slugsToLoad(Selection.NearMe, index, null, null, false))
    }

    @Test
    fun nearMeWaitsForLocationWhenPermitted() {
        assertNull(Cities.slugsToLoad(Selection.NearMe, index, null, null, true))
    }

    @Test
    fun specificAndAll() {
        assertEquals(listOf("iasi"), Cities.slugsToLoad(Selection.Specific("iași"), index, null, null, true))
        assertEquals(listOf("bucuresti", "iasi"), Cities.slugsToLoad(Selection.All, index, 47.17, 27.57, true))
        // Oraș salvat care nu mai există în listă -> nimic (aplicația revine la "Lângă mine")
        assertEquals(emptyList<String>(), Cities.slugsToLoad(Selection.Specific("Atlantis"), index, null, null, true))
    }

    @Test
    fun indexRoundTripAndParse() {
        assertEquals(index, Cities.decodeIndex(Cities.encodeIndex(index)))
        assertEquals(emptyList<Cities.CityInfo>(), Cities.decodeIndex(null))
        val raw = mapOf(
            "iasi" to mapOf("Name" to "Iași", "Latitude" to 47.1585, "Longitude" to 27.6014, "Count" to 76L),
            "bucuresti" to mapOf("Name" to "București", "Latitude" to 44.4268, "Longitude" to 26.1025, "Count" to 300L),
            "fara_coordonate" to mapOf("Name" to "X")
        )
        assertEquals(listOf(buc, iasi), Cities.parseIndex(raw))
    }
}
