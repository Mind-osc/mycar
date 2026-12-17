package io.github.sirionero.mycar.car

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words
import io.github.sirionero.mycar.audio.CarAudio
import io.github.sirionero.mycar.car.design.GlassTile
import io.github.sirionero.mycar.car.design.MyCarPalette
import io.github.sirionero.mycar.car.design.MyCarRadius
import io.github.sirionero.mycar.car.design.MyCarSpace
import io.github.sirionero.mycar.games.CatalogGame
import io.github.sirionero.mycar.games.GameCatalog
import io.github.sirionero.mycar.games.GameLibrary
import io.github.sirionero.mycar.games.GameScreen
import io.github.sirionero.mycar.games.GameSession
import io.github.sirionero.mycar.games.GameShots
import io.github.sirionero.mycar.games.Games
import io.github.sirionero.mycar.games.HardKeys
import io.github.sirionero.mycar.games.InstalledGame
import io.github.sirionero.mycar.games.KeySource
import io.github.sirionero.mycar.games.RunningGame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Games, myCar's game console: Game Boy, Game Boy Color and Game Boy Advance games, run by mGBA
 * inside myCar. The games on the phone as tiles, the one playing first; free games from Homebrew
 * Hub to download; one opens with its keys around the picture, played with the car's touch screen
 * and, at the same time, with the phone (GameActivity) or a gamepad on it. Like Cinema's video, with
 * "Games only when parked" on (the default) the picture is covered and the game paused while the
 * car moves.
 */

/** Games full screen, from the app grid: the library, the catalog, or the game playing. */
@Composable
internal fun GamesScreen() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GameLibrary.init(context) }
    val games by GameLibrary.games.collectAsState()
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    var catalog by rememberSaveable { mutableStateOf(false) }
    // A game the phone asked the car to show (GamesAsks), over whatever Games showed.
    val asked by GamesAsks.asked.collectAsState()
    LaunchedEffect(asked) {
        val id = asked ?: return@LaunchedEffect
        GamesAsks.taken(id)
        if (GameLibrary.find(id) != null) {
            catalog = false
            playing = id
        }
    }
    // The free games, asked for from the Home screen's games.
    val askedCatalog by GamesAsks.catalog.collectAsState()
    LaunchedEffect(askedCatalog) {
        if (askedCatalog) {
            GamesAsks.catalogTaken()
            playing = null
            catalog = true
        }
    }
    val game = playing?.let { id -> games.firstOrNull { it.id == id } }
    when {
        game != null -> androidx.compose.runtime.key(game.id) { GamePlay(game, onClose = { playing = null }) }
        catalog -> GamesCatalog(onClose = { catalog = false }, onPlay = {
            catalog = false
            playing = it
        })
        else -> GamesHome(games, onPlay = { playing = it.id }, onCatalog = { catalog = true })
    }
}

@Composable
private fun GamesHome(games: List<InstalledGame>, onPlay: (InstalledGame) -> Unit, onCatalog: () -> Unit) {
    val covers by GameLibrary.covers.collectAsState()
    val current by GameSession.current.collectAsState()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.car_apps_games), Modifier.padding(horizontal = MyCarSpace.L, vertical = MyCarSpace.S))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(TileWidth),
            contentPadding = PaddingValues(MyCarSpace.L),
            horizontalArrangement = Arrangement.spacedBy(MyCarSpace.L),
            verticalArrangement = Arrangement.spacedBy(MyCarSpace.L),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(games, key = { it.id }) { game ->
                val now = current?.game?.id == game.id
                GameTile(
                    title = game.title,
                    detail = if (now) stringResource(R.string.games_playing_now) else game.platform,
                    cover = covers[game.id],
                    color = if (game.advance) MyCarPalette.Indigo else MyCarPalette.Teal,
                ) { onPlay(game) }
            }
            item(key = "catalog") {
                Column(
                    Modifier
                        .clip(RoundedCornerShape(MyCarRadius.Card))
                        .clickable(onClick = onCatalog)
                        .padding(MyCarSpace.S),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MyCarSpace.S),
                ) {
                    Box(Modifier.size(TileWidth - MyCarSpace.L, CoverHeight), contentAlignment = Alignment.Center) {
                        GlassTile(MyCarPalette.Positive, R.drawable.sym_add, IconSize)
                    }
                    Text(stringResource(R.string.games_free_games), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (games.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.games_empty),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(MyCarSpace.XL),
                )
            }
        }
    }
}

