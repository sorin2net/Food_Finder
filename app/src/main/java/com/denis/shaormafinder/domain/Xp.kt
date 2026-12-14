package com.denis.shaormafinder.domain

/**
 * Sistemul de XP: de unde vin punctele, cât valorează și limitele pe zi.
 * Totul e calculat aici, fără Android, ca să poată fi testat.
 * XP-ul se ține doar pe telefon.
 */
object Xp {

    /** O sursă de XP: câte puncte dă o dată și de câte ori pe zi (null = fără limită pe zi). */
    enum class Source(val points: Int, val dailyLimit: Int?, val label: String) {
        DAILY_VISIT(5, 1, "Deschizi aplicația zilnic"),
        TIME_IN_APP(1, 10, "Fiecare minut în aplicație"),
        STORE_OPENED(2, 5, "Deschizi un local"),
        FAVORITE_ADDED(5, null, "Adaugi un local la favorite"),
        WHEEL_SPIN(3, 1, "Învârți roata"),
        REVIEW_WRITTEN(10, 3, "Scrii prima recenzie la un local"),
        REWARDED_AD(25, 4, "Te uiți la o reclamă din Suport")
    }

    data class Rank(val name: String, val minPoints: Int)

    val ranks = listOf(
        Rank("La Dietă", 0),
        Rank("Ciugulitor", 150),
        Rank("Pofticios", 400),
        Rank("Mâncăcios", 800),
        Rank("Gurmand", 1_500),
        Rank("Devorator", 2_500),
        Rank("Maestru al Lipiei", 4_000),
        Rank("Pașa Shaormei", 6_000),
        Rank("Vizir al Kebabului", 9_000),
        Rank("Sultan", 13_000)
    )

    fun rankFor(points: Int): Rank = ranks.last { points >= it.minPoints }

    fun nextRank(points: Int): Rank? = ranks.firstOrNull { it.minPoints > points }

    /** Cât din drumul până la rangul următor e parcurs (1 la rangul maxim). */
    fun progress(points: Int): Float {
        val current = rankFor(points)
        val next = nextRank(points) ?: return 1f
        return ((points - current.minPoints).toFloat() / (next.minPoints - current.minPoints)).coerceIn(0f, 1f)
    }

    /**
     * Ce s-a câștigat în ziua curentă.
     * counts: de câte ori a dat XP fiecare sursă azi; ids: localurile deja numărate azi (pentru STORE_OPENED).
     */
    data class Day(
        val date: String = "",
        val counts: Map<String, Int> = emptyMap(),
        val ids: Set<String> = emptySet()
    )

    /** Rezultatul unei acordări: punctele primite (0 dacă s-a atins limita) și ziua actualizată. */
    data class Grant(val points: Int, val day: Day)

    /**
     * Acordă XP pentru o acțiune.
     * today: data de azi ("2026-12-10"); ziua se resetează automat la o dată nouă.
     * id: localul (pentru STORE_OPENED și FAVORITE_ADDED).
     * everFavorited: localurile care au dat deja XP la favorite (o singură dată pe local, oricând).
     * everReviewed: localurile care au dat deja XP pentru recenzie (o singură dată pe local, chiar dacă o ștergi și o scrii iar).
     */
    fun grant(
        day: Day,
        source: Source,
        today: String,
        id: String? = null,
        everFavorited: Set<String> = emptySet(),
        everReviewed: Set<String> = emptySet()
    ): Grant {
        val current = if (day.date == today) day else Day(date = today)
        val used = current.counts[source.name] ?: 0
        if (source.dailyLimit != null && used >= source.dailyLimit) return Grant(0, current)
        when (source) {
            Source.STORE_OPENED -> {
                val key = id ?: return Grant(0, current)
                if (key in current.ids) return Grant(0, current)
                return Grant(source.points, current.copy(counts = current.counts + (source.name to used + 1), ids = current.ids + key))
            }
            Source.FAVORITE_ADDED -> {
                val key = id ?: return Grant(0, current)
                if (key in everFavorited) return Grant(0, current)
            }
            Source.REVIEW_WRITTEN -> {
                val key = id ?: return Grant(0, current)
                if (key in everReviewed) return Grant(0, current)
            }
            else -> {}
        }
        return Grant(source.points, current.copy(counts = current.counts + (source.name to used + 1)))
    }

    /** Câte reclame mai poate vedea azi pentru XP. */
    fun adsLeftToday(day: Day, today: String): Int {
        val limit = Source.REWARDED_AD.dailyLimit ?: return Int.MAX_VALUE
        val used = if (day.date == today) day.counts[Source.REWARDED_AD.name] ?: 0 else 0
        return (limit - used).coerceAtLeast(0)
    }
}

/** Forma salvată pe telefon a zilei de XP (în pachetul domain, ca R8 să nu-i schimbe câmpurile). */
data class XpDayJson(val date: String?, val counts: Map<String, Int>?, val ids: List<String>?)
