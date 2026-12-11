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

/** Citește clasamentul din users/. Se citește doar la cerere (când deschizi cardul), nu în timp real. */
object LeaderboardRepository {

    private fun parse(s: DataSnapshot): LeaderEntry? {
        val xp = (s.child("xp").value as? Number)?.toInt() ?: return null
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
     * Țara: primii 50 din users/ după XP. Orașul: primii 50 din leaderboard/{oraș} (doar uid și XP),
     * apoi profilul fiecăruia. Regulile nu permit descărcarea tuturor utilizatorilor.
     */
    suspend fun load(city: String?): List<LeaderEntry>? = try {
        val db = FirebaseDatabase.getInstance()
        if (city == null) {
            val snapshot = db.getReference("users").orderByChild("xp").limitToLast(Leaderboard.SIZE).get().await()
            Leaderboard.top(snapshot.children.mapNotNull { parse(it) })
        } else {
            val key = Leaderboard.cityKey(city)
            if (key == null) emptyList() else {
                val ids = db.getReference("leaderboard").child(key)
                    .orderByValue().limitToLast(Leaderboard.SIZE).get().await()
                    .children.mapNotNull { it.key }
                val profiles = coroutineScope {
                    ids.map { uid -> async { db.getReference("users").child(uid).get().await() } }.awaitAll()
                }
                // Intrările rămase din alt oraș (profil mutat) se ignoră.
                Leaderboard.top(profiles.mapNotNull { parse(it) }, city)
            }
        }
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.d("Leaderboard", "load failed", e)
        null
    }
}