/** A game's tile: its picture (a screenshot) or a glyph on its colour, its name, a line under it. */
@Composable
private fun GameTile(
    title: String,
    detail: String,
    cover: Bitmap?,
    color: Color,
    progress: Float? = null,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(MyCarRadius.Card))
            .clickable(onClick = onClick)
            .padding(MyCarSpace.S),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MyCarSpace.XS),
    ) {
        Box(
            Modifier
                .size(TileWidth - MyCarSpace.L, CoverHeight)
                .clip(RoundedCornerShape(MyCarRadius.Card))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                val image = remember(cover) { cover.asImageBitmap() }
                Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
            } else {
                GlassTile(color, R.drawable.sym_sports_esports, IconSize)
            }
            if (progress != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    if (progress < 0f) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(40.dp))
                    } else {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth(0.7f),
                        )
                    }
                }
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(TileWidth - MyCarSpace.L))
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(TileWidth - MyCarSpace.L),
        )
    }
}

/**
 * The free games of Homebrew Hub, by name: one downloads with a tap (from the commit the catalog
 * names, checked against its fingerprint) and opens once it's here. Each says who made it and its
 * licence, as its makers ask.
 */
@Composable
private fun GamesCatalog(onClose: () -> Unit, onPlay: (String) -> Unit) {
    val context = LocalContext.current
    val navigator = LocalCarNavigator.current
    val scope = rememberCoroutineScope()
    val catalog = remember { GameCatalog.games(context) }
    val installed by GameLibrary.games.collectAsState()
    val downloads by GameLibrary.downloads.collectAsState()
    val shots by GameShots.shots.collectAsState()
    var failed by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        navigator.backInterceptor = {
            onClose()
            true
        }
        onDispose { navigator.backInterceptor = null }
    }
    LaunchedEffect(failed) {
        if (failed != null) {
            delay(ERROR_MS)
            failed = null
        }
    }
    Column(Modifier.fillMaxSize()) {
        GamesBar(stringResource(R.string.games_free_games), onBack = onClose, onClose = onClose)
        failed?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = MyCarSpace.L, vertical = MyCarSpace.XS),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(TileWidth),
            contentPadding = PaddingValues(MyCarSpace.L),
            horizontalArrangement = Arrangement.spacedBy(MyCarSpace.L),
            verticalArrangement = Arrangement.spacedBy(MyCarSpace.L),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.games_catalog_credit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(catalog, key = { it.id }) { game ->
                val shot = game.screenshotUrls.firstOrNull()
                LaunchedEffect(shot) { shot?.let { GameShots.want(context, it) } }
                val have = installed.any { it.id == game.id }
                GameTile(
                    title = game.title,
                    detail = listOf(game.developer, game.license).filter { it.isNotBlank() }.joinToString(" · "),
                    cover = shot?.let { shots[it] },
                    color = if (game.platform == "GBA") MyCarPalette.Indigo else MyCarPalette.Teal,
                    progress = downloads[game.id],
                ) {
                    when {
                        have -> onPlay(game.id)
                        downloads.containsKey(game.id) -> Unit
                        else -> scope.launch {
                            when (val added = GameLibrary.install(context, game)) {
                                is GameLibrary.Added.Done -> onPlay(added.game.id)
                                is GameLibrary.Added.Already -> onPlay(added.game.id)
                                else -> failed = Words.get(R.string.games_download_failed, game.title)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The slim bar over a game or the catalog: back, its name, the game's own keys, Close. */
@Composable
private fun GamesBar(title: String, onBack: () -> Unit, onClose: () -> Unit, actions: @Composable () -> Unit = {}) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().height(CHROME_BAR),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarKey(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), onBack)
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
            BarKey(Icons.Filled.Close, stringResource(R.string.common_close), onClose)
        }
    }
}

@Composable
private fun BarKey(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxHeight().width(CHROME_BAR + MyCarSpace.S).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(22.dp))
    }
}

