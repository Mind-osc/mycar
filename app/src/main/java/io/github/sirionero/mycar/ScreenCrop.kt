package io.github.sirionero.mycar

/**
 * Where a car crops the margin it announces (VideoConfiguration fields 3 and 4) off the frame.
 *
 * Most cars cut half from each side ([CENTER]), and measure taps from the corner of what they
 * show. The 2024 Ford Transit (SYNC 4.0, margin 588x421 on 1920x1080) cuts the whole width margin
 * off the right: taps came in from x=2 to x=1330 of the 1332 it shows, so shifting them by half
 * the margin moved every tap 294 px to the right, and the UI left a black band down the left while
 * its right column fell off the screen. [END] is that car; [NONE] a car that shows the whole frame.
 */
enum class Crop(val key: String) {
    CENTER("center"),
    END("end"),
    NONE("none");

    /** The part of [margin] cut before the frame's start (left or top): taps arrive short by this much. */
    fun start(margin: Int): Int = if (this == CENTER) margin / 2 else 0

    /** The part of [margin] cut after the frame's end (right or bottom). */
    fun end(margin: Int): Int = when (this) {
        CENTER -> margin - margin / 2
        END -> margin
        NONE -> 0
    }

    companion object {
        fun of(key: String?): Crop = entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CENTER

        /** The strips of the frame the car doesn't show, so the car UI keeps clear of them. */
        fun insets(widthMargin: Int, heightMargin: Int, x: Crop, y: Crop): Insets = Insets(
            top = y.start(heightMargin), bottom = y.end(heightMargin),
            left = x.start(widthMargin), right = x.end(widthMargin),
        )
    }
}
