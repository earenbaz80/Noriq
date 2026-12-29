package com.nvgps.app.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Indica si la red activa es una red WiFi. */
fun isOnWifiNetwork(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}
