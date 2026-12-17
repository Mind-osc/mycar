package io.github.sirionero.mycar.games

import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import io.github.sirionero.mycar.car.CarServices
import io.github.sirionero.mycar.notify.MyCarNotificationListener

/**
 * Whether music plays on the phone besides a game, so the game leaves it be: the car's music app
 * (Xonos and the web players included, whose sound may not go through a player of the phone), a
 * media session that plays (with the notification access), or any other app's player of music. A
 * game's own player (USAGE_GAME) never counts. Asked at most every half second.
 */
internal object OtherMusic {

    @Volatile private var askedAt = 0L
    @Volatile private var last = false

    fun plays(context: Context): Boolean {
        if (CarServices.mediaOrNull()?.now?.value?.playing == true) return true
        val now = SystemClock.elapsedRealtime()
        if (now - askedAt < EVERY_MS) return last
        askedAt = now
        last = sessionsPlay(context) || playersPlay(context)
        return last
    }

    private fun sessionsPlay(context: Context): Boolean = try {
        context.getSystemService(MediaSessionManager::class.java)
            ?.getActiveSessions(ComponentName(context, MyCarNotificationListener::class.java))
            ?.any { it.playbackState?.state == PlaybackState.STATE_PLAYING } == true
    } catch (e: SecurityException) {
        // No notification access: the players say it below.
        false
    }

    /** Android lists only the players that play now to an app that asks. */
    private fun playersPlay(context: Context): Boolean = runCatching {
        context.getSystemService(AudioManager::class.java)?.activePlaybackConfigurations
            ?.any { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA } == true
    }.getOrDefault(false)

    private const val EVERY_MS = 500L
}
