package com.denis.shaormafinder.auth

import android.util.Log
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.LeaderEntry
import com.denis.shaormafinder.domain.Leaderboard
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/**
 * Citește clasamentul pe pagini de câte [Leaderboard.SIZE], de sus în jos, doar la cerere (nu în timp real).
 * Regulile permit doar interogări de cel mult 50 de rânduri, deci nimeni nu poate descărca toată lista odată.
 */
object LeaderboardRepository {

    /** Unde s-a oprit ultima pagină: XP-ul și uid-ul ultimului rând citit din Firebase. */
    data class Cursor(val xp: Int, val uid: String)

    /** O pagină: rândurile valide, de unde continuăm și dacă mai e ceva dedesubt. */
    data class Page(val entries: List<LeaderEntry>, val next: Cursor?, val hasMore: Boolean)

    private fun parse(s: DataSnapshot, xpOverride: Int? = null): LeaderEntry? {
        val xp = xpOverride ?: (s.child("xp").value as? Number)?.toInt() ?: return null
        val name = s.child("name").value as? String ?: return null
        return LeaderEntry(
            uid = s.key ?: return null,
            name = name,
            photoUrl = s.child("photoUrl").value as? String,
            city = s.child("city").value as? String,
            xp = xp
        )
    }

    /**
     * null = nu s-a putut citi (fără internet).
     * Țara: din users/ după XP. Orașul: din leaderboard/{oraș} (doar uid și XP), apoi profilul fiecăruia.
     * [after] = continuă sub rândul acela (pagina următoare); null = de la primul loc.
     */
    suspend fun page(city: String?, after: Cursor?): Page? = try {
        val db = FirebaseDatabase.getInstance()
        if (city == null) {
            var q = db.getReference("users").orderByChild("xp")
            if (after != null) q = q.endAt(after.xp.toDouble(), after.uid)
            val raw = q.limitToLast(Leaderboard.SIZE).get().await().children.toList()
            val fresh = raw.filter { it.key != after?.uid }
            val last = raw.firstOrNull()
            Page(
                entries = fresh.mapNotNull { parse(it) },
                next = last?.let { s -> (s.child("xp").value as? Number)?.toInt()?.let { Cursor(it, s.key!!) } },
                hasMore = raw.size >= Leaderboard.SIZE
            )
        } else {
            val key = Leaderboard.cityKey(city)
            if (key == null) Page(emptyList(), null, false) else {
                var q = db.getReference("leaderboard").child(key).orderByValue()
                if (after != null) q = q.endAt(after.xp.toDouble(), after.uid)
                val raw = q.limitToLast(Leaderboard.SIZE).get().await().children.toList()
                val fresh = raw.filter { it.key != after?.uid }
                val profiles = coroutineScope {
                    fresh.map { s ->
                        async { s to db.getReference("users").child(s.key!!).get().await() }
                    }.awaitAll()
                }
                // Intrările rămase din alt oraș (profil mutat) se ignoră.
                val entries = profiles.mapNotNull { (score, profile) ->
                    parse(profile, (score.value as? Number)?.toInt())
                        ?.takeIf { it.city.equals(city, ignoreCase = true) }
                }
                val last = raw.firstOrNull()
                Page(
                    entries = entries,
                    next = last?.let { s -> (s.value as? Number)?.toInt()?.let { Cursor(it, s.key!!) } },
                    hasMore = raw.size >= Leaderboard.SIZE
                )
            }
        }
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.d("Leaderboard", "page failed", e)
        null
    }
}
