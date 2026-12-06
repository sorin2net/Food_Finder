package com.denis.shaormafinder.domain

import java.util.Calendar

/**
 * Interpretează programul text din Firebase (ex: "10 am - 10 pm", "09:00 - 00:00",
 * "10 am - 1:30 am", "Non-stop") și spune dacă localul e deschis la o anumită oră.
 * Dacă formatul nu poate fi înțeles, întoarce null și UI-ul afișează doar textul brut.
 */
object OpeningHours {

    enum class Status { OPEN, CLOSING_SOON, CLOSED }

    private const val DAY = 24 * 60
    private const val CLOSING_SOON_MINUTES = 30

    private val timeRegex =
        Regex("""^(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?$""", RegexOption.IGNORE_CASE)

    /** Întoarce (deschidere, închidere) în minute de la miezul nopții, sau null. */
    fun parse(hours: String): Pair<Int, Int>? {
        val text = hours.trim().lowercase()
            .replace('–', '-')
            .replace('—', '-')
        if (text.isEmpty()) return null
        if ("non-stop" in text || "nonstop" in text || "24/7" in text || text == "24h") {
            return 0 to DAY
        }
        val parts = text.split("-").map { it.trim() }
        if (parts.size != 2) return null
        val open = parseTime(parts[0]) ?: return null
        val close = parseTime(parts[1]) ?: return null
        return open to close
    }

    private fun parseTime(raw: String): Int? {
        val match = timeRegex.matchEntire(raw) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return null
        val suffix = match.groupValues[3].replace(".", "")
        if (minute !in 0..59) return null

        if (suffix.isNotEmpty()) {
            if (hour !in 1..12) return null
            hour %= 12
            if (suffix == "pm") hour += 12
        } else {
            if (hour !in 0..24) return null
            if (hour == 24) hour = 0
        }
        return hour * 60 + minute
    }

    /** Statusul la un anumit minut din zi (0..1439), sau null dacă programul e necunoscut. */
    fun statusAt(hours: String, minuteOfDay: Int): Status? {
        val (open, close) = parse(hours) ?: return null
        if (close == DAY || open == close) return Status.OPEN // non-stop

        val minutesUntilClose: Int = if (close > open) {
            if (minuteOfDay < open || minuteOfDay >= close) return Status.CLOSED
            close - minuteOfDay
        } else {
            // Programul trece de miezul nopții (ex: 10 am - 3 am)
            when {
                minuteOfDay >= open -> DAY - minuteOfDay + close
                minuteOfDay < close -> close - minuteOfDay
                else -> return Status.CLOSED
            }
        }
        return if (minutesUntilClose <= CLOSING_SOON_MINUTES) Status.CLOSING_SOON else Status.OPEN
    }

    fun currentStatus(hours: String, now: Calendar = Calendar.getInstance()): Status? =
        statusAt(hours, now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE))

    // ---------- Program pe zile (câmpul Schedule) ----------

    /** Cheile din Schedule, în ordinea Calendar.DAY_OF_WEEK (1 = duminică). */
    private val dayKeys = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")

    private fun isClosedText(text: String): Boolean =
        text.trim().lowercase() in setOf("închis", "inchis", "closed", "-")

    /** Textul programului pentru o zi (1 = duminică ... 7 = sâmbătă). */
    fun hoursForDay(store: StoreModel, dayOfWeek: Int): String {
        if (store.Schedule.isEmpty()) return store.Hours
        val key = dayKeys[(dayOfWeek - 1).mod(7)]
        return store.Schedule[key] ?: store.Schedule["default"] ?: store.Hours
    }

    fun statusFor(store: StoreModel, dayOfWeek: Int, minuteOfDay: Int): Status? {
        val todayText = hoursForDay(store, dayOfWeek)
        val today = if (isClosedText(todayText)) Status.CLOSED else statusAt(todayText, minuteOfDay)
        if (today == Status.OPEN || today == Status.CLOSING_SOON) return today

        // Programul de ieri poate trece de miezul nopții (ex: vineri 10:00 - 03:00, iar acum e sâmbătă 01:00).
        val yesterdayText = hoursForDay(store, if (dayOfWeek == 1) 7 else dayOfWeek - 1)
        if (!isClosedText(yesterdayText)) {
            val (open, close) = parse(yesterdayText) ?: return today
            if (close < open && minuteOfDay < close) {
                return if (close - minuteOfDay <= CLOSING_SOON_MINUTES) Status.CLOSING_SOON else Status.OPEN
            }
        }
        return today
    }

    fun statusFor(store: StoreModel, now: Calendar = Calendar.getInstance()): Status? =
        statusFor(store, now.get(Calendar.DAY_OF_WEEK), now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE))

    /** Programul de azi, pentru afișare. */
    fun todayHours(store: StoreModel, now: Calendar = Calendar.getInstance()): String =
        hoursForDay(store, now.get(Calendar.DAY_OF_WEEK))
}
