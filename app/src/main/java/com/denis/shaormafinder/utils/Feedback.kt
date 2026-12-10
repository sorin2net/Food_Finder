package com.denis.shaormafinder.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.denis.shaormafinder.domain.Cities
import com.denis.shaormafinder.domain.StoreModel

/**
 * Mesaje către dezvoltator, trimise prin aplicația de email a utilizatorului.
 * Subiectul și textul sunt completate deja, ca utilizatorul să scrie doar ce lipsește.
 */
object Feedback {
    const val EMAIL = "dumitriudenisgabriel@gmail.com"

    fun reportStoreSubject(store: StoreModel): String = "Informație greșită: ${store.Title}"

    fun reportStoreBody(store: StoreModel): String = buildString {
        appendLine("Local: ${store.Title}")
        if (store.Address.isNotBlank()) appendLine("Adresă: ${store.Address}")
        Cities.cityOf(store).takeIf { it.isNotBlank() }?.let { appendLine("Oraș: $it") }
        appendLine("Cod: ${store.getUniqueId()}")
        appendLine()
        appendLine("Ce e greșit? (șterge ce nu se potrivește)")
        appendLine("- Prețul (cât costă de fapt?)")
        appendLine("- Programul")
        appendLine("- S-a închis definitiv")
        appendLine("- Lipsește poza sau poza e greșită")
        appendLine("- Adresa sau locul de pe hartă")
        appendLine("- Altceva:")
    }

    fun missingStoreBody(city: String?): String = buildString {
        appendLine("Numele localului:")
        appendLine("Orașul: ${city.orEmpty()}")
        appendLine("Adresa:")
        appendLine("Link (Google Maps, Wolt, Glovo, Facebook), dacă ai:")
    }

    fun reportStore(context: Context, store: StoreModel) =
        send(context, reportStoreSubject(store), reportStoreBody(store))

    fun reportMissingStore(context: Context, city: String?) =
        send(context, "Lipsește o shaormerie", missingStoreBody(city))

    fun contact(context: Context) = send(context, "Solicitare Suport Shaorma Finder", "")

    private fun send(context: Context, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$EMAIL")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, body)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Trimite email")) }
            .onFailure { Toast.makeText(context, "Nu ai o aplicație de email. Scrie-ne la $EMAIL", Toast.LENGTH_LONG).show() }
    }
}
