package io.github.sirionero.mycar.car

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.design.MyCarPalette
import io.github.sirionero.mycar.car.design.MyCarRadius
import io.github.sirionero.mycar.car.design.MyCarSpace
import io.github.sirionero.mycar.games.GameScreen
import io.github.sirionero.mycar.games.GameSurface
import io.github.sirionero.mycar.games.KeySource
import io.github.sirionero.mycar.games.RunningGame
import io.github.sirionero.mycar.ui.GameActivity
import kotlinx.coroutines.delay

/*
 * The game on the car's screen, wherever it is - Games full screen, a part of a page, beside the
 * map - with what goes round it: its sound key, and "Control on phone", which opens the phone as
 * the game's controller. While the phone is the controller, the car shows the picture alone, bigger.
 */

/** When "Control on phone" was last tapped, on elapsedRealtime: the car says to look at the phone until it is. */
internal object PhoneKeysAsk {
    var at by mutableLongStateOf(0L)
        private set

    fun asked() {
        at = SystemClock.elapsedRealtime()
    }
}

/** Opens [running]'s controller on the phone: its keys, big, over the lock screen too. */
internal fun openPhoneController(context: android.content.Context, running: RunningGame) {
    MyCarLog.i("games: the car asked for the phone as controller")
    PhoneKeysAsk.asked()
    GameActivity.openController(context, running.game.id)
}

/**
 * The game on a screen of the car: its picture, its keys round it where they fit ([keysFit]) and
 * the phone isn't the controller, and over it why it waits (paused, a call, the car moving with
 * "Games only when parked" on, a game that didn't open). A tap where there's no key goes on.
 */
@Composable
internal fun GameStage(
    running: RunningGame,
    allowed: Boolean,
    modifier: Modifier = Modifier,
    keysFit: Boolean = true,
    part: Boolean = false,
) {
    // The keys back on the car too, while the phone is the controller: until the phone stops being it.
    var carKeysToo by remember(running) { mutableStateOf(false) }
    val phoneKeys = running.phoneKeys
    LaunchedEffect(phoneKeys) { if (!phoneKeys) carKeysToo = false }
    val hold = running.hold
    Box(modifier.background(Color.Black)) {
        GameSurface(
            running, GameScreen.CAR, KeySource.CAR_TOUCH, Modifier.fillMaxSize(),
            showKeys = keysFit && (!phoneKeys || carKeysToo),
            part = part,
            onTapAway = { if (running.hold != RunningGame.Hold.NONE) running.resume() },
        )
        Column(
            Modifier.align(Alignment.TopCenter).padding(MyCarSpace.S),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MyCarSpace.XS),
        ) {
            if (phoneKeys && !carKeysToo) {
                GameNote(
                    stringResource(R.string.games_keys_on_phone),
                    R.drawable.sym_smartphone,
                    action = if (keysFit) stringResource(R.string.games_keys_show_here) else null,
                ) { carKeysToo = true }
            } else if (!phoneKeys) {
                // Just asked: until the phone's controller is up, where to look.
                val asked = PhoneKeysAsk.at
                var waiting by remember(asked) { mutableStateOf(asked != 0L && SystemClock.elapsedRealtime() - asked < ASK_SHOWN_MS) }
                LaunchedEffect(asked) {
                    if (waiting) {
                        delay(ASK_SHOWN_MS)
                        waiting = false
                    }
                }
                if (waiting) GameNote(stringResource(R.string.games_phone_keys_look), R.drawable.sym_smartphone)
            }
            // Music that plays goes on: said for a moment as the game keeps quiet over it.
            val quietForMusic = running.musicPlays && running.sound == RunningGame.Sound.AUTO
            var musicNote by remember(running) { mutableStateOf(false) }
            LaunchedEffect(quietForMusic) {
                musicNote = quietForMusic
                if (quietForMusic) {
                    delay(MUSIC_NOTE_MS)
                    musicNote = false
                }
            }
            if (musicNote) GameNote(stringResource(R.string.games_music_goes_on), R.drawable.sym_volume_off)
        }
        val problem = running.problem
        when {
            problem != null -> GameCover(stringResource(R.string.games_open_failed, problem), null) {}
            !allowed -> GamesParkedCover()
            hold != RunningGame.Hold.NONE -> GameCover(
                stringResource(R.string.games_paused),
                stringResource(if (hold == RunningGame.Hold.BUSY || hold == RunningGame.Hold.CALL) R.string.games_sound_busy else R.string.games_tap_to_continue),
            ) { running.resume() }
        }
    }
}

