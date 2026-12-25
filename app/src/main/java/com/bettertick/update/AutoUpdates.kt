package com.bettertick.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Applies only to unattended checks. The explicit update button is always available. */
internal data class AutoUpdates(val enabled: Boolean = true, val wifiOnly: Boolean = false) {
    fun allows(trigger: AppUpdater.Trigger, wifi: () -> Boolean): Boolean =
        trigger == AppUpdater.Trigger.USER || (enabled && (!wifiOnly || wifi()))

    fun save(context: Context) {
        preferences(context).edit().putBoolean("enabled", enabled).putBoolean("wifiOnly", wifiOnly).apply()
        if (!enabled) AppUpdater.discardPending()
        AppUpdateWorker.enqueue(context.applicationContext)
    }

    companion object {
        private fun preferences(context: Context) =
            context.getSharedPreferences("daydrift_updates", Context.MODE_PRIVATE)

        fun read(context: Context) = preferences(context).let {
            AutoUpdates(it.getBoolean("enabled", true), it.getBoolean("wifiOnly", false))
        }

        fun allowed(context: Context, trigger: AppUpdater.Trigger): Boolean =
            read(context).allows(trigger) {
                val manager = context.getSystemService(ConnectivityManager::class.java)
                manager?.getNetworkCapabilities(manager.activeNetwork)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
    }
}
