package com.denis.shaormafinder.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class UserManager(private val context: Context) {
    private val sharedPreferences = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)

    fun saveName(name: String) {
        sharedPreferences.edit { putString("user_name", name) }
    }

    fun getName(): String {
        return sharedPreferences.getString("user_name", "Utilizatorule") ?: "Utilizatorule"
    }


    fun savePoints(points: Int) {
        sharedPreferences.edit { putInt("user_points", points) }
    }
    fun saveLastTimerTimestamp(timestamp: Long) {
        sharedPreferences.edit { putLong("last_timer_timestamp", timestamp) }
    }

    fun getLastTimerTimestamp(): Long {
        return sharedPreferences.getLong("last_timer_timestamp", 0L)
    }

    fun getPoints(): Int {
        return sharedPreferences.getInt("user_points", 0)
    }

    // ---------- XP: ce s-a câștigat azi și localurile care au dat deja XP la favorite ----------

    private val gson = com.google.gson.Gson()

    fun getXpDay(): com.denis.shaormafinder.domain.Xp.Day =
        runCatching {
            gson.fromJson(sharedPreferences.getString("xp_day", null), com.denis.shaormafinder.domain.XpDayJson::class.java)
                ?.let { com.denis.shaormafinder.domain.Xp.Day(it.date.orEmpty(), it.counts.orEmpty(), it.ids.orEmpty().toSet()) }
        }.getOrNull() ?: com.denis.shaormafinder.domain.Xp.Day()

    fun saveXpDay(day: com.denis.shaormafinder.domain.Xp.Day) {
        sharedPreferences.edit { putString("xp_day", gson.toJson(com.denis.shaormafinder.domain.XpDayJson(day.date, day.counts, day.ids.toList()))) }
    }

    /** La prima pornire cu XP-ul nou, favoritele existente sunt considerate deja răsplătite. */
    fun getFavoritedForXp(currentFavorites: Set<String>): Set<String> {
        if (!sharedPreferences.contains("xp_favorited")) {
            sharedPreferences.edit { putStringSet("xp_favorited", currentFavorites) }
        }
        return sharedPreferences.getStringSet("xp_favorited", emptySet()).orEmpty().toSet()
    }

    fun addFavoritedForXp(key: String, currentFavorites: Set<String>) {
        val set = getFavoritedForXp(currentFavorites) + key
        sharedPreferences.edit { putStringSet("xp_favorited", set) }
    }

    /** Localurile care au dat deja XP pentru recenzie (o singură dată pe local). */
    fun getReviewedForXp(): Set<String> = sharedPreferences.getStringSet("xp_reviewed", emptySet()).orEmpty().toSet()

    fun addReviewedForXp(key: String) {
        sharedPreferences.edit { putStringSet("xp_reviewed", getReviewedForXp() + key) }
    }

    // Contul cu care s-a sincronizat ultima dată XP-ul de pe telefon și cât era XP-ul atunci (vezi CloudXp.localForAccount).
    fun getXpOwner(): Pair<String?, Int> =
        sharedPreferences.getString("xp_owner", null) to sharedPreferences.getInt("xp_owner_points", 0)

    fun saveXpOwner(uid: String, points: Int) {
        sharedPreferences.edit { putString("xp_owner", uid); putInt("xp_owner_points", points) }
    }

    /** După ștergerea contului: XP-ul rămas pe telefon nu mai e al nimănui și trece la contul următor. */
    fun clearXpOwner() {
        sharedPreferences.edit { remove("xp_owner"); remove("xp_owner_points") }
    }

    fun saveImagePath(path: String) {
        sharedPreferences.edit { putString("user_image_path", path) }
    }

     fun getImagePath(): String? {
        return sharedPreferences.getString("user_image_path", null)
    }

    /**
     * Copiază poza aleasă în memoria aplicației. Fiecare poză primește un nume nou,
     * altfel Coil (care ține imaginile în cache după cale) ar afișa în continuare poza veche.
     */
    fun copyImageToInternalStorage(uri: Uri): String? {
        return try {
            val file = File(context.filesDir, "profile_${System.currentTimeMillis()}.jpg")
            val copied = context.contentResolver.openInputStream(uri)?.use { input: InputStream ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            } ?: return null
            if (copied <= 0L) {
                file.delete()
                return null
            }
            // Ștergem pozele vechi ca să nu se adune fișiere.
            context.filesDir.listFiles { f -> f.name.startsWith("profile_") && f != file }
                ?.forEach { it.delete() }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }
}