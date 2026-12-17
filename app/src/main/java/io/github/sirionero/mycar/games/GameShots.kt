package io.github.sirionero.mycar.games

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * The catalog's screenshots, fetched when a list shows them (four at a time) from the same
 * commit of Homebrew Hub as the games, and kept in the phone's cache.
 */
object GameShots {

    /** A screenshot is a small picture: anything bigger isn't one. */
    private const val MAX_BYTES = 2 * 1024 * 1024

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(4)
    private val asked = HashSet<String>()
    private val shotsFlow = MutableStateFlow<Map<String, Bitmap>>(emptyMap())

    /** By URL. */
    val shots: StateFlow<Map<String, Bitmap>> = shotsFlow.asStateFlow()

    fun want(context: Context, url: String) {
        if (!synchronized(asked) { asked.add(url) }) return
        val cache = File(context.applicationContext.cacheDir, "games-shots").apply { mkdirs() }
        scope.launch {
            gate.withPermit {
                val file = File(cache, name(url))
                val bitmap = (if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null)
                    ?: fetchBytes(url)?.let { bytes ->
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { runCatching { file.writeBytes(bytes) } }
                    }
                if (bitmap != null) shotsFlow.update { it + (url to bitmap) } else synchronized(asked) { asked.remove(url) }
            }
        }
    }

    /** For the library's covers: the picture, or null. */
    fun fetch(url: String): Bitmap? = fetchBytes(url)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

    private fun fetchBytes(url: String): ByteArray? = runCatching {
        http.newCall(Request.Builder().url(url).header("User-Agent", "myCar").build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body.byteStream().use { input ->
                // InputStream.readNBytes is only from Android 13.
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > MAX_BYTES) return@use null
                }
                out.toByteArray()
            }
        }
    }.onFailure { MyCarLog.i("games: no screenshot (${it.javaClass.simpleName})") }.getOrNull()

    private fun name(url: String): String =
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
}
