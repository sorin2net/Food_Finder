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

    /** Câți jucători de deasupra și de dedesubt se văd în jurul tău când se deschide clasamentul. */
    const val AROUND = 3

    /** Câte pagini (de câte [SIZE]) citim cel mult ca să te găsim în listă. */
    const val MAX_PAGES_TO_FIND_ME = 10

    /**
     * Ordinea din listă: XP descrescător, la egalitate după uid descrescător. E exact ordinea
     * inversă din Firebase, ca paginile citite una după alta să se lege fără goluri.
     */
    val order: Comparator<LeaderEntry> = compareByDescending<LeaderEntry> { it.xp }.thenByDescending { it.uid }

    /** Lipește o pagină nouă la cele deja citite: fără dubluri, fără înregistrări stricate, în ordine. */
    fun merge(loaded: List<LeaderEntry>, page: List<LeaderEntry>): List<LeaderEntry> =
        (loaded + page)
            .filter { it.name.isNotBlank() && it.xp >= 0 }
            .distinctBy { it.uid }
            .sortedWith(order)

    /**
     * Rândul tău arată mereu ce e acum pe telefon (nume, poză, XP), nu ce era în cont la ultima citire.
     * Dacă nu erai în paginile citite, intri doar dacă locul tău cade sigur între ele
     * ([complete] = s-a citit tot clasamentul).
     */
    fun withMe(list: List<LeaderEntry>, me: LeaderEntry?, complete: Boolean): List<LeaderEntry> {
        if (me == null) return list
        val others = list.filter { it.uid != me.uid }
        val fits = others.size != list.size || complete ||
            (others.isNotEmpty() && me.xp >= others.last().xp)
        return if (fits) (others + me).sortedWith(order) else others
    }

    /** Primul rând de arătat ca să te vezi cu [AROUND] jucători deasupra (sau de la început). */
    fun firstShown(myIndex: Int?): Int = if (myIndex == null || myIndex < 0) 0 else maxOf(0, myIndex - AROUND)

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
