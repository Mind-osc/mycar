package io.github.sirionero.mycar.games

import android.content.Context
import io.github.sirionero.mycar.MyCarLog
import org.json.JSONArray
import org.json.JSONObject

/**
 * One free game from Homebrew Hub (gbdev), as tools/games_catalog.py wrote it into the app's
 * assets: who made it, under which licence, and the one file to download, from a fixed commit of
 * Homebrew Hub's database and with its SHA-256, so that nothing else is ever installed.
 */
data class CatalogGame(
    val slug: String,
    /** "gb" (gbdev/database) or "gba" (gbadev-org/games). */
    val source: String,
    val title: String,
    val developer: String,
    /** GB, GBC or GBA, as Homebrew Hub says. */
    val platform: String,
    val license: String,
    val tags: List<String>,
    val romName: String,
    val size: Long,
    val sha256: String,
    val romUrl: String,
    val screenshotUrls: List<String>,
    val description: String,
    val repository: String?,
    val website: String?,
    val date: String?,
) {
    /** The id the game keeps once installed. */
    val id: String get() = GameIds.catalog(source, slug)

    /** Homebrew Hub's own page for the game. */
    val pageUrl: String get() = "https://hh.gbdev.io/game/${GameIds.urlPart(slug)}"

    val extension: String get() = romName.substringAfterLast('.', "gb").lowercase()
}

/** The catalog in the app's assets (app/src/main/assets/games/catalog.json). */
object GameCatalog {

    private const val ASSET = "games/catalog.json"

    @Volatile private var cached: List<CatalogGame>? = null

    fun games(context: Context): List<CatalogGame> {
        cached?.let { return it }
        val read = runCatching {
            context.assets.open(ASSET).bufferedReader().use { parse(JSONObject(it.readText())) }
        }.onFailure { MyCarLog.w("games: the catalog didn't read - ${it.javaClass.simpleName}") }
            .getOrDefault(emptyList())
        cached = read
        return read
    }

    fun find(context: Context, id: String): CatalogGame? = games(context).firstOrNull { it.id == id }

    private fun parse(json: JSONObject): List<CatalogGame> {
        val raw = json.getString("raw")
        val commits = HashMap<String, Pair<String, String>>()
        json.getJSONArray("sources").forEachObject { commits[it.getString("id")] = it.getString("repo") to it.getString("commit") }
        val games = ArrayList<CatalogGame>()
        json.getJSONArray("games").forEachObject { game ->
            val source = game.getString("source")
            val (repo, commit) = commits[source] ?: return@forEachObject
            val slug = game.getString("slug")
            fun url(name: String) = raw.replace("{repo}", repo).replace("{commit}", commit)
                .replace("{slug}", GameIds.urlPart(slug)).replace("{name}", GameIds.urlPart(name))
            val rom = game.getString("rom")
            val sha = game.getString("sha256").lowercase()
            // Only what the app can check: a plain SHA-256 and a size within the limit.
            if (!GameIds.isSha256(sha) || !GameFiles.isRomName(rom)) return@forEachObject
            games += CatalogGame(
                slug = slug,
                source = source,
                title = game.optString("title", slug),
                developer = game.optString("developer"),
                platform = game.optString("platform", if (source == "gba") "GBA" else "GB"),
                license = game.optString("license"),
                tags = game.optJSONArray("tags").strings(),
                romName = rom,
                size = game.optLong("size"),
                sha256 = sha,
                romUrl = url(rom),
                screenshotUrls = game.optJSONArray("screenshots").strings().map { url(it) },
                description = game.optString("description"),
                repository = game.optString("repository").takeIf { it.startsWith("https://") },
                website = game.optString("website").takeIf { it.startsWith("https://") || it.startsWith("http://") },
                date = game.optString("date").ifEmpty { null },
            )
        }
        return games.filter { it.size in 1..GameFiles.MAX_ROM }
    }

    private inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
        for (i in 0 until length()) optJSONObject(i)?.let(block)
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).ifEmpty { null } }
}
