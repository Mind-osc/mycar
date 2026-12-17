package io.github.sirionero.mycar

import android.content.Context

/**
 * The head units that answer the ServiceDiscoveryRequest only with myCar's icons and an id
 * ([DiscoveryRequest.withIcons]), by the fingerprint of their certificate ([PhoneTls.headUnitKey]).
 * Learned when a head unit stays silent after the request ([DiscoveryRequest.afterSilence]), kept
 * once it answers ([DiscoveryRequest.afterAnswer]). A head unit not here gets the request as ever.
 */
object SdrIconCars {

    private const val PREFS = "mycar_sdr_icons"

    fun learned(context: Context, key: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, false)

    fun remember(context: Context, key: String, icons: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(key, false) == icons) return
        prefs.edit().apply { if (icons) putBoolean(key, true) else remove(key) }.apply()
    }
}
