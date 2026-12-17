package io.github.sirionero.mycar.games

/**
 * Which of the game's pictures the emulator may draw into next. A picture a screen shows is drawn
 * by Android's render thread a little after the screen asks for it, while the emulator already
 * makes the next one: the emulator never draws into the newest picture nor into the last two each
 * screen took (the one shown and the one perhaps still being drawn). With two screens that is at
 * most five, so six pictures always leave one free.
 */
class FrameSlots(val count: Int = COUNT, private val screens: Int = SCREENS) {

    private var latest = -1
    /** Per screen: the picture it shows, then the one before. */
    private val shown = IntArray(screens * 2) { -1 }

    init {
        require(count > screens * 2 + 1)
    }

    /** A picture nobody shows: the emulator draws the next frame into it. */
    @Synchronized
    fun forDrawing(): Int {
        for (i in 0 until count) {
            if (i != latest && shown.none { it == i }) return i
        }
        error("no free picture")
    }

    /** The frame drawn into [slot] is ready. */
    @Synchronized
    fun drawn(slot: Int) {
        latest = slot
    }

    /** The newest picture, for [screen] to draw now; -1 before the first frame. */
    @Synchronized
    fun show(screen: Int): Int {
        if (latest < 0) return -1
        val at = screen * 2
        if (shown[at] != latest) {
            shown[at + 1] = shown[at]
            shown[at] = latest
        }
        return latest
    }

    /** [screen] doesn't show the game any more. */
    @Synchronized
    fun leave(screen: Int) {
        shown[screen * 2] = -1
        shown[screen * 2 + 1] = -1
    }

    companion object {
        const val SCREENS = 2
        const val COUNT = 6
    }
}
