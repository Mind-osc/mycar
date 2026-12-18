package io.github.sirionero.mycar

/**
 * The car's layout changed while projecting: UpdateUiConfigRequest (video channel, 0x8009).
 *
 * The 2024 Ford Transit (SYNC 4.0) sends it when the driver switches its screen between the split
 * and the full layout (the ⤢ key): at the start of the session the car said 588x421 of margin, the
 * next day 0x421. myCar read the margins only at the start and logged this message as unhandled, so
 * the picture and the taps stayed at the old size.
 *
 * As in aasdk and Android Auto: UpdateUiConfigRequest { UiConfig ui_config = 1 }, UiConfig
 * { Insets margins = 1; Insets content_insets = 2; Insets stable_content_insets = 3 }, Insets
 * { top = 1; bottom = 2; left = 3; right = 4 }, all in pixels of the frame myCar sends.
 * Nothing here is applied unless it makes sense for that frame ([usable]).
 */
object UiConfigUpdate {
    const val MSG_REQUEST = 0x8009
    const val MSG_REPLY = 0x800A

    data class Parsed(val margins: Insets?, val contentInsets: Insets?, val stableInsets: Insets?)

    fun parse(body: ByteArray): Parsed? = runCatching {
        val config = Wire.bytes(Wire.fields(body), 1) ?: return null
        val f = Wire.fields(config)
        Parsed(
            margins = Wire.bytes(f, 1)?.let(::insets),
            contentInsets = Wire.bytes(f, 2)?.let(::insets),
            stableInsets = Wire.bytes(f, 3)?.let(::insets),
        )
    }.getOrNull()

    /** Margins that fit a [width]x[height] frame: none negative, and some picture left in each direction. */
    fun usable(m: Insets, width: Int, height: Int): Boolean =
        m.top >= 0 && m.bottom >= 0 && m.left >= 0 && m.right >= 0 &&
            m.left + m.right < width && m.top + m.bottom < height

    private fun insets(b: ByteArray): Insets {
        val f = Wire.fields(b)
        fun v(n: Int) = Wire.varint(f, n)?.toInt() ?: 0
        return Insets(top = v(1), bottom = v(2), left = v(3), right = v(4))
    }
}
