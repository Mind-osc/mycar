package io.github.sirionero.mycar.games

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.car.CinemaNow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicIntegerArray

/** Where a game shows: the car's screen and the phone's. */
enum class GameScreen { CAR, PHONE }

/** Where a key comes from: the keys are added up, so two can play the same game. */
enum class KeySource { CAR_TOUCH, CAR_KEYS, PHONE_TOUCH, GAMEPAD }

/**
 * The game playing now, one at a time, on its own thread: the emulator runs a frame, draws it into
 * one of the [FrameSlots] pictures and hands its sound to an AudioTrack, whose blocking writes keep
 * the console's pace. It runs only while a screen that may show it does ([attach]) and nobody paused
 * it; it pauses for a call, for the car's own source and when no screen shows it, and starts again
 * only with a tap. Music that plays goes on: the game doesn't take the phone's sound from it and
 * keeps quiet over it ([Sound.AUTO]), unless the player turns its sound on. Where it was left is kept
 * at every pause and when it stops, so it goes on from there next time; the cartridge's battery
 * memory is written by the emulator as the game saves.
 */
class RunningGame internal constructor(
    private val context: Context,
    val game: InstalledGame,
    /** The game that played before: its thread finishes writing its files first. */
    previous: RunningGame? = null,
) {
    @Volatile private var after: RunningGame? = previous


    /** Why it isn't playing, besides a tap. */
    enum class Hold { NONE, TAP, CALL, BUSY }

    /** The game's own sound: quiet by itself while other music plays, or on or off as the player chose. */
    enum class Sound { AUTO, ON, OFF }

    private val main = Handler(Looper.getMainLooper())
    private val slots = FrameSlots()
    private val keys = AtomicIntegerArray(KeySource.entries.size)
    private val lock = Object()
    @Volatile private var images: Array<ImageBitmap> = emptyArray()
    /** How many places of each screen show it: in the car a part of a page and Games full screen may overlap. */
    private val screens = IntArray(GameScreen.entries.size)
    private val mayPlay = BooleanArray(GameScreen.entries.size)
    @Volatile private var stopping = false
    @Volatile private var wantState = false
    @Volatile private var wantReset = false
    private var noScreenSince = SystemClock.elapsedRealtime()

    /** A frame drawn: what screens read to draw the newest picture. */
    var frame by mutableIntStateOf(0)
        private set

    var width by mutableIntStateOf(0)
        private set
    var height by mutableIntStateOf(0)
        private set

    /** Paused, and why ([Hold.NONE] while it plays or waits for a screen). */
    var hold by mutableStateOf(Hold.TAP)
        private set

    /** Why the game didn't open; null while it's fine. */
    var problem by mutableStateOf<String?>(null)
        private set

    /** Its sound, by itself quiet while other music plays: the key in its bar turns it on or off. */
    var sound by mutableStateOf(Sound.AUTO)
        private set

    /** Other music plays now ([OtherMusic]): it goes on, and the game keeps quiet over it in [Sound.AUTO]. */
    var musicPlays by mutableStateOf(false)
        private set

    /** Whether the game's sound is heard now. */
    val soundHeard: Boolean
        get() = when (sound) {
            Sound.ON -> true
            Sound.OFF -> false
            Sound.AUTO -> !musicPlays
        }

    /** The phone is the game's controller (its keys only): the car's screen shows the picture alone. */
    var phoneKeys by mutableStateOf(false)
        private set

    /** A screen of the car shows it: for the phone, which then offers to be its controller. */
    var onCar by mutableStateOf(false)
        private set

    /** True while it plays: for the car's audio, which has no media session to ask ([CinemaNow]). */
    @Volatile var playing = false
        private set

    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change -> main.post { onFocus(change) } }
        .build()
    private var hasFocus = false
    @Volatile private var volume = 1f
    /** [soundHeard], for the emulator's thread. */
    @Volatile private var heard = true
    private val watch = object : Runnable {
        override fun run() {
            if (stopping) return
            watchSound()
            main.postDelayed(this, WATCH_MS)
        }
    }
    private val pauseHook = { pause() }
    // A game heard is a player for the car's speakers (CarAudio); a quiet one leaves the radio be.
    private val playingHook = { playing && heard }
    internal val thread = Thread({ run() }, "myCar game").apply { priority = Thread.MAX_PRIORITY - 1 }

    internal fun start() {
        CinemaNow.pause = pauseHook
        CinemaNow.playing = playingHook
        watchSound()
        main.postDelayed(watch, WATCH_MS)
        thread.start()
    }

    /** Turns the game's sound on or off (from its bar): off where it's heard now, else on, over the music too. */
    fun toggleSound() {
        sound = if (soundHeard) Sound.OFF else Sound.ON
        heard = soundHeard
        MyCarLog.i("games: sound ${if (heard) "on" else "off"}")
    }

    /**
     * Main thread, every half second: other music that plays keeps the game quiet; a call pauses it.
     * The call is read from the phone's audio mode, not from the sound's focus, which the game doesn't
     * hold while music plays.
     */
    private fun watchSound() {
        val others = OtherMusic.plays(context)
        if (others != musicPlays) {
            musicPlays = others
            MyCarLog.i(if (others) "games: other music plays - it goes on, the game keeps quiet" else "games: no other music - the game's sound back")
        }
        heard = soundHeard
        if (hold == Hold.NONE && inCall()) {
            MyCarLog.i("games: a call - the game pauses")
            pauseFor(Hold.CALL)
        }
    }

    private fun inCall(): Boolean = when (audio.mode) {
        AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE, AudioManager.MODE_CALL_SCREENING -> true
        else -> false
    }

    /** The phone is ([on]) or isn't any more the controller of the game on the car's screen. Main thread. */
    fun controller(on: Boolean) {
        if (phoneKeys == on) return
        phoneKeys = on
        if (!on) keys.set(KeySource.PHONE_TOUCH.ordinal, 0)
        MyCarLog.i(if (on) "games: the phone is the controller" else "games: the phone isn't the controller any more")
    }

    /** The newest picture for [screen], or null before the first frame. */
    fun picture(screen: GameScreen): ImageBitmap? {
        val slot = slots.show(screen.ordinal)
        return if (slot < 0) null else images.getOrNull(slot)
    }

    fun setKeys(source: KeySource, mask: Int) {
        keys.set(source.ordinal, mask)
    }

    private fun allKeys(): Int {
        var all = 0
        for (i in 0 until keys.length()) all = all or keys.get(i)
        // Both directions of an axis at once (two players, or a thumb between two arrows): neither.
        if (all and GameKeys.LEFT != 0 && all and GameKeys.RIGHT != 0) all = all and (GameKeys.LEFT or GameKeys.RIGHT).inv()
        if (all and GameKeys.UP != 0 && all and GameKeys.DOWN != 0) all = all and (GameKeys.UP or GameKeys.DOWN).inv()
        return all
    }

    /** [screen] shows the game; [allowed] false while it covers it (the car moving). Main thread. */
    fun attach(screen: GameScreen, allowed: Boolean) {
        synchronized(lock) {
            screens[screen.ordinal]++
            mayPlay[screen.ordinal] = allowed
            if (!canShow()) holdLocked(Hold.TAP)
            lock.notifyAll()
        }
        if (screen == GameScreen.CAR) onCar = true
    }

    fun allow(screen: GameScreen, allowed: Boolean) {
        synchronized(lock) {
            if (screens[screen.ordinal] == 0 || mayPlay[screen.ordinal] == allowed) return
            mayPlay[screen.ordinal] = allowed
            if (!canShow()) holdLocked(Hold.TAP)
            lock.notifyAll()
        }
    }

    /** One place of [screen] doesn't show the game any more. Main thread. */
    fun detach(screen: GameScreen) {
        synchronized(lock) {
            if (screens[screen.ordinal] == 0) return
            // Another place of the same screen still shows it (a part of a page and Games full screen, one after the other).
            if (--screens[screen.ordinal] > 0) return
            mayPlay[screen.ordinal] = false
            slots.leave(screen.ordinal)
            if (!canShow()) holdLocked(Hold.TAP)
            if (screens.all { it == 0 }) noScreenSince = SystemClock.elapsedRealtime()
            releaseKeysFor(screen)
            lock.notifyAll()
        }
        if (screen == GameScreen.CAR) onCar = false
    }

    private fun releaseKeysFor(screen: GameScreen) {
        when (screen) {
            GameScreen.CAR -> {
                keys.set(KeySource.CAR_TOUCH.ordinal, 0)
                keys.set(KeySource.CAR_KEYS.ordinal, 0)
            }
            GameScreen.PHONE -> {
                keys.set(KeySource.PHONE_TOUCH.ordinal, 0)
                keys.set(KeySource.GAMEPAD.ordinal, 0)
            }
        }
    }

    private fun canShow() = (0 until screens.size).any { screens[it] > 0 && mayPlay[it] }

    /**
     * From a tap: plays, unless a call is on. It takes the phone's sound only when no other music
     * plays: music that plays goes on, and the game keeps quiet over it. Main thread.
     */
    fun resume() {
        if (problem != null || stopping) return
        if (inCall()) {
            MyCarLog.i("games: a call is on - the game waits")
            synchronized(lock) { hold = Hold.CALL }
            return
        }
        watchSound()
        if (!hasFocus && !musicPlays) {
            // Refused (a call starting): it plays all the same, and the call pauses it.
            if (audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) hasFocus = true
        }
        synchronized(lock) {
            hold = Hold.NONE
            lock.notifyAll()
        }
    }

    fun pause() = pauseFor(Hold.TAP)

    fun toggle() = if (hold == Hold.NONE) pause() else resume()

    private fun pauseFor(why: Hold) {
        synchronized(lock) {
            if (hold == Hold.NONE || why == Hold.CALL) holdLocked(why)
            lock.notifyAll()
        }
    }

    private fun holdLocked(why: Hold) {
        if (hold == Hold.NONE) wantState = true
        hold = why
    }

    /** Starts the cartridge over, as its power switch would; its battery memory stays. */
    fun reset() {
        wantReset = true
        synchronized(lock) { lock.notifyAll() }
    }

    internal fun stop() {
        stopping = true
        synchronized(lock) { lock.notifyAll() }
        if (CinemaNow.pause === pauseHook) CinemaNow.pause = null
        if (CinemaNow.playing === playingHook) CinemaNow.playing = null
        main.removeCallbacks(watch)
        main.post {
            if (hasFocus) audio.abandonAudioFocusRequest(focus)
            hasFocus = false
        }
    }

    /** Main thread. */
    private fun onFocus(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Music started over the game: it plays, and the game goes on, quiet while it plays.
                hasFocus = false
                audio.abandonAudioFocusRequest(focus)
                watchSound()
                MyCarLog.i("games: another app took the sound - the game goes on")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseFor(Hold.CALL)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> volume = DUCKED
            AudioManager.AUDIOFOCUS_GAIN -> {
                volume = 1f
                // Back after a call: paused still, until a tap (a game shouldn't go on by itself).
                synchronized(lock) { if (hold == Hold.CALL) hold = Hold.TAP }
            }
        }
    }

    // --- The emulator's thread ---

    private fun run() {
        // The same game opened again at once: its last state and battery memory are written first.
        runCatching { after?.thread?.join(JOIN_MS) }
        // Not kept: each game would hold all the ones before it, pictures and all.
        after = null
        val rom = GameLibrary.romFile(context, game)
        val save = GameLibrary.saveFile(context, game)
        val handle = try {
            GameNative.open(rom.absolutePath, save.absolutePath)
        } catch (e: IOException) {
            MyCarLog.w("games: ${game.id} didn't open - ${e.message}")
            main.post { problem = e.message ?: "?" }
            return
        } catch (e: UnsatisfiedLinkError) {
            MyCarLog.w("games: the emulator isn't in this build - ${e.message}")
            main.post { problem = e.message ?: "?" }
            return
        }
        val size = GameNative.size(handle)
        val w = size ushr 16
        val h = size and 0xFFFF
        val made = Array(slots.count) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        images = Array(made.size) { made[it].asImageBitmap() }
        main.post {
            width = w
            height = h
        }
        val fps = GameNative.fps(handle).takeIf { it in 30.0..120.0 } ?: 59.7275
        val stateFile = GameLibrary.stateFile(context, game)
        resumeFrom(handle, stateFile)
        val track = openTrack()
        val samples = ShortArray(AUDIO_FRAMES * 2)
        val frameNs = (1_000_000_000.0 / fps).toLong()
        var next = System.nanoTime()
        var lastKeep = SystemClock.elapsedRealtime()
        var trackPlaying = false
        MyCarLog.i("games: ${game.id} running (${game.platform}, ${w}x$h, %.2f fps)".format(fps))
        try {
            while (!stopping) {
                if (wantReset) {
                    wantReset = false
                    GameNative.reset(handle)
                }
                val runs = synchronized(lock) {
                    val ok = hold == Hold.NONE && canShow()
                    if (!ok) {
                        // No screen at all for a while: it stops, kept where it was.
                        if (screens.all { it == 0 } && SystemClock.elapsedRealtime() - noScreenSince > NO_SCREEN_STOP_MS) {
                            main.post { GameSession.stopIf(this) }
                        }
                    }
                    ok
                }
                if (!runs) {
                    playing = false
                    if (trackPlaying) {
                        runCatching { track?.pause(); track?.flush() }
                        trackPlaying = false
                    }
                    if (wantState) {
                        wantState = false
                        keepState(handle, stateFile)
                        lastKeep = SystemClock.elapsedRealtime()
                    }
                    synchronized(lock) {
                        if (!stopping && !wantReset && !(hold == Hold.NONE && canShow())) lock.wait(WAIT_MS)
                    }
                    next = System.nanoTime()
                    continue
                }
                playing = true
                if (!trackPlaying && track != null) {
                    runCatching { track.play() }
                    trackPlaying = true
                }
                GameNative.runFrame(handle, allKeys())
                val slot = slots.forDrawing()
                if (GameNative.drawTo(handle, made[slot])) {
                    slots.drawn(slot)
                    frame++
                }
                val got = GameNative.readAudio(handle, samples)
                var paced = false
                if (track != null && got > 0) {
                    runCatching { track.setVolume(if (heard) volume else 0f) }
                    // A blocking write: it returns when the sound before it has played, which is the game's pace.
                    val written = runCatching { track.write(samples, 0, got * 2, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1)
                    paced = written > 0
                }
                if (!paced) {
                    // No sound to wait for: the clock keeps the pace.
                    next += frameNs
                    val wait = next - System.nanoTime()
                    if (wait > 0) Thread.sleep(wait / 1_000_000, (wait % 1_000_000).toInt()) else if (wait < -frameNs * 4) next = System.nanoTime()
                } else {
                    next = System.nanoTime()
                }
                if (SystemClock.elapsedRealtime() - lastKeep > KEEP_EVERY_MS) {
                    keepState(handle, stateFile)
                    lastKeep = SystemClock.elapsedRealtime()
                }
            }
        } catch (e: Exception) {
            MyCarLog.e("games: ${game.id} stopped", e)
        } finally {
            playing = false
            keepState(handle, stateFile)
            GameNative.close(handle)
            runCatching { track?.release() }
            MyCarLog.i("games: ${game.id} closed")
        }
    }

    private fun resumeFrom(handle: Long, file: File) {
        if (file.length() <= 0) return
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return
        if (GameNative.loadState(handle, bytes)) {
            MyCarLog.i("games: ${game.id} goes on where it was left")
        } else {
            // From another version of the emulator, or broken: the game starts from its own saves.
            MyCarLog.w("games: ${game.id}'s kept state didn't load - starting from the cartridge")
            file.delete()
        }
    }

    private fun keepState(handle: Long, file: File) {
        val state = runCatching { GameNative.saveState(handle) }.getOrNull() ?: return
        val temp = File(file.parentFile, file.name + ".part")
        runCatching {
            temp.writeBytes(state)
            if (!temp.renameTo(file)) {
                file.writeBytes(state)
                temp.delete()
            }
        }.onFailure { MyCarLog.w("games: where ${game.id} was left wasn't kept - ${it.javaClass.simpleName}") }
    }

    private fun openTrack(): AudioTrack? = runCatching {
        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
        val min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(min, SAMPLE_RATE * 4 * BUFFER_MS / 1000))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
    }.onFailure { MyCarLog.w("games: no sound - ${it.javaClass.simpleName}: ${it.message}") }.getOrNull()

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val AUDIO_FRAMES = 4096
        /** Sound ahead of the speaker: the delay between a key and its sound. */
        const val BUFFER_MS = 80
        const val DUCKED = 0.3f
        const val WAIT_MS = 500L
        const val WATCH_MS = 500L
        const val KEEP_EVERY_MS = 60_000L
        const val NO_SCREEN_STOP_MS = 60_000L
        const val JOIN_MS = 5_000L
    }
}

/** The game playing now. */
object GameSession {

    private val currentFlow = MutableStateFlow<RunningGame?>(null)

    val current: StateFlow<RunningGame?> = currentFlow.asStateFlow()

    /** [game], opened if it isn't the one playing (the other stops, kept where it was). Main thread. */
    fun open(context: Context, game: InstalledGame): RunningGame {
        val before = currentFlow.value
        before?.let { if (it.game.id == game.id && it.problem == null) return it }
        stop()
        val running = RunningGame(context.applicationContext, game, before)
        currentFlow.value = running
        running.start()
        GameLibrary.markPlayed(context, game.id)
        return running
    }

    fun stop() {
        val running = currentFlow.value ?: return
        currentFlow.value = null
        running.stop()
    }

    internal fun stopIf(running: RunningGame) {
        if (currentFlow.value === running) stop()
    }
}
