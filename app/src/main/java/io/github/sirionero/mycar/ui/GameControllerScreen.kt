package io.github.sirionero.mycar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.games.GameController
import io.github.sirionero.mycar.games.RunningGame

/*
 * The phone as the controller of the game on the car's screen ("Control on phone"): the console's
 * keys alone, as big as the phone allows, under a slim bar with the game's name, its sound, Pause and
 * "Play here" - which turns the phone into a screen of the game too, picture and keys.
 */

/** The game's keys alone on the phone, for the game on the car's screen. */
@Composable
internal fun PhoneController(running: RunningGame, onClose: () -> Unit, onPlayHere: () -> Unit) {
    // Asked for to play: from where it was left.
    LaunchedEffect(running) { if (running.onCar) running.resume() }
    val hold = running.hold
    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = Color.White)
            }
            Icon(ImageVector.vectorResource(R.drawable.sym_smartphone), null, Modifier.size(18.dp), tint = ControllerBlue)
            Text(
                stringResource(R.string.games_controller_title, running.game.title),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            if (running.problem == null) {
                PhoneSoundKey(running)
                val paused = hold != RunningGame.Hold.NONE
                IconButton(onClick = { running.toggle() }) {
                    Icon(
                        ImageVector.vectorResource(if (paused) R.drawable.sym_play_arrow else R.drawable.sym_pause),
                        stringResource(if (paused) R.string.games_continue else R.string.games_pause),
                        tint = Color.White,
                    )
                }
                ControllerPill(stringResource(R.string.games_play_here), onPlayHere, lit = false)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            GameController(running, Modifier.fillMaxSize())
            val problem = running.problem
            when {
                problem != null -> ControllerCover(stringResource(R.string.games_open_failed, problem), null, null, onClose)
                // The car's screen went (the car switched off, Games closed): nothing to control.
                !running.onCar -> ControllerCover(
                    stringResource(R.string.games_controller_no_car),
                    stringResource(R.string.games_controller_no_car_text),
                    stringResource(R.string.games_play_here),
                    onPlayHere,
                )
            }
        }
    }
}

/** Over the controller when there's nothing to control: why, and a way on. */
@Composable
private fun ControllerCover(title: String, text: String?, action: String?, onAction: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .clickable(enabled = true, onClick = {})
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (text != null) {
            Text(text, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        if (action != null) Button(onClick = onAction) { Text(action) }
    }
}

/** The game's sound, on the phone: on, or off (by itself while other music plays). */
@Composable
internal fun PhoneSoundKey(running: RunningGame) {
    val heard = running.soundHeard
    IconButton(onClick = { running.toggleSound() }) {
        Icon(
            ImageVector.vectorResource(if (heard) R.drawable.sym_volume_up else R.drawable.sym_volume_off),
            stringResource(if (heard) R.string.games_sound_on else R.string.games_sound_off),
            tint = if (heard) Color.White else Color.White.copy(alpha = 0.6f),
        )
    }
}

/** A pill with the phone and words, plain to see: "Control on phone", or "Play here" back. */
@Composable
internal fun ControllerPill(label: String, onClick: () -> Unit, lit: Boolean = true) {
    Row(
        Modifier
            .padding(horizontal = 4.dp)
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (lit) ControllerBlue else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            ImageVector.vectorResource(if (lit) R.drawable.sym_smartphone else R.drawable.sym_sports_esports),
            null,
            Modifier.size(18.dp),
            tint = Color.White,
        )
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** myCar's accent, as on the car's "Control on phone". */
internal val ControllerBlue = Color(0xFF3D8BFF)