/**
 * A game on the car's screen: its keys around the picture, the car's knob and arrows as the
 * console's, pause, restart (a second tap) and Close in the bar. It pauses when it leaves the
 * screen, while the car moves (with the setting on), for a call; a tap goes on.
 */
@Composable
private fun GamePlay(game: InstalledGame, onClose: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalCarNavigator.current
    val running = remember(game.id) { GameSession.open(context, game) }
    val parkedOnly by Games.parkedOnly.collectAsState()
    val allowed = !parkedOnly || rememberVideoAllowed()
    // Its sound has to reach the car, as a film's does: a "no" earlier in the drive is asked once more.
    LaunchedEffect(Unit) { CarAudio.askAgainOnce(); CarAudio.captureNow() }
    DisposableEffect(running) {
        running.attach(GameScreen.CAR, allowed)
        onDispose { running.detach(GameScreen.CAR) }
    }
    LaunchedEffect(running, allowed) {
        running.allow(GameScreen.CAR, allowed)
    }
    // Opened with a tap: it plays (from where it was left).
    LaunchedEffect(running) { if (allowed) running.resume() }
    DisposableEffect(Unit) {
        navigator.backInterceptor = {
            onClose()
            true
        }
        onDispose { navigator.backInterceptor = null }
    }
    LaunchedEffect(running) { MyCarLog.i("games: ${game.id} on the car's screen") }
    val keys = remember(running) { HardKeys(KeySource.CAR_KEYS) { running } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    DisposableEffect(keys) { onDispose { keys.release() } }
    var restartAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(restartAt) {
        if (restartAt != 0L) {
            delay(SECOND_TAP_MS)
            restartAt = 0L
        }
    }
    val hold = running.hold
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        GamesBar(game.title, onBack = onClose, onClose = onClose) {
            if (running.problem == null) {
                GameSoundKey(running, size = CHROME_BAR)
                PhoneKeysPill(running)
            }
            if (allowed && running.problem == null) {
                val paused = hold != RunningGame.Hold.NONE
                BarKey(
                    ImageVector.vectorResource(if (paused) R.drawable.sym_play_arrow else R.drawable.sym_pause),
                    stringResource(if (paused) R.string.games_continue else R.string.games_pause),
                ) { running.toggle() }
                BarKey(
                    Icons.Filled.Refresh,
                    stringResource(if (restartAt != 0L) R.string.games_restart_confirm else R.string.games_restart),
                ) {
                    if (restartAt != 0L) {
                        restartAt = 0L
                        running.reset()
                        running.resume()
                    } else {
                        restartAt = System.nanoTime()
                    }
                }
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRequester(focus)
                .onKeyEvent { keys.onKey(it.nativeKeyEvent) }
                .focusable(),
        ) {
            GameStage(running, allowed, Modifier.fillMaxSize())
            if (restartAt != 0L) {
                Text(
                    stringResource(R.string.games_restart_confirm),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(MyCarSpace.S)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(MyCarRadius.Card))
                        .padding(horizontal = MyCarSpace.L, vertical = MyCarSpace.S),
                )
            }
        }
    }
}

private val TileWidth = 176.dp
private val CoverHeight = 132.dp
private val IconSize = 96.dp
private const val ERROR_MS = 6_000L
private const val SECOND_TAP_MS = 3_000L
