package io.github.sirionero.mycar.car

/**
 * The pure part of [WebLocation]: what a page's origin is called on the car's card, and how long a
 * "Not now" holds. No Android here: WebLocationTest.
 */
internal object WebLocationRule {

    /** After "Not now" (or no answer), the same site isn't asked again for this long: its page may ask over and over. */
    const val DENIED_FOR_MS = 30 * 60_000L

    /** How long the card waits for an answer before it goes, as a "Not now". */
    const val ASK_MS = 2 * 60_000L

    /** The host of [origin] ("https://abetterrouteplanner.com/" -> "abetterrouteplanner.com"), as the driver can check it. */
    fun hostOf(origin: String): String =
        runCatching { java.net.URI(origin).host }.getOrNull()?.removePrefix("www.")?.takeIf { it.isNotEmpty() }
            ?: origin.substringAfter("://").substringBefore('/').ifEmpty { origin }

    /** Whether a "Not now" given at [deniedAt] (elapsedRealtime, null: never) still answers for the site at [now]. */
    fun stillDenied(deniedAt: Long?, now: Long): Boolean = deniedAt != null && now - deniedAt < DENIED_FOR_MS

    /** Only a web page's own origin can be allowed: http or https, with a host. */
    fun askable(origin: String): Boolean =
        (origin.startsWith("https://") || origin.startsWith("http://")) &&
            runCatching { java.net.URI(origin).host }.getOrNull().isNullOrEmpty().not()
}
