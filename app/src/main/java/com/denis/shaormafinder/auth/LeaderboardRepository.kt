package com.denis.shaormafinder.auth

import android.util.Log
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.LeaderEntry
import com.denis.shaormafinder.domain.Leaderboard
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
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

    /** null = nu s-a putut citi (fără internet). */
    suspend fun load(city: String?): List<LeaderEntry>? = try {
        val users = FirebaseDatabase.getInstance().getReference("users")
        val query = if (city == null) {
            users.orderByChild("xp").limitToLast(Leaderboard.SIZE)
        } else {
            users.orderByChild("city").equalTo(city)
        }
        val snapshot = query.get().await()
        Leaderboard.top(snapshot.children.mapNotNull { parse(it) }, city)
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.d("Leaderboard", "load failed", e)
        null
    }
}
