package io.github.sirionero.mycar.games

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/** A game on the phone, ready to play. */
data class InstalledGame(
    val id: String,
    val title: String,
    /** GB, GBC or GBA. */
    val platform: String,
    val extension: String,
    val developer: String = "",
    val license: String = "",
    /** The catalog's slug, for games from Homebrew Hub. */
    val slug: String? = null,
    val addedAt: Long = 0L,
    val playedAt: Long = 0L,
) {
    val fromCatalog: Boolean get() = GameIds.isCatalog(id)
    val advance: Boolean get() = platform == "GBA"
}

/**
 * The games on the phone, in filesDir/games: the cartridges (roms/), their battery memory
 * (saves/), where each was left (states/), a picture for the tiles (covers/) and the list
 * (library.json). Games come from the catalog (downloaded from Homebrew Hub, checked against its
 * SHA-256) or from the phone's own files (.gb, .gbc, .gba, or a .zip with one inside), checked by
 * the emulator. Nothing else is ever kept or run.
 */
object GameLibrary {

    sealed interface Added {
        data class Done(val game: InstalledGame) : Added
        data class Already(val game: InstalledGame) : Added
        data object NotAGame : Added
        data object TooBig : Added
        data class Failed(val reason: String) : Added
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var app: Context? = null
    private val gamesFlow = MutableStateFlow<List<InstalledGame>>(emptyList())
    private val downloadsFlow = MutableStateFlow<Map<String, Float>>(emptyMap())
    private val coversFlow = MutableStateFlow<Map<String, Bitmap>>(emptyMap())

    /** The games on the phone, the last played first. */
    val games: StateFlow<List<InstalledGame>> = gamesFlow.asStateFlow()

    /** Catalog games being downloaded, by id, with how far (0 to 1; below 0 while the size isn't known). */
    val downloads: StateFlow<Map<String, Float>> = downloadsFlow.asStateFlow()

    /** The tiles' pictures, by id: the first screenshot of a catalog game, once downloaded. */
    val covers: StateFlow<Map<String, Bitmap>> = coversFlow.asStateFlow()

    fun init(context: Context) {
        if (app != null) return
        val app = context.applicationContext.also { this.app = it }
        scope.launch {
            lock.withLock { gamesFlow.value = sorted(read(app)) }
            loadCovers(app)
        }
    }

    fun find(id: String): InstalledGame? = gamesFlow.value.firstOrNull { it.id == id }

    private fun dir(context: Context, name: String) = File(context.filesDir, "games/$name").apply { mkdirs() }

    fun romFile(context: Context, game: InstalledGame) = File(dir(context, "roms"), "${game.id}.${game.extension}")
    fun saveFile(context: Context, game: InstalledGame) = File(dir(context, "saves"), "${game.id}.sav")
    fun stateFile(context: Context, game: InstalledGame) = File(dir(context, "states"), "${game.id}.state")
    private fun coverFile(context: Context, id: String) = File(dir(context, "covers"), "$id.png")
    private fun listFile(context: Context) = File(context.filesDir, "games/library.json")

    /** Downloads a game of the catalog: the exact file the catalog names, or nothing. */
    suspend fun install(context: Context, game: CatalogGame): Added = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        find(game.id)?.let { return@withContext Added.Already(it) }
        if (downloadsFlow.value.containsKey(game.id)) return@withContext Added.Failed("already downloading")
        downloadsFlow.update { it + (game.id to -1f) }
        val temp = File(dir(app, "roms"), "${game.id}.part")
        try {
            val sha = download(game.romUrl, temp, game.size) { done -> downloadsFlow.update { it + (game.id to done) } }
            if (temp.length() != game.size || sha != game.sha256) {
                MyCarLog.w("games: ${game.id} didn't match the catalog (${temp.length()} bytes) - not kept")
                return@withContext Added.Failed("the file isn't the one the catalog names")
            }
            val kind = GameNative.kind(temp.absolutePath)
            if (kind != (if (game.source == "gba") 2 else 1)) return@withContext Added.NotAGame
            val installed = InstalledGame(
                id = game.id,
                title = game.title,
                platform = game.platform.uppercase().takeIf { it in setOf("GB", "GBC", "GBA") }
                    ?: GameFiles.platformFor(kind, header(temp)),
                extension = game.extension.takeIf { it in GameFiles.EXTENSIONS } ?: GameFiles.extensionFor(kind, header(temp)),
                developer = game.developer,
                license = game.license,
                slug = game.slug,
                addedAt = System.currentTimeMillis(),
            )
            val added = keep(app, installed, temp)
            MyCarLog.i("games: ${game.id} installed from Homebrew Hub (${game.size} bytes, ${game.license})")
            scope.launch { fetchCover(app, game) }
            added
        } catch (e: Exception) {
            ensureActive()
            MyCarLog.w("games: ${game.id} didn't download - ${e.javaClass.simpleName}")
            Added.Failed(e.message ?: e.javaClass.simpleName)
        } finally {
            temp.delete()
            downloadsFlow.update { it - game.id }
        }
    }

