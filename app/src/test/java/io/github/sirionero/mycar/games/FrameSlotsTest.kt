package io.github.sirionero.mycar.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FrameSlotsTest {

    @Test
    fun nothingBeforeTheFirstFrame() {
        assertEquals(-1, FrameSlots().show(0))
    }

    @Test
    fun neverDrawsIntoAPictureOnScreen() {
        val slots = FrameSlots()
        val random = Random(7)
        val shown = Array(2) { ArrayDeque<Int>() }
        var latest = -1
        repeat(10_000) {
            val slot = slots.forDrawing()
            assertNotEquals(latest, slot)
            for (screen in shown) assertTrue("drew into a picture a screen may still draw", slot !in screen)
            slots.drawn(slot)
            latest = slot
            // Each screen draws now and then, or leaves.
            for (screen in 0 until 2) {
                when (random.nextInt(4)) {
                    0, 1 -> {
                        val s = slots.show(screen)
                        if (shown[screen].lastOrNull() != s) shown[screen].addLast(s)
                        while (shown[screen].size > 2) shown[screen].removeFirst()
                    }
                    2 -> Unit
                    else -> if (random.nextInt(20) == 0) {
                        slots.leave(screen)
                        shown[screen].clear()
                    }
                }
            }
        }
    }
}
