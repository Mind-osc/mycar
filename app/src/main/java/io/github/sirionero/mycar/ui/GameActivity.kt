package io.github.sirionero.mycar.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.app.ActivityOptions
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.sirionero.mycar.AppLanguage
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.Words
import io.github.sirionero.mycar.car.GamesAsks
import io.github.sirionero.mycar.games.CatalogGame
import io.github.sirionero.mycar.games.GameCatalog
import io.github.sirionero.mycar.games.GameLibrary
import io.github.sirionero.mycar.games.GameScreen
import io.github.sirionero.mycar.games.GameSession
import io.github.sirionero.mycar.games.GameShots
import io.github.sirionero.mycar.games.GameSurface
import io.github.sirionero.mycar.games.HardKeys
import io.github.sirionero.mycar.games.KeySource
import io.github.sirionero.mycar.games.RunningGame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A game on the phone: its picture and keys, upright or sideways, for a passenger (on the phone a
 * game always plays) - or, as "Control on phone", the controller of the game on the car's screen:
 * its keys alone, big, the phone held sideways, over the lock screen when the car asked for it. A
 * key switches between the two. A gamepad or keyboard on the phone plays it too.
 */
class GameActivity : ComponentActivity() {

    private var running: RunningGame? = null
    private val keys = HardKeys(KeySource.GAMEPAD) { running }
    /** Keys only, for the game on the car's screen; else the game here, picture and keys. */
    private var controller by mutableStateOf(false)
    private var started = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GameLibrary.init(this)
        val game = intent.getStringExtra(EXTRA_GAME)?.let(GameLibrary::find)
        if (game == null) {
            finish()
            return
        }
        // Asked from the car's screen: up over the lock screen, the screen lit - a game's keys, nothing more.
        if (intent.getBooleanExtra(EXTRA_FROM_CAR, false)) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        // The screen stays on while a game is up; the system's bars only on a swipe.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val playing = GameSession.open(this, game).also { running = it }
        setMode(savedInstanceState?.getBoolean(STATE_CONTROLLER) ?: intent.getBooleanExtra(EXTRA_CONTROLLER, false))
        setContent {
            MyCarTheme {
                if (controller) {
                    PhoneController(playing, onClose = ::finish, onPlayHere = { setMode(false) })
                } else {
                    PhoneGame(playing, onClose = ::finish, onController = { setMode(true) })
                }
            }
        }
        MyCarLog.i("games: ${game.id} on the phone's screen${if (controller) " as the controller" else ""}")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val id = intent.getStringExtra(EXTRA_GAME)
        if (id != null && id != running?.game?.id) {
            // Another game: this screen starts again on it.
            setIntent(intent)
            recreate()
            return
        }
        if (intent.getBooleanExtra(EXTRA_FROM_CAR, false)) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        if (intent.getBooleanExtra(EXTRA_CONTROLLER, false)) setMode(true)
    }

    /** Controller or game here, as the phone's place in the session: while started, the old one is left first. */
    private fun setMode(keysOnly: Boolean) {
        if (started && keysOnly != controller) leave()
        controller = keysOnly
        // Sideways like a gamepad; the game here as the phone is held.
        requestedOrientation = if (keysOnly) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        if (started) join()
    }

    /** The controller doesn't show the game: the car's screen says whether it may play (the car moving). */
    private fun join() {
        val game = running ?: return
        if (controller) game.controller(true) else game.attach(GameScreen.PHONE, true)
    }

    private fun leave() {
        val game = running ?: return
        keys.release()
        if (controller) game.controller(false) else game.detach(GameScreen.PHONE)
    }

    override fun onStart() {
        super.onStart()
        started = true
        join()
    }

    override fun onStop() {
        leave()
        started = false
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_CONTROLLER, controller)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Back always leaves; the rest a game's key if it is one.
        if (event.keyCode != KeyEvent.KEYCODE_BACK && keys.onKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (keys.onMotion(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    companion object {
        private const val EXTRA_GAME = "game"
        private const val EXTRA_CONTROLLER = "controller"
        private const val EXTRA_FROM_CAR = "from_car"
        private const val STATE_CONTROLLER = "controller"

        fun open(context: Context, id: String) {
            context.startActivity(
                Intent(context, GameActivity::class.java)
                    .putExtra(EXTRA_GAME, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK.takeIf { context !is android.app.Activity } ?: 0),
            )
        }

        /** The phone as the controller of game [id] on the car's screen, from the phone. */
        fun openControllerHere(context: Context, id: String) {
            context.startActivity(
                Intent(context, GameActivity::class.java)
                    .putExtra(EXTRA_GAME, id)
                    .putExtra(EXTRA_CONTROLLER, true)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK.takeIf { context !is android.app.Activity } ?: 0),
            )
        }

        /**
         * The phone as the controller of game [id], asked on the car's screen ("Control on phone"):
         * opened on the phone's own screen, over the lock screen.
         */
        fun openController(context: Context, id: String) {
            val intent = Intent(context, GameActivity::class.java)
                .putExtra(EXTRA_GAME, id)
                .putExtra(EXTRA_CONTROLLER, true)
                .putExtra(EXTRA_FROM_CAR, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY)
            runCatching { context.applicationContext.startActivity(intent, options.toBundle()) }
                .onFailure { MyCarLog.w("games: could not open the controller on the phone: ${it.message}") }
        }
    }
}

@Composable
private fun PhoneGame(running: RunningGame, onClose: () -> Unit, onController: () -> Unit) {
    // Opened with a tap: it plays (from where it was left).
    LaunchedEffect(running) { running.resume() }
    var restartAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(restartAt) {
        if (restartAt != 0L) {
            delay(SECOND_TAP_MS)
            restartAt = 0L
        }
    }
    val hold = running.hold
    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = Color.White)
            }
            Text(
                running.game.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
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
                IconButton(onClick = {
                    if (restartAt != 0L) {
                        restartAt = 0L
                        running.reset()
                        running.resume()
                    } else {
                        restartAt = System.nanoTime()
                    }
                }) {
                    Icon(
                        Icons.Filled.Refresh,
                        stringResource(if (restartAt != 0L) R.string.games_restart_confirm else R.string.games_restart),
                        tint = if (restartAt != 0L) MaterialTheme.colorScheme.error else Color.White,
                    )
                }
            }
        }
        // On the car's screen too: the phone can be its controller instead, keys alone and big.
        if (running.onCar && running.problem == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.games_also_on_car),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ControllerPill(stringResource(R.string.games_phone_keys), onController)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            GameSurface(
                running, GameScreen.PHONE, KeySource.PHONE_TOUCH, Modifier.fillMaxSize(),
                haptics = true,
                onTapAway = { if (running.hold != RunningGame.Hold.NONE) running.resume() },
            )
            if (restartAt != 0L) {
                Text(
                    stringResource(R.string.games_restart_confirm),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            val problem = running.problem
            if (problem != null || hold != RunningGame.Hold.NONE) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { running.resume() },
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (problem != null) stringResource(R.string.games_open_failed, problem) else stringResource(R.string.games_paused),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    if (problem == null) {
                        Text(
                            stringResource(
                                if (hold == RunningGame.Hold.BUSY || hold == RunningGame.Hold.CALL) R.string.games_sound_busy else R.string.games_tap_to_continue,
                            ),
                            color = Color.White.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The free games of Homebrew Hub on the phone: what each is, who made it and its licence, a link to
 * its page; one downloads with a tap, and plays here or on the car's screen once it's on the phone.
 */
class GamesCatalogActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GameLibrary.init(this)
        setContent {
            MyCarTheme {
                CatalogScreen(onBack = ::finish)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog = remember { GameCatalog.games(context) }
    val installed by GameLibrary.games.collectAsState()
    val downloads by GameLibrary.downloads.collectAsState()
    val shots by GameShots.shots.collectAsState()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.games_free_games)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.games_catalog_credit), style = MaterialTheme.typography.bodyMedium)
                    failed?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            items(catalog, key = { it.id }) { game ->
                val shot = game.screenshotUrls.firstOrNull()
                LaunchedEffect(shot) { shot?.let { GameShots.want(context, it) } }
                val have = installed.firstOrNull { it.id == game.id }
                CatalogRow(
                    game,
                    cover = shot?.let { shots[it] },
                    have = have != null,
                    progress = downloads[game.id],
                    expanded = open == game.id,
                    onExpand = { open = if (open == game.id) null else game.id },
                    onGet = {
                        failed = null
                        scope.launch {
                            val added = GameLibrary.install(context, game)
                            if (added !is GameLibrary.Added.Done && added !is GameLibrary.Added.Already) {
                                failed = Words.get(R.string.games_download_failed, game.title)
                            }
                        }
                    },
                    onPlay = { GameActivity.open(context, game.id) },
                    onCar = { if (GamesAsks.ask(game.id)) GameActivity.openControllerHere(context, game.id) },
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CatalogRow(
    game: CatalogGame,
    cover: android.graphics.Bitmap?,
    have: Boolean,
    progress: Float?,
    expanded: Boolean,
    onExpand: () -> Unit,
    onGet: () -> Unit,
    onPlay: () -> Unit,
    onCar: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(width = 80.dp, height = 72.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    val image = remember(cover) { cover.asImageBitmap() }
                    Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
                } else {
                    Icon(ImageVector.vectorResource(R.drawable.sym_sports_esports), null, tint = Color.White.copy(alpha = 0.7f))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(game.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(game.platform, game.developer).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.games_licence, game.license),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                progress != null -> if (progress < 0f) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                } else {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.width(56.dp))
                }
                have -> Button(onClick = onPlay) { Text(stringResource(R.string.games_play)) }
                else -> OutlinedButton(onClick = onGet) { Text(stringResource(R.string.games_get)) }
            }
        }
        if (expanded) {
            if (game.description.isNotBlank()) {
                Text(game.description, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                stringResource(R.string.games_size, android.text.format.Formatter.formatShortFileSize(context, game.size)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { openLink(context, game.pageUrl) }) { Text("Homebrew Hub") }
                (game.repository ?: game.website)?.let { link ->
                    TextButton(onClick = { openLink(context, link) }) { Text(stringResource(R.string.games_project_page)) }
                }
                if (have && GamesAsks.carUp) {
                    TextButton(onClick = onCar) { Text(stringResource(R.string.settings_games_play_on_car)) }
                }
            }
        }
    }
}

private fun openLink(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private const val SECOND_TAP_MS = 3_000L
