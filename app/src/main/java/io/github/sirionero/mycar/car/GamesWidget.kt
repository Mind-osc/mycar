package io.github.sirionero.mycar.car

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import io.github.sirionero.mycar.audio.CarAudio
import io.github.sirionero.mycar.car.design.GlassTile
import io.github.sirionero.mycar.car.design.MyCarPalette
import io.github.sirionero.mycar.car.design.MyCarRadius
import io.github.sirionero.mycar.car.design.MyCarSpace
import io.github.sirionero.mycar.car.design.raisedPanel
import io.github.sirionero.mycar.games.GameLibrary
import io.github.sirionero.mycar.games.GameScreen
import io.github.sirionero.mycar.games.GameSession
import io.github.sirionero.mycar.games.Games
import io.github.sirionero.mycar.games.InstalledGame
import io.github.sirionero.mycar.games.RunningGame

/*
 * Games on the Home screen, without opening Games: in a part of a page (PageContent.GAMES) or, as a
 * choice in "Beside the map", next to the map while the music goes on over it in the mini player. The
 * game playing, or the one played last, under a slim bar: its name (a tap picks another), its sound,
 * "Control on phone", full screen. It plays only while its place is in view and settled: out of view
 * it waits as its picture, paused.
 */

/**
 * Games in a part of a page or beside the map ([raised] false: the panel round it is there). [runs]
 * while its place is the one in view and settled; [onClose] for the X beside the map.
 */
@Composable
internal fun GamesPart(runs: Boolean, onHold: () -> Unit, modifier: Modifier, raised: Boolean = true, onClose: (() -> Unit)? = null) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GameLibrary.init(context) }
    val games by GameLibrary.games.collectAsState()
    val covers by GameLibrary.covers.collectAsState()
    val current by GameSession.current.collectAsState()
    // The game playing, or the one played last (the library has it first).
    val game = current?.game?.takeIf { g -> games.any { it.id == g.id } } ?: games.firstOrNull()
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(runs) { if (!runs) picking = false }
    val running = current?.takeIf { it.game.id == game?.id && it.problem == null }
    Column(
        modifier
            .then(if (raised) Modifier.raisedPanel() else Modifier)
            .background(Color.Black),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            GamesPartBar(game, running.takeIf { runs }, maxWidth, onPick = { picking = !picking }, onHold = onHold, onClose = onClose)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Keys round the picture only where they're big enough to play with: elsewhere the phone is the controller.
            val keysFit = maxWidth >= KEYS_MIN_WIDTH && maxHeight >= KEYS_MIN_HEIGHT
            when {
                game == null -> NoGamesYet()
                running != null && runs -> GameHere(running, keysFit)
                else -> GameWaiting(game, covers[game.id], runs) {
                    val opened = GameSession.open(context, game)
                    MyCarLog.i("games: ${game.id} from the Home screen")
                    opened.resume()
                }
            }
            if (picking && runs) GamePicker(games, covers, game?.id, onClose = { picking = false }) { picked ->
                picking = false
                GameSession.open(context, picked).resume()
            }
        }
    }
}

/** The bar over the game: its name with the way to pick another, its sound, "Control on phone", full screen, Close. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GamesPartBar(game: InstalledGame?, running: RunningGame?, width: Dp, onPick: () -> Unit, onHold: () -> Unit, onClose: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val navigator = LocalCarNavigator.current
    Surface(
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .height(CHROME_BAR)
            .combinedClickable(onClick = {}, onLongClick = onHold),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (game != null) Modifier.combinedClickable(onClick = onPick, onLongClick = onHold) else Modifier)
                    .padding(start = MyCarSpace.M),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MyCarSpace.XS),
            ) {
                Icon(painterResource(R.drawable.sym_sports_esports), null, Modifier.size(20.dp), tint = MyCarPalette.Teal)
                // Narrow (beside the map): the keys keep their words; the game's name, which would be
                // cut to "…" there, is in the list the arrow opens.
                if (width >= TITLE_WIDTH || running == null) {
                    Text(
                        game?.title ?: stringResource(R.string.car_apps_games),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (game != null) Icon(painterResource(R.drawable.sym_expand_more), stringResource(R.string.games_pick), Modifier.size(20.dp))
            }
            if (running != null) {
                GameSoundKey(running, size = CHROME_BAR)
                PhoneKeysPill(running, compact = width < COMPACT_PILL_WIDTH)
                if (width >= PAUSE_KEY_WIDTH) {
                    val paused = running.hold != RunningGame.Hold.NONE
                    BarIcon(
                        if (paused) R.drawable.sym_play_arrow else R.drawable.sym_pause,
                        stringResource(if (paused) R.string.games_continue else R.string.games_pause),
                    ) { running.toggle() }
                }
            }
            // Full screen: Games, on this game.
            BarIcon(R.drawable.sym_open_in_full, stringResource(R.string.games_full_screen)) {
                if (game != null) GamesAsks.show(game.id) else navigator.open(BuiltInApps.Games.id)
            }
            if (onClose != null) {
                Box(Modifier.fillMaxHeight().width(CHROME_BAR).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, stringResource(R.string.common_close), Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun BarIcon(icon: Int, label: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxHeight().width(CHROME_BAR).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, Modifier.size(22.dp))
    }
}

/**
 * The game playing here: it shows on the car (one more place of the car's screen), its sound reaching
 * the car as a film's does, covered while the car moves with "Games only when parked" on.
 */
