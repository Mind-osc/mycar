package io.github.sirionero.mycar.games

/** Names and ids of the games' files: pure, for the tests. */
object GameIds {

    private const val SAFE_MAX = 80

    fun catalog(source: String, slug: String): String = "hh-${safe(source)}-${safe(slug)}"

    /** A game from the phone's files: the start of its SHA-256, so the same file is never added twice. */
    fun file(sha256: String): String = "file-${sha256.lowercase().take(16)}"

    fun isCatalog(id: String): Boolean = id.startsWith("hh-")

    /** Letters, digits, dots, dashes and underscores only: a part of a file name. */
    fun safe(text: String): String {
        val out = StringBuilder()
        for (c in text.lowercase()) {
            out.append(if (c in 'a'..'z' || c in '0'..'9' || c == '.' || c == '-' || c == '_') c else '_')
            if (out.length == SAFE_MAX) break
        }
        // Never "." or "..": a name, not a way up.
        return out.toString().trim('.').ifEmpty { "_" }
    }

    fun isSha256(text: String): Boolean = text.length == 64 && text.all { it in '0'..'9' || it in 'a'..'f' }

    /** A path segment of a URL, percent-encoded (a space as %20, never +). */
    fun urlPart(text: String): String {
        val out = StringBuilder()
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            val c = byte.toInt() and 0xFF
            val ch = c.toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '.' || ch == '_' || ch == '~') {
                out.append(ch)
            } else {
                out.append('%').append(HEX[c shr 4]).append(HEX[c and 0xF])
            }
        }
        return out.toString()
    }

    private const val HEX = "0123456789ABCDEF"
}

object GameFiles {

    /** The biggest Game Boy Advance cartridge. */
    const val MAX_ROM = 32L * 1024 * 1024

    val EXTENSIONS = listOf("gb", "gbc", "gba")

    fun isRomName(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in EXTENSIONS

    fun isZipName(name: String): Boolean = name.lowercase().endsWith(".zip")

    /** The extension a game is kept with, from what the emulator said it is (1 Game Boy, 2 Advance). */
    fun extensionFor(kind: Int, header: ByteArray): String = when {
        kind == 2 -> "gba"
        isColor(header) -> "gbc"
        else -> "gb"
    }

    /** GB, GBC or GBA, as the phone's list and the car's tiles show it. */
    fun platformFor(kind: Int, header: ByteArray): String = when {
        kind == 2 -> "GBA"
        isColor(header) -> "GBC"
        else -> "GB"
    }

    /** A Game Boy cartridge made for (or also for) the Game Boy Color: its header's flag at 0x143. */
    fun isColor(header: ByteArray): Boolean {
        if (header.size <= 0x143) return false
        val flag = header[0x143].toInt() and 0xFF
        return flag == 0x80 || flag == 0xC0
    }

    /**
     * A title from the file's name: "Super_Game (v1.1).gba" → "Super Game (v1.1)". The name a person
     * gave the file says more than the cartridge's header, which has at most 16 capital letters.
     */
    fun titleFromName(name: String?): String? {
        val base = name?.substringAfterLast('/')?.let { if (isRomName(it) || isZipName(it)) it.substringBeforeLast('.') else it }
            ?: return null
        val title = base.replace('_', ' ').split(' ').filter { it.isNotEmpty() }.joinToString(" ")
        return title.take(TITLE_MAX).ifEmpty { null }
    }

    /** The title in a cartridge's header, for a file whose name says nothing. */
    fun titleFromHeader(kind: Int, header: ByteArray): String? {
        val (from, length) = if (kind == 2) 0xA0 to 12 else 0x134 to 16
        if (header.size < from + length) return null
        val bytes = header.copyOfRange(from, from + length)
        val text = bytes.takeWhile { it in 0x20..0x7E }.map { it.toInt().toChar() }.joinToString("").trim()
        return text.ifEmpty { null }
    }

    private const val TITLE_MAX = 60
}
