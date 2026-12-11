package com.denis.shaormafinder

import com.denis.shaormafinder.domain.OpeningHours
import com.denis.shaormafinder.domain.StoreModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WeekScheduleTest {

    private fun rows(store: StoreModel, today: Int = Calendar.MONDAY) =
        OpeningHours.weekRows(store, today).map { "${it.label}|${it.hours}|${it.isToday}" }

    @Test
    fun sameHoursEveryDayIsOneRow() {
        assertEquals(listOf("Zilnic|10:00 - 22:00|true"), rows(StoreModel(Hours = "10:00 - 22:00")))
    }

    @Test
    fun weekdaysGroupedAndSundayClosed() {
        val store = StoreModel(
            Schedule = mapOf("default" to "10:00 - 22:00", "sat" to "12:00 - 23:00", "sun" to "închis")
        )
        assertEquals(
            listOf("Luni - Vineri|10:00 - 22:00|false", "Sâmbătă|12:00 - 23:00|false", "Duminică|Închis|true"),
            rows(store, today = Calendar.SUNDAY)
        )
    }

    @Test
    fun noHoursAtAll() {
        assertTrue(OpeningHours.weekRows(StoreModel()).isEmpty())
    }

    @Test
    fun separateDaysAreNotMerged() {
        val store = StoreModel(
            Schedule = mapOf("mon" to "9-17", "tue" to "9-18", "default" to "9-17")
        )
        assertEquals(
            listOf("Luni|9-17|true", "Marți|9-18|false", "Miercuri - Duminică|9-17|false"),
            rows(store)
        )
    }
}
