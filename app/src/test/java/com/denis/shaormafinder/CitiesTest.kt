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

    // ---------- Orașul din profil: unde ești, nu ce răsfoiești ----------
    private val cluj = Cities.CityInfo("cluj-napoca", "Cluj-Napoca", 46.7712, 23.6236, 59)
    private val index3 = listOf(buc, iasi, cluj)

    @Test
    fun profileCityIsWhereUserIsNotBrowsedCity() {
        // În Iași, se uită la Cluj: rămâne Iași.
        assertEquals("Iași", Cities.profileCity(Selection.Specific("Cluj-Napoca"), index3, 47.1585, 27.5766))
        assertEquals("Iași", Cities.profileCity(Selection.All, index3, 47.17, 27.58))
        assertEquals("Iași", Cities.profileCity(Selection.NearMe, index3, 47.17, 27.58))
    }

    @Test
    fun profileCityWithoutLocationUsesExplicitChoice() {
        assertEquals("Cluj-Napoca", Cities.profileCity(Selection.Specific("Cluj-Napoca"), index3, null, null))
        assertNull(Cities.profileCity(Selection.All, index3, null, null))
        assertNull(Cities.profileCity(Selection.NearMe, index3, null, null))
    }

    @Test
    fun profileCityFarFromAllCities() {
        // Suceava (departe de toate cele trei): alegerea explicită; la „Lângă mine”, orașul cel mai apropiat.
        assertEquals("Cluj-Napoca", Cities.profileCity(Selection.Specific("Cluj-Napoca"), index3, 47.65, 26.25))
        assertEquals("Iași", Cities.profileCity(Selection.NearMe, index3, 47.65, 26.25))
        assertNull(Cities.profileCity(Selection.All, index3, 47.65, 26.25))
    }

    // ---------- București în interiorul Ilfovului ----------
    private val ilfov = Cities.CityInfo("ilfov", "Ilfov", 44.5072, 26.1025, 79)
    private val ploiesti = Cities.CityInfo("ploiesti", "Ploiești", 44.9416, 26.013, 16)
    private val withIlfov = listOf(buc, ilfov, iasi, ploiesti)

    private fun nearest(lat: Double, lng: Double) = Cities.nearestCityInfo(withIlfov, lat, lng)?.name

    @Test
    fun northernBucharestIsBucharestNotIlfov() {
        assertEquals("București", nearest(44.4525, 26.0855))  // Piața Victoriei
        assertEquals("București", nearest(44.4795, 26.0845))  // Herăstrău
        assertEquals("București", nearest(44.5030, 26.0800))  // Băneasa
        assertEquals("București", nearest(44.4268, 26.1025))  // centru
    }

    @Test
    fun ilfovOutsideBucharestStaysIlfov() {
        assertEquals("Ilfov", nearest(44.55, 26.07))          // Otopeni, cam 14 km de centru
        assertEquals("Ilfov", nearest(44.60, 26.15))          // Balotești / Snagov, spre nord
        assertEquals("Ilfov", Cities.cityOfUser(withIlfov, 44.55, 26.07)?.name)
    }

    @Test
    fun otherCitiesUnchangedByEnclaveRule() {
        assertEquals("Iași", nearest(47.17, 27.58))
        assertEquals("Ploiești", nearest(44.94, 26.02))
        // Fără București în listă, regula nu face nimic.
        assertEquals("Ilfov", Cities.nearestCityInfo(listOf(ilfov, iasi), 44.4795, 26.0845)?.name)
        assertEquals(listOf("bucuresti"), Cities.slugsToLoad(Selection.NearMe, withIlfov, 44.4795, 26.0845, true))
    }
}
