package com.denis.shaormafinder.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** O recenzie, așa cum e salvată în reviews/{local}/{uid}. Numele, poza și XP-ul sunt copiate din profil la scriere. */
data class Review(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val xp: Int,
    val stars: Int,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** Un răspuns la o recenzie, din replies/{local}/{reviewUid}/{id}. Numele e copiat din profil la scriere. */
data class Reply(
    val id: String,
    val reviewUid: String,
    val uid: String,
    val name: String,
    val text: String,
    val createdAt: Long
)

/** Un raport trimis de un utilizator, din reports/{id}. Îl citește doar adminul. */
data class Report(
    val id: String,
    val city: String,
    val storeKey: String,
    val reviewUid: String,
    val replyId: String?,
    val reporterUid: String,
    val reason: String,
    val createdAt: Long
) {
    val storePath: String get() = "$city/$storeKey"
}

/** Media unui local, din reviewStats/{local}: câte recenzii și suma stelelor. */
data class ReviewStats(val count: Int, val sum: Int) {
    val average: Double? get() = if (count > 0) sum.toDouble() / count else null
}

/** Reguli de afișare pentru recenzii. Fără cod Android, ca să poată fi testate. */
object Reviews {
    /** Câte recenzii pe o pagină. */
    const val PAGE = 10

    /** Cel mult atâtea caractere în textul unei recenzii (la fel ca în reguli). */
    const val MAX_TEXT = 500

    /** Cel mult atâtea caractere într-un răspuns (la fel ca în reguli). */
    const val MAX_REPLY = 300

    /** Motivele din care alegi când raportezi o recenzie sau un răspuns. */
    val REPORT_REASONS = listOf("Limbaj vulgar sau jignitor", "Spam sau reclamă", "Informații false sau înșelătoare", "Altceva")

    /** Câte răspunsuri arătăm sub o recenzie înainte de „Vezi toate”. */
    const val REPLIES_SHOWN = 2

    /** Textul de salvat al unui răspuns: fără spații la capete și tăiat la [MAX_REPLY]. */
    fun cleanReply(text: String): String = text.trim().take(MAX_REPLY)

    /** Răspunsurile de afișat sub o recenzie: fără cele ascunse de admin și fără cele goale, cele mai vechi întâi. */
    fun visibleReplies(replies: List<Reply>?, hidden: Set<String>, blocked: Set<String> = emptySet()): List<Reply> =
        replies.orEmpty().filter { it.id !in hidden && it.uid !in blocked && it.text.isNotBlank() }.sortedWith(compareBy({ it.createdAt }, { it.id }))

    /** „1 răspuns”, „5 răspunsuri”, „20 de răspunsuri”. */
    fun replyCountLabel(n: Int): String = when {
        n == 1 -> "1 răspuns"
        n < 20 || n % 100 in 1..19 -> "$n răspunsuri"
        else -> "$n de răspunsuri"
    }

    /** Textul de salvat: fără spații la capete și tăiat la [MAX_TEXT]. */
    fun cleanText(text: String): String = text.trim().take(MAX_TEXT)

    /**
     * Media după o schimbare a propriei recenzii, cum o cer regulile:
     * creare (oldStars null) +1 și +stele, editare doar diferența, ștergere (newStars null) -1 și -stele.
     */
    fun statsAfter(old: ReviewStats?, oldStars: Int?, newStars: Int?): ReviewStats {
        val count = (old?.count ?: 0) + (if (newStars != null) 1 else 0) - (if (oldStars != null) 1 else 0)
        val sum = (old?.sum ?: 0) + (newStars ?: 0) - (oldStars ?: 0)
        return ReviewStats(count.coerceAtLeast(0), sum.coerceAtLeast(0))
    }

    /** „4,3” (o zecimală, cu virgulă), sau null dacă nu sunt recenzii. */
    fun averageLabel(stats: ReviewStats?): String? =
        stats?.average?.let { String.format(Locale.ROOT, "%.1f", it).replace('.', ',') }

    /** „1 recenzie”, „5 recenzii”, „20 de recenzii”, „101 recenzii” (regula din română pentru „de”). */
    fun countLabel(n: Int): String = when {
        n == 1 -> "1 recenzie"
        n < 20 || n % 100 in 1..19 -> "$n recenzii"
        else -> "$n de recenzii"
    }

    /** Câte stele pline arată media (rotunjit la cea mai apropiată stea). */
    fun fullStars(stats: ReviewStats?): Int = stats?.average?.let { Math.round(it).toInt().coerceIn(0, 5) } ?: 0

    /**
     * Ce arătăm dintr-o pagină: fără recenziile ascunse de admin și fără a ta
     * (a ta apare separat, deasupra listei).
     */
    fun visible(page: List<Review>, hidden: Set<String>, myUid: String?, blocked: Set<String> = emptySet()): List<Review> =
        page.filter { it.uid !in hidden && it.uid !in blocked && it.uid != myUid && it.stars in 1..5 }

    /** „14 dec. 2026, 13:05”, în ora României. */
    fun dateLabel(millis: Long, zone: TimeZone = TimeZone.getTimeZone("Europe/Bucharest")): String {
        val months = arrayOf("ian.", "feb.", "mar.", "apr.", "mai", "iun.", "iul.", "aug.", "sept.", "oct.", "nov.", "dec.")
        val cal = java.util.Calendar.getInstance(zone).apply { timeInMillis = millis }
        val time = SimpleDateFormat("HH:mm", Locale.ROOT).apply { timeZone = zone }.format(Date(millis))
        return "${cal.get(java.util.Calendar.DAY_OF_MONTH)} ${months[cal.get(java.util.Calendar.MONTH)]} ${cal.get(java.util.Calendar.YEAR)}, $time"
    }
}
