package com.denis.shaormafinder

import com.denis.shaormafinder.domain.CloudXp
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudXpTest {
    @Test
    fun reinstallKeepsCloudXp() {
        assertEquals(900, CloudXp.merged(local = 0, cloud = 900))
        assertEquals(950, CloudXp.merged(local = 950, cloud = 900))
        assertEquals(40, CloudXp.merged(local = 40, cloud = null))
    }

    @Test
    fun uploadNeverDecreasesAndStepsAreCapped() {
        assertEquals(2_000, CloudXp.toUpload(local = 2_000, cloud = null))
        assertEquals(3_000, CloudXp.toUpload(local = 5_000, cloud = null))
        assertEquals(3_300, CloudXp.toUpload(local = 5_000, cloud = 3_000))
        assertEquals(120, CloudXp.toUpload(local = 120, cloud = 100))
        assertEquals(400, CloudXp.toUpload(local = 1_000, cloud = 100))
        assertEquals(500, CloudXp.toUpload(local = 10, cloud = 500))
    }

    @Test
    fun shortNameCutsAtWholeWord() {
        assertEquals("Dumitriu Denis", CloudXp.shortName("Dumitriu Denis-Gabriel"))
        assertEquals("Ana Pop", CloudXp.shortName("  Ana   Pop "))
        assertEquals("Abcdefghijklmnopqrst", CloudXp.shortName("Abcdefghijklmnopqrstuvwxyz"))
    }

    @Test
    fun xpStaysWithItsAccount() {
        // Același cont sau telefon fără cont sincronizat încă: XP-ul telefonului rămâne.
        assertEquals(500, CloudXp.localForAccount(500, owner = "A", ownerXp = 480, uid = "A", cloud = 480))
        assertEquals(500, CloudXp.localForAccount(500, owner = null, ownerXp = 0, uid = "B", cloud = null))
        // Alt cont: XP-ul lui, plus doar ce s-a câștigat după ultima sincronizare cu A (20).
        assertEquals(20, CloudXp.localForAccount(500, owner = "A", ownerXp = 480, uid = "B", cloud = null))
        assertEquals(320, CloudXp.localForAccount(500, owner = "A", ownerXp = 480, uid = "B", cloud = 300))
        // Înapoi la A: XP-ul lui A din cont, fără ce era al lui B.
        assertEquals(480, CloudXp.localForAccount(320, owner = "B", ownerXp = 320, uid = "A", cloud = 480))
        // XP-ul telefonului scăzut sub cel de la sincronizare (nu se întâmplă, dar nu dăm minus).
        assertEquals(300, CloudXp.localForAccount(100, owner = "A", ownerXp = 480, uid = "B", cloud = 300))
    }
}