/** A small note over the game, with an optional action at its end. */
@Composable
private fun GameNote(text: String, icon: Int, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier
            .clip(RoundedCornerShape(MyCarRadius.Card))
            .background(Color.Black.copy(alpha = 0.72f))
            .then(if (action != null) Modifier.clickable(onClick = onAction) else Modifier)
            .heightIn(min = 40.dp)
            .padding(horizontal = MyCarSpace.M, vertical = MyCarSpace.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyCarSpace.S),
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = Color.White)
        Text(text, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (action != null) {
            Text(action, color = MyCarPalette.Accent, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** The game's sound: on, or off (by itself while other music plays); a tap turns it the other way. */
@Composable
internal fun GameSoundKey(running: RunningGame, size: Dp = 44.dp, tint: Color = MaterialTheme.colorScheme.onSurface) {
    val heard = running.soundHeard
    Box(
        Modifier.size(size).clip(CircleShape).clickable { running.toggleSound() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (heard) R.drawable.sym_volume_up else R.drawable.sym_volume_off),
            stringResource(if (heard) R.string.games_sound_on else R.string.games_sound_off),
            Modifier.size(22.dp),
            tint = if (heard) tint else tint.copy(alpha = 0.6f),
        )
    }
}

/**
 * "Control on phone": a pill with the phone and its name, plain to see, that opens the phone as the
 * game's controller. Lit while the phone is it. [compact] leaves the phone alone, for narrow places.
 */
@Composable
internal fun PhoneKeysPill(running: RunningGame, compact: Boolean = false) {
    val context = LocalContext.current
    val on = running.phoneKeys
    val label = stringResource(R.string.games_phone_keys)
    Row(
        Modifier
            .padding(horizontal = MyCarSpace.XS)
            .height(34.dp)
            .widthIn(min = 34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (on) MyCarPalette.Accent else MyCarPalette.Accent.copy(alpha = 0.18f))
            .clickable(onClickLabel = label) { openPhoneController(context, running) }
            .padding(horizontal = if (compact) MyCarSpace.S else MyCarSpace.M),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyCarSpace.XS),
    ) {
        Icon(painterResource(R.drawable.sym_smartphone), if (compact) label else null, Modifier.size(18.dp), tint = if (on) Color.White else MyCarPalette.Accent)
        if (!compact) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (on) Color.White else MyCarPalette.Accent,
                maxLines = 1,
            )
        }
    }
}

/** Over the game while it waits: why, and a tap goes on. */
@Composable
internal fun GameCover(title: String, text: String?, onTap: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onTap),
        verticalArrangement = Arrangement.spacedBy(MyCarSpace.M, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.sym_play_arrow), null, Modifier.size(64.dp), tint = Color.White)
        Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (text != null) {
            Text(
                text,
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = MyCarSpace.XL),
            )
        }
    }
}

/** Over the game while the car moves, with "Games only when parked" on: the game waits. */
@Composable
internal fun GamesParkedCover() {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(enabled = true, onClick = {}),
        verticalArrangement = Arrangement.spacedBy(MyCarSpace.M, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.sym_sports_esports), null, Modifier.size(56.dp), tint = Color.White.copy(alpha = 0.7f))
        Text(
            stringResource(R.string.games_parked_title),
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.games_parked_text),
            color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = MyCarSpace.XL),
        )
    }
}

private const val ASK_SHOWN_MS = 8_000L
private const val MUSIC_NOTE_MS = 5_000L
