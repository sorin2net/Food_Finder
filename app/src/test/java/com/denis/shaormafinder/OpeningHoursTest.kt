package com.denis.shaormafinder

import com.denis.shaormafinder.domain.OpeningHours
import com.denis.shaormafinder.domain.OpeningHours.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpeningHoursTest {

    private fun at(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun parsesAmPm() {
        assertEquals(at(10) to at(22), OpeningHours.parse("10 am - 10 pm"))
        assertEquals(at(9, 30) to at(23), OpeningHours.parse("9:30 am - 11 pm"))
        assertEquals(at(13) to at(21, 45), OpeningHours.parse("1:00 pm - 9:45 pm"))
        assertEquals(at(12) to at(22), OpeningHours.parse("12:00 pm - 10:00 pm"))
        assertEquals(at(9) to at(0), OpeningHours.parse("9 am - 12 am"))
        assertEquals(at(10) to at(20), OpeningHours.parse("10:00 am - 08:00 pm"))
    }

    @Test
    fun parses24h() {
        assertEquals(at(9) to at(0), OpeningHours.parse("09:00 - 00:00"))
        assertEquals(at(10) to at(22), OpeningHours.parse("10:00 – 22:00"))
    }

    @Test
    fun unknownFormatsReturnNull() {
        assertNull(OpeningHours.parse(""))
        assertNull(OpeningHours.parse("Luni-Vineri 10-22, Sâmbătă 12-20"))
        assertNull(OpeningHours.parse("după program"))
        assertNull(OpeningHours.statusAt("ceva", at(12)))
    }

    @Test
    fun normalSchedule() {
        val h = "10 am - 10 pm"
        assertEquals(Status.CLOSED, OpeningHours.statusAt(h, at(9, 59)))
        assertEquals(Status.OPEN, OpeningHours.statusAt(h, at(10)))
        assertEquals(Status.OPEN, OpeningHours.statusAt(h, at(21, 29)))
        assertEquals(Status.CLOSING_SOON, OpeningHours.statusAt(h, at(21, 45)))
        assertEquals(Status.CLOSED, OpeningHours.statusAt(h, at(22)))
    }

    @Test
    fun scheduleClosingAtMidnight() {
        val h = "09:00 - 00:00"
        assertEquals(Status.OPEN, OpeningHours.statusAt(h, at(20)))
        assertEquals(Status.CLOSING_SOON, OpeningHours.statusAt(h, at(23, 40)))
        assertEquals(Status.CLOSED, OpeningHours.statusAt(h, at(3)))
    }

    @Test
    fun scheduleAfterMidnight() {
        val h = "10 am - 3 am"
        assertEquals(Status.OPEN, OpeningHours.statusAt(h, at(23)))
        assertEquals(Status.OPEN, OpeningHours.statusAt(h, at(1)))
        assertEquals(Status.CLOSING_SOON, OpeningHours.statusAt(h, at(2, 45)))
        assertEquals(Status.CLOSED, OpeningHours.statusAt(h, at(5)))
        assertEquals(Status.CLOSED, OpeningHours.statusAt(h, at(9, 59)))
    }

    @Test
    fun nonStop() {
        assertEquals(Status.OPEN, OpeningHours.statusAt("Non-stop", at(4)))
        assertEquals(Status.OPEN, OpeningHours.statusAt("00:00 - 24:00", at(4)))
    }

    // ---------- Program pe zile ----------
    private val FRIDAY = 6
    private val SATURDAY = 7
    private val SUNDAY = 1

    private fun store(hours: String = "", schedule: Map<String, String> = emptyMap()) =
        com.denis.shaormafinder.domain.StoreModel(Hours = hours, Schedule = schedule)

    @Test
    fun withoutScheduleUsesHoursEveryDay() {
        val s = store(hours = "10 am - 10 pm")
        assertEquals(Status.OPEN, OpeningHours.statusFor(s, SUNDAY, at(12)))
        assertEquals("10 am - 10 pm", OpeningHours.hoursForDay(s, SATURDAY))
    }

    @Test
    fun scheduleDiffersPerDay() {
        val s = store(
            hours = "10:00 - 22:00",
            schedule = mapOf("fri" to "10:00 - 03:00", "sat" to "12:00 - 03:00", "sun" to "închis")
        )
        assertEquals(Status.CLOSED, OpeningHours.statusFor(s, SUNDAY, at(14)))      // duminică închis
        assertEquals(Status.CLOSED, OpeningHours.statusFor(s, SATURDAY, at(11)))    // sâmbătă deschide la 12
        assertEquals(Status.OPEN, OpeningHours.statusFor(s, SATURDAY, at(1)))       // continuă programul de vineri
        assertEquals(Status.CLOSING_SOON, OpeningHours.statusFor(s, SATURDAY, at(2, 45)))
        assertEquals(Status.OPEN, OpeningHours.statusFor(s, SUNDAY, at(2)))         // continuă programul de sâmbătă
        assertEquals("10:00 - 22:00", OpeningHours.hoursForDay(s, 2))              // luni: lipsește -> Hours
    }
}
