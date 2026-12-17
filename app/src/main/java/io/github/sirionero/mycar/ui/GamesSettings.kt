package io.github.sirionero.mycar.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words
import io.github.sirionero.mycar.car.GamesAsks
import io.github.sirionero.mycar.games.GameCatalog
import io.github.sirionero.mycar.games.GameLibrary
import io.github.sirionero.mycar.games.Games
import io.github.sirionero.mycar.games.InstalledGame
import kotlinx.coroutines.launch

/**
 * Games, on the phone: the games here (each to play on the phone or on the car's screen, start over
 * or remove), the free games of Homebrew Hub, the phone's own game files, and whether a game shows
 * on the car's screen only with the car parked - on unless the driver turns it off, after a warning.
 */
@Composable
internal fun GamesSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { GameLibrary.init(context) }
    val games by GameLibrary.games.collectAsState()
    val covers by GameLibrary.covers.collectAsState()
    val parkedOnly by Games.parkedOnly.collectAsState()
    var warning by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<InstalledGame?>(null) }
    val catalogSize = remember { GameCatalog.games(context).size }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            var added = 0
            var already = 0
            var refused = 0
            for (uri in uris) {
                when (GameLibrary.import(context, uri)) {
                    is GameLibrary.Added.Done -> added++
                    is GameLibrary.Added.Already -> already++
                    else -> refused++
                }
            }
            val said = buildList {
                if (added > 0) add(Words.plural(R.plurals.games_added, added, added))
                if (already > 0) add(Words.plural(R.plurals.games_already, already, already))
                if (refused > 0) add(Words.plural(R.plurals.games_not_games, refused, refused))
            }.joinToString("\n")
            Toast.makeText(context, said, Toast.LENGTH_LONG).show()
        }
    }

    SettingsSection(stringResource(R.string.car_apps_games), footer = stringResource(R.string.settings_games_footer)) {
        SettingsRow(
            stringResource(R.string.games_free_games),
            Modifier.clickable { context.startActivity(Intent(context, GamesCatalogActivity::class.java)) },
            subtitle = pluralStringResource(R.plurals.settings_games_catalog_detail, catalogSize, catalogSize),
            icon = ImageVector.vectorResource(R.drawable.sym_sports_esports),
            trailing = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
        )
        SettingsDivider()
        SettingsRow(
            stringResource(R.string.settings_games_add_files),
            // Game files have no type Android knows: every file, each checked by the emulator.
            Modifier.clickable { runCatching { pick.launch(arrayOf("*/*")) } },
            subtitle = stringResource(R.string.settings_games_add_files_detail),
            icon = Icons.Filled.Add,
        )
        SettingsDivider()
        SettingsRow(
            stringResource(R.string.settings_games_parked_only),
            Modifier.toggleable(parkedOnly, role = Role.Switch) { on ->
                if (on) Games.setParkedOnly(true) else warning = true
            },
            subtitle = stringResource(if (parkedOnly) R.string.settings_games_parked_only_on else R.string.settings_games_parked_only_off),
            icon = if (parkedOnly) Icons.Filled.PlayArrow else Icons.Filled.Warning,
            tint = if (parkedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            trailing = { Switch(checked = parkedOnly, onCheckedChange = null) },
        )
    }

    SettingsSection(stringResource(R.string.settings_games_yours)) {
        if (games.isEmpty()) {
            SettingsRow(stringResource(R.string.settings_games_none), subtitle = stringResource(R.string.settings_games_none_detail))
        }
        games.forEachIndexed { i, game ->
            if (i > 0) SettingsDivider()
            SettingsRow(
                game.title,
                Modifier.clickable { chosen = game },
                subtitle = listOf(game.platform, game.developer, game.license).filter { it.isNotBlank() }.joinToString(" · "),
                trailing = { GameThumb(covers[game.id]) },
            )
        }
    }

    chosen?.let { game ->
        GameActionsDialog(game, onDismiss = { chosen = null })
    }

    if (warning) {
        AlertDialog(
            onDismissRequest = { warning = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.settings_games_warning_title)) },
            text = { Text(stringResource(R.string.settings_games_warning_text)) },
            confirmButton = {
                TextButton(onClick = {
                    Games.setParkedOnly(false)
                    warning = false
                }) { Text(stringResource(R.string.settings_cinema_warning_off), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                Button(onClick = { warning = false }) { Text(stringResource(R.string.settings_cinema_warning_keep)) }
            },
        )
    }
}

/** A game's picture, small, at the end of its row. */
@Composable
internal fun GameThumb(cover: android.graphics.Bitmap?) {
    Box(
        Modifier.size(width = 64.dp, height = 56.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            val image = remember(cover) { cover.asImageBitmap() }
            Image(image, null, Modifier.size(width = 64.dp, height = 56.dp), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
        } else {
            Icon(ImageVector.vectorResource(R.drawable.sym_sports_esports), null, tint = Color.White.copy(alpha = 0.7f))
        }
    }
}

/** What to do with a game: play it here or on the car's screen, start it over, take it off the phone. */
@Composable
private fun GameActionsDialog(game: InstalledGame, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf<Int?>(null) }
    val asking = confirm
    if (asking != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(game.title) },
            text = {
                Text(stringResource(if (asking == FORGET) R.string.settings_games_forget_text else R.string.settings_games_remove_text))
            },
            confirmButton = {
                TextButton(onClick = {
                    if (asking == FORGET) GameLibrary.forgetProgress(context, game) else GameLibrary.remove(context, game)
                    onDismiss()
                }) {
                    Text(
                        stringResource(if (asking == FORGET) R.string.settings_games_forget else R.string.common_remove),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(game.title) },
        text = {
            androidx.compose.foundation.layout.Column {
                TextButton(onClick = {
                    GameActivity.open(context, game.id)
                    onDismiss()
                }) { Text(stringResource(R.string.settings_games_play_here)) }
                if (GamesAsks.carUp) {
                    TextButton(onClick = {
                        if (GamesAsks.ask(game.id)) {
                            // The phone in the hand becomes the controller: its keys alone, big.
                            GameActivity.openControllerHere(context, game.id)
                        }
                        onDismiss()
                    }) { Text(stringResource(R.string.settings_games_play_on_car)) }
                }
                TextButton(onClick = { confirm = FORGET }) { Text(stringResource(R.string.settings_games_forget)) }
                TextButton(onClick = { confirm = REMOVE }) {
                    Text(stringResource(R.string.common_remove), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}

private const val FORGET = 1
private const val REMOVE = 2