    /** Adds a game from the phone's files (the system's file picker): checked by the emulator. */
    suspend fun import(context: Context, uri: Uri): Added = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val name = displayName(app, uri)
        val temp = File(dir(app, "roms"), "import-${System.nanoTime()}.part")
        try {
            val opened = app.contentResolver.openInputStream(uri) ?: return@withContext Added.Failed("the file didn't open")
            var inside: String? = null
            val copied = opened.use { input ->
                if (name != null && GameFiles.isZipName(name)) {
                    unzipOne(input, temp) { inside = it }
                } else {
                    copyAtMost(input, temp)
                }
            }
            when (copied) {
                Copy.TOO_BIG -> return@withContext Added.TooBig
                Copy.NO_GAME -> return@withContext Added.NotAGame
                Copy.OK -> Unit
            }
            val kind = GameNative.kind(temp.absolutePath)
            if (kind == 0) return@withContext Added.NotAGame
            val sha = sha256(temp)
            val id = GameIds.file(sha)
            find(id)?.let { return@withContext Added.Already(it) }
            val head = header(temp)
            val installed = InstalledGame(
                id = id,
                title = GameFiles.titleFromName(inside ?: name) ?: GameFiles.titleFromHeader(kind, head) ?: "Game",
                platform = GameFiles.platformFor(kind, head),
                extension = GameFiles.extensionFor(kind, head),
                addedAt = System.currentTimeMillis(),
            )
            // Measured before keep(), which moves the file away.
            val size = temp.length()
            val added = keep(app, installed, temp)
            MyCarLog.i("games: a ${installed.platform} game added from the phone's files ($size bytes)")
            added
        } catch (e: Exception) {
            ensureActive()
            MyCarLog.w("games: a file didn't import - ${e.javaClass.simpleName}")
            Added.Failed(e.message ?: e.javaClass.simpleName)
        } finally {
            temp.delete()
        }
    }

    /** Takes a game off the phone: its cartridge, saves, where it was left and its picture. */
    fun remove(context: Context, game: InstalledGame) {
        val app = context.applicationContext
        if (GameSession.current.value?.game?.id == game.id) GameSession.stop()
        scope.launch {
            lock.withLock {
                romFile(app, game).delete()
                saveFile(app, game).delete()
                stateFile(app, game).delete()
                coverFile(app, game.id).delete()
                gamesFlow.value = gamesFlow.value.filterNot { it.id == game.id }
                write(app, gamesFlow.value)
            }
            coversFlow.update { it - game.id }
            MyCarLog.i("games: ${game.id} removed")
        }
    }

    /** Starts the game over: its battery memory and where it was left go. */
    fun forgetProgress(context: Context, game: InstalledGame) {
        val app = context.applicationContext
        if (GameSession.current.value?.game?.id == game.id) GameSession.stop()
        scope.launch {
            lock.withLock {
                saveFile(app, game).delete()
                stateFile(app, game).delete()
            }
        }
    }

    fun hasResume(context: Context, game: InstalledGame): Boolean = stateFile(context, game).length() > 0

    fun markPlayed(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            lock.withLock {
                val now = System.currentTimeMillis()
                gamesFlow.value = sorted(gamesFlow.value.map { if (it.id == id) it.copy(playedAt = now) else it })
                write(app, gamesFlow.value)
            }
        }
    }

    // --- Files ---

    private enum class Copy { OK, TOO_BIG, NO_GAME }

    private fun copyAtMost(input: InputStream, to: File): Copy {
        to.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > GameFiles.MAX_ROM) return Copy.TOO_BIG
                out.write(buffer, 0, n)
            }
        }
        return Copy.OK
    }

    /** The first .gb, .gbc or .gba inside a zip; its name to [named]. */
    private fun unzipOne(input: InputStream, to: File, named: (String) -> Unit): Copy {
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: return Copy.NO_GAME
                if (entry.isDirectory || !GameFiles.isRomName(entry.name)) continue
                named(entry.name)
                return copyAtMost(zip, to)
            }
        }
    }

    private fun download(url: String, to: File, size: Long, progress: (Float) -> Unit): String {
        val request = Request.Builder().url(url).header("User-Agent", "myCar").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body
            val digest = MessageDigest.getInstance("SHA-256")
            to.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    var shown = -1
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        // Never more than the catalog says (nor than a cartridge holds).
                        if (total > size || total > GameFiles.MAX_ROM) throw IOException("bigger than the catalog says")
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                        val percent = (total * 100 / size).toInt()
                        if (percent != shown) {
                            shown = percent
                            progress(total.toFloat() / size)
                        }
                    }
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun header(file: File): ByteArray = file.inputStream().use { input ->
        val bytes = ByteArray(0x150)
        var read = 0
        while (read < bytes.size) {
            val n = input.read(bytes, read, bytes.size - read)
            if (n < 0) break
            read += n
        }
        bytes.copyOf(read)
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private suspend fun keep(context: Context, game: InstalledGame, temp: File): Added = lock.withLock {
        gamesFlow.value.firstOrNull { it.id == game.id }?.let { return Added.Already(it) }
        val target = romFile(context, game)
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
        }
        gamesFlow.value = sorted(gamesFlow.value + game)
        write(context, gamesFlow.value)
        Added.Done(game)
    }

    private fun sorted(games: List<InstalledGame>) =
        games.sortedWith(compareByDescending<InstalledGame> { maxOf(it.playedAt, it.addedAt) }.thenBy { it.title.lowercase() })

    // --- The list ---

    private fun read(context: Context): List<InstalledGame> {
        val file = listFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val game = InstalledGame(
                    id = o.getString("id"),
                    title = o.optString("title", "Game"),
                    platform = o.optString("platform", "GB"),
                    extension = o.optString("extension", "gb"),
                    developer = o.optString("developer"),
                    license = o.optString("license"),
                    slug = o.optString("slug").ifEmpty { null },
                    addedAt = o.optLong("addedAt"),
                    playedAt = o.optLong("playedAt"),
                )
                // A list without its cartridge (taken away by hand): not a game any more.
                game.takeIf { romFile(context, it).exists() }
            }
        }.onFailure { MyCarLog.w("games: the list didn't read - ${it.javaClass.simpleName}") }.getOrDefault(emptyList())
    }

    private fun write(context: Context, games: List<InstalledGame>) {
        val array = JSONArray()
        for (g in games) {
            array.put(
                JSONObject()
                    .put("id", g.id).put("title", g.title).put("platform", g.platform).put("extension", g.extension)
                    .put("developer", g.developer).put("license", g.license).put("slug", g.slug ?: "")
                    .put("addedAt", g.addedAt).put("playedAt", g.playedAt),
            )
        }
        val file = listFile(context)
        val temp = File(file.parentFile, "library.json.part")
        temp.writeText(array.toString())
        if (!temp.renameTo(file)) {
            file.writeText(array.toString())
            temp.delete()
        }
    }

    // --- Pictures ---

    private fun loadCovers(context: Context) {
        val found = HashMap<String, Bitmap>()
        for (game in gamesFlow.value) {
            val file = coverFile(context, game.id)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.let { found[game.id] = it }
        }
        if (found.isNotEmpty()) coversFlow.update { it + found }
        // A catalog game installed without its picture (no signal then): asked again.
        for (game in gamesFlow.value) {
            if (game.fromCatalog && game.id !in found) GameCatalog.find(context, game.id)?.let { fetchCover(context, it) }
        }
    }

    private fun fetchCover(context: Context, game: CatalogGame) {
        val url = game.screenshotUrls.firstOrNull() ?: return
        val bitmap = GameShots.fetch(url) ?: return
        val file = coverFile(context, game.id)
        runCatching { file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        coversFlow.update { it + (game.id to bitmap) }
    }
}
