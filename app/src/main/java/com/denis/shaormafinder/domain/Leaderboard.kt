package com.denis.shaormafinder.domain

/** Un rând din clasament, așa cum e salvat în users/{uid}. */
data class LeaderEntry(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val city: String?,
    val xp: Int
)

/** Cum ordonăm și afișăm clasamentul. Fără cod Android, ca să poată fi testat. */
object Leaderboard {
    const val SIZE = 50

    /** Primii [SIZE], după XP descrescător; la egalitate, după nume. Înregistrările stricate se ignoră. */
    fun top(entries: List<LeaderEntry>, city: String? = null): List<LeaderEntry> =
        entries
            .filter { it.name.isNotBlank() && it.xp >= 0 }
            .filter { city == null || it.city.equals(city, ignoreCase = true) }
            .sortedWith(compareByDescending<LeaderEntry> { it.xp }.thenBy { it.name.lowercase() })
            .take(SIZE)

    /**
     * Cheia orașului în nodul leaderboard/. Null dacă orașul lipsește sau are caractere
     * interzise în cheile Firebase (. # $ [ ] /).
     */
    fun cityKey(city: String?): String? =
        city?.trim()?.takeIf { it.isNotEmpty() && it.length <= 40 && it.none { c -> c in ".#$[]/" } }

    /** Locul utilizatorului în listă (1, 2, ...) sau null dacă nu e în listă. */
    fun positionOf(uid: String?, list: List<LeaderEntry>): Int? =
        uid?.let { id -> list.indexOfFirst { it.uid == id }.takeIf { it >= 0 }?.plus(1) }

    /**
     * Rangul afișat pentru alt jucător. Rangurile mai mari decât al tău rămân surpriză: „???”.
     */
    fun visibleRank(theirXp: Int, myXp: Int): String {
        val theirs = Xp.rankFor(theirXp)
        return if (theirs.minPoints > Xp.rankFor(myXp).minPoints) "???" else theirs.name
    }
}
