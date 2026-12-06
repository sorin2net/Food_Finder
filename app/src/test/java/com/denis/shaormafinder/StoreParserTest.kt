package com.denis.shaormafinder

import com.denis.shaormafinder.repository.StoreParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreParserTest {

    /** Exact formatul actual din Firebase (Iași). */
    private val oldFormat = mapOf(
        "Activity" to "Dine-in . Takeaway . Delivery",
        "Address" to "Strada Moldovei Nr. 18, Iași",
        "Call" to "0746061124",
        "CategoryId" to listOf(0L, 1L, 3L),
        "Hours" to "10 am - 10 pm",
        "Id" to 0L,
        "ImagePath" to "https://res.cloudinary.com/x.png",
        "IsPopular" to true,
        "Latitude" to 47.156,
        "Longitude" to 27.593,
        "ShortAddress" to "Moldovei 18",
        "Tags" to listOf("Falafel", "Pui"),
        "Title" to "Dania"
    )

    @Test
    fun parsesCurrentIasiFormat() {
        val s = StoreParser.parse(oldFormat)!!
        assertEquals("Dania", s.Title)
        assertEquals(listOf("0", "1", "3"), s.CategoryIds)
        assertEquals("", s.City)
        assertTrue(s.Delivery.isEmpty())
        assertTrue(s.isValid())
    }

    @Test
    fun parsesNewNationalFields() {
        val s = StoreParser.parse(
            oldFormat + mapOf(
                "City" to "București",
                "Website" to "https://shaormitza.ro",
                "AvgPrice" to 44L,
                "Delivery" to mapOf("Wolt" to "https://wolt.com/x", "glovo" to "nu e link"),
                "Schedule" to mapOf("Mon" to "10:00 - 22:00", "sun" to "închis"),
                "Latitude" to 44L // coordonată întreagă (Firebase o trimite ca Long)
            )
        )!!
        assertEquals("București", s.City)
        assertEquals(44, s.AvgPrice)
        assertEquals(mapOf("wolt" to "https://wolt.com/x"), s.Delivery) // link invalid ignorat, cheie normalizată
        assertEquals(mapOf("mon" to "10:00 - 22:00", "sun" to "închis"), s.Schedule)
        assertEquals(44.0, s.Latitude, 0.0)
    }

    @Test
    fun rejectsBrokenEntries() {
        assertNull(StoreParser.parse(null))
        assertNull(StoreParser.parse(oldFormat + ("Latitude" to 0.0)))
        assertNotNull(StoreParser.parse(oldFormat + ("Delivery" to "text, nu map")))
    }
}
