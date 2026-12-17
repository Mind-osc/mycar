package io.github.sirionero.mycar.games

import android.content.Context
import io.github.sirionero.mycar.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Games' settings. Like Cinema's video, a game shows on the car's screen only with the car parked,
 * unless the owner turns that off on the phone (after a warning). On the phone, for a passenger,
 * a game always plays.
 */
object Games {

    private const val KEY_PARKED_ONLY = "games_parked_only"

    private var app: Context? = null
    private val parkedOnlyFlow = MutableStateFlow(true)

    val parkedOnly: StateFlow<Boolean> = parkedOnlyFlow.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext.also { this.app = it }
        parkedOnlyFlow.value = AppSettings.getString(app, KEY_PARKED_ONLY, "true") == "true"
        GameLibrary.init(app)
    }

    fun setParkedOnly(on: Boolean) {
        parkedOnlyFlow.value = on
        app?.let { AppSettings.putString(it, KEY_PARKED_ONLY, on.toString()) }
    }
}