@Composable
private fun GameHere(running: RunningGame, keysFit: Boolean) {
    val parkedOnly by Games.parkedOnly.collectAsState()
    val allowed = !parkedOnly || rememberVideoAllowed()
    LaunchedEffect(running) { CarAudio.askAgainOnce(); CarAudio.captureNow() }
    DisposableEffect(running) {
        running.attach(GameScreen.CAR, allowed)
        onDispose { running.detach(GameScreen.CAR) }
    }
    LaunchedEffect(running, allowed) { running.allow(GameScreen.CAR, allowed) }
    GameStage(running, allowed, Modifier.fillMaxSize(), keysFit = keysFit, part = true)
}

/** The game not playing here: its picture and a big Play (out of view, the picture alone). */
@Composable
private fun GameWaiting(game: InstalledGame, cover: Bitmap?, runs: Boolean, onPlay: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .then(if (runs) Modifier.clickable(onClick = onPlay) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            val image = remember(cover) { cover.asImageBitmap() }
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None, alpha = 0.55f)
        } else {
            GlassTile(if (game.advance) MyCarPalette.Indigo else MyCarPalette.Teal, R.drawable.sym_sports_esports, 72.dp)
        }
        if (runs) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MyCarSpace.S)) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.sym_play_arrow), stringResource(R.string.games_play), Modifier.size(44.dp), tint = Color.Black)
                }
                Text(
                    game.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = MyCarSpace.L),
                )
            }
        }
    }
}

/** No game on the phone yet: the free ones are a tap away. */
@Composable
private fun NoGamesYet() {
    Column(
        Modifier.fillMaxSize().padding(MyCarSpace.L),
        verticalArrangement = Arrangement.spacedBy(MyCarSpace.M, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.games_part_empty),
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
        )
        FreeGamesKey()
    }
}

/** "Free games": Games full screen, on its catalog. */
@Composable
private fun FreeGamesKey() {
    Row(
        Modifier
            .clip(RoundedCornerShape(MyCarRadius.Button))
            .background(MyCarPalette.Positive.copy(alpha = 0.22f))
            .clickable { GamesAsks.showCatalog() }
            .heightIn(min = 48.dp)
            .padding(horizontal = MyCarSpace.L),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyCarSpace.S),
    ) {
        Icon(painterResource(R.drawable.sym_add), null, Modifier.size(20.dp), tint = MyCarPalette.Positive)
        Text(stringResource(R.string.games_free_games), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** The games on the phone, over the part: one tapped plays here; the free ones open Games. */
@Composable
private fun GamePicker(games: List<InstalledGame>, covers: Map<String, Bitmap>, shown: String?, onClose: () -> Unit, onPick: (InstalledGame) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .clickable(onClick = onClose),
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(MyCarSpace.S)) {
            items(games, key = { it.id }) { game ->
                val on = game.id == shown
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MyCarRadius.Small))
                        .background(if (on) MyCarPalette.Accent.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { onPick(game) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = MyCarSpace.S),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MyCarSpace.M),
                ) {
                    Box(Modifier.size(56.dp, 42.dp).clip(RoundedCornerShape(6.dp)).background(Color.DarkGray), contentAlignment = Alignment.Center) {
                        val cover = covers[game.id]
                        if (cover != null) {
                            val image = remember(cover) { cover.asImageBitmap() }
                            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
                        } else {
                            Icon(painterResource(R.drawable.sym_sports_esports), null, Modifier.size(22.dp), tint = Color.White.copy(alpha = 0.7f))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(game.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(game.platform, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                }
            }
            item(key = "free") {
                Box(Modifier.fillMaxWidth().padding(MyCarSpace.S), contentAlignment = Alignment.Center) { FreeGamesKey() }
            }
        }
    }
}

/** Below these the part shows the picture alone, and "Control on phone" is the way to play. */
private val KEYS_MIN_WIDTH = 280.dp
private val KEYS_MIN_HEIGHT = 200.dp
/** Narrower bars keep the pill's phone and lose its words. */
private val COMPACT_PILL_WIDTH = 300.dp
/** Wider bars have room for Pause too (leaving the page pauses the game anyway). */
private val PAUSE_KEY_WIDTH = 440.dp
/** The game's name in the bar from this width: under it, the icon and the arrow only. */
private val TITLE_WIDTH = 440.dp
