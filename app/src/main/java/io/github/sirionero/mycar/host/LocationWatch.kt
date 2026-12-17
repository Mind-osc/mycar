package io.github.sirionero.mycar.host

import android.Manifest
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.github.sirionero.mycar.MyCarLog

/**
 * For the log only: whether a position still reaches myCar while [LocationKeepAlive] runs, and when the
 * phone's screen goes off, comes on or is unlocked. Listens on the passive provider, so it asks for no
 * fix of its own: it sees the ones the car's map asks for. If myCar's process has no location to lend
 * (the service started without Android's while-in-use grant), these stop with the phone locked, and the
 * log says so. Never logs a position, only counts.
 */
internal class LocationWatch(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var fixes = 0
    private var lastFixAt = 0L
    private var flowing: Boolean? = null
    private var running = false

    private val listener = LocationListener { _: Location ->
        fixes++
        lastFixAt = SystemClock.elapsedRealtime()
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            val what = when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> "screen off"
                Intent.ACTION_SCREEN_ON -> "screen on"
                Intent.ACTION_USER_PRESENT -> "unlocked"
                else -> return
            }
            MyCarLog.i("location watch: phone $what (${state()}, $fixes fixes since the last line)")
            fixes = 0
        }
    }

    private val check = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.elapsedRealtime()
            val isFlowing = lastFixAt > 0 && now - lastFixAt < STALE_MS
            if (isFlowing != flowing) {
                flowing = isFlowing
                MyCarLog.i(
                    if (isFlowing) "location watch: positions reach myCar (${state()})"
                    else "location watch: NO position for ${if (lastFixAt == 0L) "the whole time so far" else "${(now - lastFixAt) / 1000} s"} (${state()})",
                )
            }
            main.postDelayed(this, CHECK_MS)
        }
    }

    fun start() {
        if (running) return
        running = true
        val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching {
                context.getSystemService(LocationManager::class.java)
                    ?.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            }.onFailure { MyCarLog.w("location watch: can't listen (${it.message})") }
        }
        runCatching {
            context.registerReceiver(
                screen,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                },
            )
        }
        main.postDelayed(check, CHECK_MS)
    }

    fun stop() {
        if (!running) return
        running = false
        main.removeCallbacks(check)
        runCatching { context.getSystemService(LocationManager::class.java)?.removeUpdates(listener) }
        runCatching { context.unregisterReceiver(screen) }
    }

    private fun state(): String {
        val locked = runCatching { context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked }.getOrNull()
        return "phone locked: $locked, keep-alive ${LocationKeepAlive.state}"
    }

    private companion object {
        const val CHECK_MS = 5_000L
        /** A map asks for a fix a second; 10 s without one is a stop, not a gap. */
        const val STALE_MS = 10_000L
    }
}
