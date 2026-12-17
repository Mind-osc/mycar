package io.github.sirionero.mycar.games

import android.graphics.Bitmap

/**
 * Games' native side: mGBA (third-party/mgba, MPL-2.0) and src/main/cpp/games_*.c. A handle
 * is one running game; every call for it from the same thread, close last.
 */
internal object GameNative {
    init {
        System.loadLibrary("mycargames")
    }

    /** 0: not a game this emulator plays, 1: Game Boy (Color), 2: Game Boy Advance. */
    external fun kind(path: String): Int

    /** A running game, with its battery memory in [save] (created if missing). Throws IOException. */
    external fun open(rom: String, save: String): Long

    /** 0: Game Boy Advance, 1: Game Boy (Color). */
    external fun platform(handle: Long): Int

    /** Width in the high 16 bits, height in the low ones. */
    external fun size(handle: Long): Int

    external fun fps(handle: Long): Double

    /** One frame of the console with these keys held (bits as in [GameKeys]). */
    external fun runFrame(handle: Long, keys: Int)

    /** The last frame into an ARGB_8888 bitmap at least as big as the picture. */
    external fun drawTo(handle: Long, bitmap: Bitmap): Boolean

    /** Interleaved stereo 48 kHz samples since the last call; returns the sample pairs. */
    external fun readAudio(handle: Long, out: ShortArray): Int

    external fun saveState(handle: Long): ByteArray?

    external fun loadState(handle: Long, state: ByteArray): Boolean

    external fun reset(handle: Long)

    /** Writes the battery memory and frees the game. */
    external fun close(handle: Long)
}

/** Key bits, as mGBA numbers them. */
object GameKeys {
    const val A = 1 shl 0
    const val B = 1 shl 1
    const val SELECT = 1 shl 2
    const val START = 1 shl 3
    const val RIGHT = 1 shl 4
    const val LEFT = 1 shl 5
    const val UP = 1 shl 6
    const val DOWN = 1 shl 7
    const val R = 1 shl 8
    const val L = 1 shl 9
}
