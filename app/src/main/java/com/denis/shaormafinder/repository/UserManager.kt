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