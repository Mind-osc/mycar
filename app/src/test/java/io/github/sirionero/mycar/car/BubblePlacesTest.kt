package io.github.sirionero.mycar.car

import io.github.sirionero.mycar.car.BubblePlaces.Box
import io.github.sirionero.mycar.car.BubblePlaces.Bubble
import io.github.sirionero.mycar.car.BubblePlaces.Spot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubblePlacesTest {

    private val clock = Bubble("clock", 88f, 64f)
    private fun square(id: String) = Bubble(id, 64f, 64f)
    private val top = listOf(clock, square("map"), square("media"))
    private val foot = listOf(square("grid"), square("mic"), square("jolly"))

    @Test fun keptAndReadBack() {
        val spots = mapOf("map" to Spot(0.5f, 0.25f), "mycar:web" to Spot(1f, 0f))
        assertEquals(spots, BubblePlaces.parse(BubblePlaces.saved(spots)))
    }

    @Test fun nonsenseIsLeftOut() =
        assertEquals(mapOf("map" to Spot(1f, 0f)), BubblePlaces.parse("map=2,-1;x;=0.1,0.1;media=a,b;grid=0.1"))

    @Test fun aSpotHoldsAtAnotherSize() {
        val box = BubblePlaces.boxOf(Spot(0.5f, 0.5f), square("map"), 1000f, 500f)
        assertEquals(Box(468f, 218f, 64f, 64f), box)
        assertEquals(Spot(0.5f, 0.5f), BubblePlaces.spotOf(box, 1000f, 500f))
    }

    /** Never moved: where the dock had them, down the left, the foot from the bottom up. */
    @Test fun theyStartAsTheDock() {
        val boxes = BubblePlaces.arrange(top, foot, emptyMap(), 1280f, 480f)
        assertEquals(Box(12f, 12f, 88f, 64f), boxes["clock"])
        assertEquals(Box(24f, 84f, 64f, 64f), boxes["map"])
        assertEquals(Box(24f, 156f, 64f, 64f), boxes["media"])
        assertEquals(Box(24f, 404f, 64f, 64f), boxes["grid"])
        assertEquals(Box(24f, 332f, 64f, 64f), boxes["mic"])
        assertEquals(Box(24f, 260f, 64f, 64f), boxes["jolly"])
    }

    @Test fun aFullColumnGoesOnBesideIt() {
        val apps = (1..5).map { square("app$it") }
        val boxes = BubblePlaces.arrange(top + apps, foot, emptyMap(), 1280f, 480f)
        // The first column holds the clock, the map and the song above the Jolly key; the apps go beside.
        assertEquals(Box(120f, 12f, 64f, 64f), boxes["app1"])
        assertEquals(Box(120f, 84f, 64f, 64f), boxes["app2"])
        assertNoOverlap(boxes.values)
    }

    @Test fun oneMovedStaysWhereItWasLeft() {
        val saved = mapOf("map" to Spot(0.5f, 0f))
        val boxes = BubblePlaces.arrange(top, foot, saved, 1280f, 480f)
        assertEquals(Box(608f, 12f, 64f, 64f), boxes["map"])
        // The song takes the map's old place, as the dock would close up.
        assertEquals(Box(24f, 84f, 64f, 64f), boxes["media"])
    }

    @Test fun startingOnesMakeWayForOnesMoved() {
        // The grid left where the song would start.
        val saved = mapOf("grid" to BubblePlaces.spotOf(Box(24f, 156f, 64f, 64f), 1280f, 480f))
        val boxes = BubblePlaces.arrange(top, foot, saved, 1280f, 480f)
        assertNoOverlap(boxes.values)
        assertEquals(156f, boxes.getValue("grid").y, 0.5f)
    }

    @Test fun letGoOverAnotherItMovesAside() {
        val map = Box(24f, 84f, 64f, 64f)
        val dropped = BubblePlaces.clear(Box(40f, 100f, 64f, 64f), listOf(map), 1280f, 480f)
        assertFalse(dropped.overlaps(map))
        // The nearest free place, not a far one.
        assertTrue(dropped.x - 40f + (dropped.y - 100f) < 100f)
    }

    @Test fun aClearPlaceIsKept() {
        val want = Box(500f, 200f, 64f, 64f)
        assertEquals(want, BubblePlaces.clear(want, listOf(Box(24f, 84f, 64f, 64f)), 1280f, 480f))
    }

    @Test fun neverOffTheScreen() =
        assertEquals(Box(1204f, 404f, 64f, 64f), BubblePlaces.inside(Box(1300f, 900f, 64f, 64f), 1280f, 480f))

    private fun assertNoOverlap(boxes: Collection<Box>) {
        val list = boxes.toList()
        for (i in list.indices) for (j in i + 1 until list.size) {
            assertFalse("${list[i]} and ${list[j]}", list[i].overlaps(list[j]))
        }
    }

    @Test
    fun theMaxiBubbleGathersThemAllAcrossTheFootInTheMiddle() {
        val head = listOf(Bubble("clock", 88f, 64f), Bubble("map", 64f, 64f), Bubble("media", 64f, 64f))
        val tail = listOf(Bubble("jolly", 64f, 64f), Bubble("mic", 64f, 64f), Bubble("grid", 64f, 64f))
        val pack = BubblePlaces.pack(head, tail, 1280f, 480f)
        assertEquals(listOf("clock", "map", "media", "jolly", "mic", "grid"), pack.bubbles.keys.toList())
        // 88 + 5 x 64 + 5 gaps of 8 + the pad on each side.
        assertEquals(88f + 5 * 64f + 5 * 8f + 12f, pack.box.w, 0.01f)
        assertEquals(76f, pack.box.h, 0.01f)
        assertEquals((1280f - pack.box.w) / 2, pack.box.x, 0.01f)
        assertEquals(480f - 10f - 76f, pack.box.y, 0.01f)
        val clock = pack.bubbles.getValue("clock")
        assertEquals(pack.box.x + 6f, clock.x, 0.01f)
        assertEquals(pack.box.y + 6f, clock.y, 0.01f)
        assertEquals(clock.right + 8f, pack.bubbles.getValue("map").x, 0.01f)
        // Nothing in the maxi bubble overlaps.
        val boxes = pack.bubbles.values.toList()
        boxes.forEachIndexed { i, a -> boxes.drop(i + 1).forEach { b -> assertFalse(a.overlaps(b, 0f)) } }
        assertEquals(76f + 10f + 8f, BubblePlaces.packRoom(64f), 0.01f)
    }

    @Test
    fun slotsTheMaxiBubbleHasNoRoomForWaitOnTheGridAndTheTailAlwaysComes() {
        val head = listOf(Bubble("clock", 88f, 64f)) + (1..10).map { Bubble("app$it", 64f, 64f) }
        val tail = listOf(Bubble("jolly", 64f, 64f), Bubble("mic", 64f, 64f), Bubble("grid", 64f, 64f))
        val pack = BubblePlaces.pack(head, tail, 600f, 480f)
        val ids = pack.bubbles.keys.toList()
        assertTrue(ids.takeLast(3) == listOf("jolly", "mic", "grid"))
        assertEquals("clock", ids.first())
        // In the dock's order: the first apps, never a later one in place of an earlier.
        val apps = ids.filter { it.startsWith("app") }
        assertEquals((1..apps.size).map { "app$it" }, apps)
        assertTrue(pack.box.x >= 12f && pack.box.right <= 600f - 12f)
        // Too narrow for the clock beside the tail: the clock stays out, the tail comes.
        val tiny = BubblePlaces.pack(listOf(Bubble("clock", 88f, 64f)), tail, 260f, 480f)
        assertEquals(listOf("jolly", "mic", "grid"), tiny.bubbles.keys.toList())
    }

    @Test
    fun theBarTheyLeaveHasThemInTheDocksOrder() {
        val head = listOf(Bubble("clock", 88f, 64f), Bubble("map", 64f, 64f), Bubble("media", 64f, 64f))
        val tail = listOf(Bubble("jolly", 64f, 64f), Bubble("mic", 64f, 64f), Bubble("grid", 64f, 64f))
        val left = BubblePlaces.inBar(upright = true, end = false, head, tail, 1280f, 480f)
        // Down the middle of a 96 wide column: the clock on top, the grid at the foot.
        assertEquals(48f, left.getValue("map").x + 32f, 0.01f)
        assertEquals(12f, left.getValue("clock").y, 0.01f)
        assertEquals(480f - 12f - 64f, left.getValue("grid").y, 0.01f)
        assertTrue(left.getValue("map").y < left.getValue("media").y)
        assertTrue(left.getValue("jolly").y < left.getValue("mic").y && left.getValue("mic").y < left.getValue("grid").y)
        val right = BubblePlaces.inBar(upright = true, end = true, head, tail, 1280f, 480f)
        assertEquals(1280f - 48f, right.getValue("map").x + 32f, 0.01f)
        val foot = BubblePlaces.inBar(upright = false, end = true, head, tail, 1280f, 480f)
        assertEquals(480f - 38f, foot.getValue("map").y + 32f, 0.01f)
        assertEquals(12f, foot.getValue("clock").x, 0.01f)
        assertEquals(1280f - 12f - 64f, foot.getValue("grid").x, 0.01f)
        // A slot the bar had no room for comes out of the last one that fitted.
        val many = listOf(Bubble("clock", 88f, 64f)) + (1..12).map { Bubble("app$it", 64f, 64f) }
        val short = BubblePlaces.inBar(upright = true, end = false, many, tail, 1280f, 480f)
        assertEquals(short.getValue("app12"), short.getValue("app3"))
    }
}
