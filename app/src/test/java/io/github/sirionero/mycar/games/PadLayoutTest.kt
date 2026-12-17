package io.github.sirionero.mycar.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PadLayoutTest {

    /** Screens in pixels with their density: the car's (beside the dock) and a phone's both ways. */
    private val screens = listOf(
        Triple(1150f, 436f, 1f), // 1920x720 car at 1.5, the dock taken off, under the bar
        Triple(704f, 436f, 1f), // 800x480 car
        Triple(560f, 380f, 1f), // 800x480 car at Extra large
        Triple(1080f, 2200f, 2.75f), // phone upright
        Triple(2200f, 1000f, 2.75f), // phone sideways
        Triple(720f, 1280f, 2f), // small phone upright
        // Games in a part of a page or beside the map (GamesWidget): a half page and the column beside
        // the map on a 1920x720 car, half a page on an 800x480 one. Smaller parts show the picture alone.
        Triple(545f, 420f, 1f),
        Triple(360f, 640f, 1f),
        Triple(330f, 390f, 1f),
    )

    private fun each(block: (PadLayout, Float, Float, Float, Boolean) -> Unit) {
        for ((w, h, dp) in screens) {
            for (advance in listOf(false, true)) {
                val (pw, ph) = if (advance) 240 to 160 else 160 to 144
                // Full screen, and in a part of a page, which keeps the keys beside a smaller picture.
                for (part in listOf(false, true)) {
                    block(PadLayouts.layout(w, h, dp, pw, ph, advance, part = part), w, h, dp, advance)
                }
            }
        }
    }

    private fun keys(l: PadLayout) = listOfNotNull(l.dpad, l.a, l.b, l.select, l.start, l.l, l.r)

    @Test
    fun keysStayOnScreen() = each { l, w, h, _, _ ->
        for (k in keys(l)) {
            assertTrue("$k off ${w}x$h", k.left >= -0.5f && k.top >= -0.5f && k.right <= w + 0.5f && k.bottom <= h + 0.5f)
        }
        assertTrue(l.picture.left >= -0.5f && l.picture.right <= w + 0.5f && l.picture.bottom <= h + 0.5f)
    }

    @Test
    fun keysDontOverlap() = each { l, w, h, _, advance ->
        val all = keys(l)
        for (i in all.indices) for (j in i + 1 until all.size) {
            assertFalse("keys $i and $j overlap on ${w}x$h (advance $advance)", all[i].overlaps(all[j]))
        }
    }

    @Test
    fun besideThePictureUnlessOverlay() = each { l, w, h, _, _ ->
        if (!l.overlay) for (k in keys(l)) assertFalse("$k over the picture on ${w}x$h", k.overlaps(l.picture))
    }

    @Test
    fun wideCarScreenPutsKeysBeside() {
        val l = PadLayouts.layout(1150f, 436f, 1f, 160, 144, advance = false)
        assertFalse(l.overlay)
        assertTrue(l.picture.height > 400f)
    }

    @Test
    fun aPartOfAPageKeepsTheKeysBesideThePicture() {
        // Half a page of the 1920x720 car under its bar (the preview's games-widget): full screen
        // rules put the keys over the picture, hiding a third of the game; a part keeps them beside it.
        val full = PadLayouts.layout(579f, 416f, 1f, 160, 144, advance = false)
        val part = PadLayouts.layout(579f, 416f, 1f, 160, 144, advance = false, part = true)
        assertTrue(full.overlay)
        assertFalse(part.overlay)
        for (k in keys(part)) assertFalse("$k over the picture", k.overlaps(part.picture))
        assertTrue(part.picture.height >= full.picture.height * PadLayouts.BESIDE_MIN_PART)
        // A and B still big enough to hit in a car (the 64 dp touch target, give or take).
        assertTrue(part.a.right - part.a.left >= 62f)
    }

    @Test
    fun aPartOfAPageKeepsTheKeysOffThePageDots() {
        // The page's dots and pencil take the bottom of the Home's pages: Start was under them. An
        // upright part has Select and Start in its middle, off the dots.
        for ((w, h, dp) in screens) for (advance in listOf(false, true)) {
            if (h > w * 1.1f) continue
            val (pw, ph) = if (advance) 240 to 160 else 160 to 144
            val l = PadLayouts.layout(w, h, dp, pw, ph, advance, part = true)
            for (k in keys(l)) assertTrue("$k in the dots' strip on ${w}x$h", k.bottom <= h - 48f * dp + 0.5f)
        }
    }

    @Test
    fun keysInTheMiddleOfTheRoomBeside() = each { l, w, h, _, _ ->
        if (l.overlay || h > w) return@each
        val left = l.picture.left / 2
        val right = (l.picture.right + w) / 2
        assertEquals("d-pad on ${w}x$h", left, l.dpad.centerX, 0.5f)
        assertEquals("A and B on ${w}x$h", right, (l.a.centerX + l.b.centerX) / 2, 0.5f)
        assertEquals(left, l.select.centerX, 0.5f)
        assertEquals(right, l.start.centerX, 0.5f)
    }

    @Test
    fun keysAnswerWhereTheyAre() = each { l, _, _, _, advance ->
        assertEquals(GameKeys.A, l.keysAt(l.a.centerX, l.a.centerY))
        assertEquals(GameKeys.B, l.keysAt(l.b.centerX, l.b.centerY))
        assertEquals(GameKeys.START, l.keysAt(l.start.centerX, l.start.centerY))
        assertEquals(GameKeys.SELECT, l.keysAt(l.select.centerX, l.select.centerY))
        if (advance) {
            assertEquals(GameKeys.L, l.keysAt(l.l!!.centerX, l.l!!.centerY))
            assertEquals(GameKeys.R, l.keysAt(l.r!!.centerX, l.r!!.centerY))
        }
        val r = l.dpad.width / 2
        assertEquals(0, l.keysAt(l.dpad.centerX, l.dpad.centerY))
        assertEquals(GameKeys.RIGHT, l.keysAt(l.dpad.centerX + r * 0.7f, l.dpad.centerY))
        assertEquals(GameKeys.LEFT, l.keysAt(l.dpad.centerX - r * 0.7f, l.dpad.centerY))
        assertEquals(GameKeys.UP, l.keysAt(l.dpad.centerX, l.dpad.centerY - r * 0.7f))
        assertEquals(GameKeys.DOWN, l.keysAt(l.dpad.centerX, l.dpad.centerY + r * 0.7f))
        assertEquals(GameKeys.UP or GameKeys.RIGHT, l.keysAt(l.dpad.centerX + r * 0.5f, l.dpad.centerY - r * 0.5f))
        // Just outside the outline still counts; far away doesn't.
        assertEquals(GameKeys.RIGHT, l.keysAt(l.dpad.centerX + r * 1.1f, l.dpad.centerY))
        assertEquals(0, l.keysAt(l.dpad.centerX + r * 1.6f, l.dpad.centerY + r * 1.6f) and (GameKeys.RIGHT or GameKeys.DOWN))
    }

    @Test
    fun keysAreBigEnoughToHit() = each { l, w, h, dp, _ ->
        assertTrue("d-pad on ${w}x$h", l.dpad.width >= 100f * dp)
        assertTrue("A on ${w}x$h", l.a.width >= 52f * dp)
    }

    @Test
    fun wholePixelsWhenCloseEnough() {
        // 436 high: 3.03 times 144 → exactly 3 (480x432), every pixel the same size.
        val box = PadLayouts.fit(0f, 0f, 1000f, 436f, 160, 144)
        assertEquals(432f, box.height, 0.01f)
        assertEquals(480f, box.width, 0.01f)
    }

    @Test
    fun pictureAloneFillsTheScreenWithNoKeys() {
        for ((w, h, dp) in screens) {
            val l = PadLayouts.layout(w, h, dp, 160, 144, advance = false, keys = false)
            assertFalse(l.hasKeys)
            assertEquals(0, l.keysAt(l.picture.centerX, l.picture.centerY))
            assertEquals(0, l.keysAt(w / 2, h - 2f))
            // As big as fits: one way the picture meets the edges (but for whole pixels).
            val meets = l.picture.width >= w * 0.86f - 1f || l.picture.height >= h * 0.86f - 1f
            assertTrue("picture alone on ${w}x$h is ${l.picture}", meets)
            assertTrue(l.picture.left >= 0f && l.picture.right <= w && l.picture.top >= 0f && l.picture.bottom <= h)
            // Bigger than with the keys round it.
            val withKeys = PadLayouts.layout(w, h, dp, 160, 144, advance = false)
            assertTrue(l.picture.width >= withKeys.picture.width - 0.5f)
        }
    }

    /** Phones both ways, as the controller of a game on the car's screen. */
    private val phones = listOf(Triple(2200f, 1000f, 2.75f), Triple(1080f, 2200f, 2.75f), Triple(1280f, 720f, 2f), Triple(720f, 1280f, 2f))

    @Test
    fun controllerKeysAreBigApartAndOnScreen() {
        for ((w, h, dp) in phones) {
            for (advance in listOf(false, true)) {
                val l = PadLayouts.controller(w, h, dp, advance)
                assertEquals(0f, l.picture.width, 0f)
                val all = keys(l)
                for (k in all) assertTrue("$k on ${w}x$h", k.left >= 0f && k.top >= 0f && k.right <= w && k.bottom <= h)
                for (i in all.indices) for (j in i + 1 until all.size) {
                    assertFalse("${all[i]} over ${all[j]} on ${w}x$h", all[i].overlaps(all[j]))
                }
                // Arrows on the left half, A and B on the right one.
                assertTrue(l.dpad.right <= w / 2)
                assertTrue(l.a.left >= w / 2 && l.b.left >= w / 2)
                assertTrue("d-pad on ${w}x$h", l.dpad.width >= 104f * dp)
                assertTrue("A on ${w}x$h", l.a.width >= 52f * dp)
                assertEquals(GameKeys.A, l.keysAt(l.a.centerX, l.a.centerY))
                assertEquals(GameKeys.B, l.keysAt(l.b.centerX, l.b.centerY))
                assertEquals(GameKeys.START, l.keysAt(l.start.centerX, l.start.centerY))
                assertEquals(GameKeys.RIGHT, l.keysAt(l.dpad.centerX + l.dpad.width * 0.35f, l.dpad.centerY))
                if (advance) assertEquals(GameKeys.L, l.keysAt(l.l!!.centerX, l.l!!.centerY))
            }
        }
    }
}
