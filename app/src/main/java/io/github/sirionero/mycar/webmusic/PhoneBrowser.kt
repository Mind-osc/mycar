package io.github.sirionero.mycar.webmusic

/** One brand of the client hints: its name, major version and full version. */
internal data class HintBrand(val brand: String, val major: String, val full: String)

/**
 * What the phone's own browser says it is, for a sign-in page that wants a browser (Spotify's: see
 * [phoneBrowserIdentity]): Chrome's user agent on Android, as every Chromium browser of a phone sends
 * it (Android 10, model "K", version x.0.0.0), without WebView's "wv" and "Version/4.0", and client
 * hints without the "Android WebView" brand. Pure, so tested without Android.
 */
internal object PhoneBrowser {

    /** The user agent, with the Chrome of [engineUserAgent] (WebView's own); null if it names none. */
    fun userAgent(engineUserAgent: String?): String? {
        val major = engineUserAgent?.let { CHROME.find(it)?.groupValues?.get(1)?.substringBefore('.') } ?: return null
        return "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Mobile Safari/537.36"
    }

    /**
     * The engine's brands as a browser's: "Android WebView" out, the rest (Chromium and the made-up
     * brand every Chromium adds, in its order) kept. An engine that gives no Chromium brand gets one
     * from [userAgent]'s version, and a made-up one if it gave none at all.
     */
    fun brands(engine: List<HintBrand>, userAgent: String?): List<HintBrand> {
        val kept = engine.filterNot { it.brand == WEBVIEW }
        if (kept.any { it.brand == CHROMIUM }) return kept
        val full = userAgent?.let { CHROME.find(it)?.groupValues?.get(1) } ?: return kept
        return listOf(HintBrand(CHROMIUM, full.substringBefore('.'), full)) +
            kept.ifEmpty { listOf(HintBrand(MADE_UP, "24", "24.0.0.0")) }
    }

    private const val WEBVIEW = "Android WebView"
    private const val CHROMIUM = "Chromium"
    private const val MADE_UP = "Not_A Brand"
    private val CHROME = Regex("Chrome/(\\d+(?:\\.\\d+)*)")
}
