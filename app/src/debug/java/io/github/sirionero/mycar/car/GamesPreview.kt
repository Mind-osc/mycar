package io.github.sirionero.mycar.car

import android.content.Context
import android.net.Uri
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.games.GameLibrary
import io.github.sirionero.mycar.games.Games
import io.github.sirionero.mycar.ui.GameActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Games in the car preview (debug only): `--es gameFile <path in filesDir>` adds that file to the
 * library as "Add games from the phone" would (the workflow pipes the test ROM in with run-as);
 * `--ez gameOpen true` then opens it on the car's screen as "Play on the car" does, and
 * `--ez gamePhone true` on the phone's. "Games only when parked" is on every run, as by default.
 */
internal object GamesPreview {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun set(context: Context, file: String?, open: Boolean, phone: Boolean) {
        val app = context.applicationContext
        Games.init(app)
        Games.setParkedOnly(true)
        if (file.isNullOrBlank()) return
        scope.launch {
            val added = GameLibrary.import(app, Uri.fromFile(File(app.filesDir, file)))
            val game = when (added) {
                is GameLibrary.Added.Done -> added.game
                is GameLibrary.Added.Already -> added.game
                else -> {
                    MyCarLog.w("preview: $file didn't go into the games' library - $added")
                    return@launch
                }
            }
            MyCarLog.i("preview: ${game.title} (${game.platform}) in the games' library as ${game.id}")
            if (phone) GameActivity.open(app, game.id)
            if (!open) return@launch
            // The car's screen comes up a moment after the preview starts.
            var waited = 0
            while (!GamesAsks.carUp && waited < 20_000) {
                delay(250)
                waited += 250
            }
            if (!GamesAsks.ask(game.id)) MyCarLog.w("preview: no car's screen to open ${game.id} on")
        }
    }
}
