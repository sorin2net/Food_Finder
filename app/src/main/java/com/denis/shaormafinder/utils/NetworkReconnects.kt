package com.denis.shaormafinder.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Numără de câte ori a revenit internetul. Pozele care n-au venit cât timp nu era rețea
 * se uită la acest număr și se cer din nou când crește.
 */
object NetworkReconnects {
    private val _count = MutableStateFlow(0)
    private var registered = false

    fun count(context: Context): StateFlow<Int> {
        if (!registered) {
            registered = true
            try {
                val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
                var first = true
                cm?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        // Primul apel vine imediat la înregistrare dacă e deja rețea; nu e o revenire.
                        if (first) { first = false; return }
                        _count.value++
                    }
                    override fun onLost(network: Network) { first = false }
                })
            } catch (e: Exception) {
                // Fără callback, pozele păstrează reîncercările obișnuite.
            }
        }
        return _count
    }
}
