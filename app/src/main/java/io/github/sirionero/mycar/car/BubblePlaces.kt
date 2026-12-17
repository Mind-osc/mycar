package io.github.sirionero.mycar.car

/**
 * The dock as bubbles (DockPlace.BUBBLES), without Android: where each bubble rests, where it starts
 * until the driver moves it, where it goes when let go over another, and the maxi bubble they gather in
 * off the dashboards. Sizes in dp, a bubble's place as its top-left corner in the car's screen.
 */
object BubblePlaces {

    data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
        val right: Float get() = x + w
        val bottom: Float get() = y + h

        /** Whether it and [other] touch, or come closer than [gap]. */
        fun overlaps(other: Box, gap: Float = GAP): Boolean =
            x < other.right + gap && other.x < right + gap && y < other.bottom + gap && other.y < bottom + gap
    }

    data class Bubble(val id: String, val w: Float, val h: Float)

    /**
     * A place as kept: fractions of the room the bubble has to move in (the screen less its own size and
     * the edge), as the mini player keeps its own, so a place holds at another size of the car screen.
     */
    data class Spot(val x: Float, val y: Float)

    /** From the screen's edges. */
    const val EDGE = 12f

    /** Between two bubbles. */
    const val GAP = 8f

    /** The width of the column the bubbles start in, as wide as the clock (the dock less its sides). */
    const val COLUMN = 88f

    /** "id=x,y;id=x,y": ids never hold "=", "," or ";" (apps are "package/class", myCar's "mycar:…"). */
    fun parse(saved: String): Map<String, Spot> =
        saved.split(';').mapNotNull { entry ->
            val id = entry.substringBefore('=', "").trim()
            val (x, y) = entry.substringAfter('=', "").split(',').takeIf { it.size == 2 } ?: return@mapNotNull null
            val fx = x.toFloatOrNull()?.takeIf { it.isFinite() } ?: return@mapNotNull null
            val fy = y.toFloatOrNull()?.takeIf { it.isFinite() } ?: return@mapNotNull null
            if (id.isEmpty()) null else id to Spot(fx.coerceIn(0f, 1f), fy.coerceIn(0f, 1f))
        }.toMap()

    fun saved(spots: Map<String, Spot>): String =
        spots.entries.joinToString(";") { (id, s) -> "$id=${"%.4f".format(java.util.Locale.ROOT, s.x)},${"%.4f".format(java.util.Locale.ROOT, s.y)}" }

    /** The bubble's box at [spot] on a screen [areaW] by [areaH]. */
    fun boxOf(spot: Spot, bubble: Bubble, areaW: Float, areaH: Float): Box {
        val roomW = (areaW - bubble.w - 2 * EDGE).coerceAtLeast(0f)
        val roomH = (areaH - bubble.h - 2 * EDGE).coerceAtLeast(0f)
        return Box(EDGE + spot.x * roomW, EDGE + spot.y * roomH, bubble.w, bubble.h)
    }

    /** The place of [box] as kept. */
    fun spotOf(box: Box, areaW: Float, areaH: Float): Spot {
        val roomW = areaW - box.w - 2 * EDGE
        val roomH = areaH - box.h - 2 * EDGE
        return Spot(
            if (roomW > 0) ((box.x - EDGE) / roomW).coerceIn(0f, 1f) else 0f,
            if (roomH > 0) ((box.y - EDGE) / roomH).coerceIn(0f, 1f) else 0f,
        )
    }

    /** [box] moved inside the screen, [EDGE] from its sides where it fits. */
    fun inside(box: Box, areaW: Float, areaH: Float): Box = box.copy(
        x = box.x.coerceIn(EDGE, (areaW - box.w - EDGE).coerceAtLeast(EDGE)),
        y = box.y.coerceIn(EDGE, (areaH - box.h - EDGE).coerceAtLeast(EDGE)),
    )

    /**
     * Where each bubble goes. One the driver moved: where it was let go. The others where the dock had
     * them, down the left: [top] from the top (the clock, the next turn, the map, the song, the apps),
     * [foot] from the bottom up (the grid, the microphone, the Jolly key), on to a next column where one
     * is full, and each clear of those placed before it.
     */
    fun arrange(top: List<Bubble>, foot: List<Bubble>, saved: Map<String, Spot>, areaW: Float, areaH: Float): Map<String, Box> {
        val placed = LinkedHashMap<String, Box>()
        fun put(id: String, want: Box) {
            placed[id] = clear(inside(want, areaW, areaH), placed.values.toList(), areaW, areaH)
        }
        (top + foot).forEach { bubble -> saved[bubble.id]?.let { put(bubble.id, boxOf(it, bubble, areaW, areaH)) } }
        // The foot first, from the bottom up, so the top knows where its column ends.
        var y = areaH - EDGE
        var footTop = areaH - EDGE
        foot.filter { it.id !in saved }.forEach { bubble ->
            y -= bubble.h
            put(bubble.id, Box(EDGE + (COLUMN - bubble.w) / 2, y, bubble.w, bubble.h))
            footTop = minOf(footTop, placed.getValue(bubble.id).y)
            y = placed.getValue(bubble.id).y - GAP
        }
        var column = 0
        y = EDGE
        top.filter { it.id !in saved }.forEach { bubble ->
            val end = if (column == 0) footTop - GAP else areaH - EDGE
            if (y + bubble.h > end && y > EDGE) {
                column++
                y = EDGE
            }
            put(bubble.id, Box(EDGE + column * (COLUMN + GAP) + (COLUMN - bubble.w) / 2, y, bubble.w, bubble.h))
            y = placed.getValue(bubble.id).bottom + GAP
        }
        return placed
    }

    /**
     * [want] if it keeps [GAP] from every box in [taken], or else the nearest place that does, inside the
     * screen; where there is none (a screen full of bubbles), [want] all the same.
     */
    fun clear(want: Box, taken: List<Box>, areaW: Float, areaH: Float): Box {
        if (taken.none { it.overlaps(want) }) return want
        var best: Box? = null
        var bestDistance = Float.MAX_VALUE
        val maxX = (areaW - want.w - EDGE).coerceAtLeast(EDGE)
        val maxY = (areaH - want.h - EDGE).coerceAtLeast(EDGE)
        var x = EDGE
        while (x <= maxX) {
            var y = EDGE
            while (y <= maxY) {
                val box = want.copy(x = x, y = y)
                if (taken.none { it.overlaps(box) }) {
                    val d = (x - want.x) * (x - want.x) + (y - want.y) * (y - want.y)
                    if (d < bestDistance) {
                        bestDistance = d
                        best = box
                    }
                }
                y += STEP
            }
            x += STEP
        }
        return best ?: want
    }

    /** The maxi bubble the bubbles gather in off the dashboards: its own box and each bubble's in it. */
    data class Pack(val box: Box, val bubbles: Map<String, Box>)

    /** Inside the maxi bubble, round the bubbles. */
    const val PACK_PAD = 6f

    /** From the maxi bubble to the screen's foot. */
    const val PACK_MARGIN = 10f

    /** From the maxi bubble up to the screen above it. */
    const val PACK_GAP = 8f

    /** How far up from its foot a screen keeps clear of the maxi bubble of [height]-high bubbles. */
    fun packRoom(height: Float): Float = height + 2 * PACK_PAD + PACK_MARGIN + PACK_GAP

    /**
     * The bubbles gathered in one maxi bubble across the foot of the screen, in its middle, in the dock's
     * order: [head] (the clock, the next turn, the map, the song, the apps) as many as fit, then [tail] (the
     * Jolly key, the microphone, the grid), which always come. The clock stays out only where it wouldn't
     * fit beside the tail; a slot that doesn't fit, and the ones after it, wait on the grid as in the dock.
     */
    fun pack(head: List<Bubble>, tail: List<Bubble>, areaW: Float, areaH: Float): Pack {
        val room = areaW - 2 * EDGE - 2 * PACK_PAD
        var used = tail.sumOf { it.w.toDouble() }.toFloat() + GAP * (tail.size - 1).coerceAtLeast(0)
        val chosen = ArrayList<Bubble>()
        for ((i, bubble) in head.withIndex()) {
            val next = used + GAP + bubble.w
            when {
                next <= room -> {
                    chosen += bubble
                    used = next
                }
                // The clock stays out; the slots may still come.
                i == 0 -> continue
                // A slot that doesn't fit, and the ones after it, wait on the grid.
                else -> break
            }
        }
        val row = chosen + tail
        val height = (row.maxOfOrNull { it.h } ?: 0f) + 2 * PACK_PAD
        val width = row.sumOf { it.w.toDouble() }.toFloat() + GAP * (row.size - 1).coerceAtLeast(0) + 2 * PACK_PAD
        val box = Box((areaW - width) / 2, areaH - PACK_MARGIN - height, width, height)
        val bubbles = LinkedHashMap<String, Box>()
        var x = box.x + PACK_PAD
        row.forEach { b ->
            bubbles[b.id] = Box(x, box.y + (height - b.h) / 2, b.w, b.h)
            x += b.w + GAP
        }
        return Pack(box, bubbles)
    }

    /** The bar's own size across: a dock down a side is this wide, one across the top or the foot this high. */
    const val BAR_WIDE = 96f
    const val BAR_HIGH = 76f

    /**
     * Where each bubble was in the bar of [left]/[right]/[top] (else the foot) the driver left for bubbles, for
     * the bubbles to fly out of it: the dock's own order, [head] from the clock's end and [tail] (the Jolly key,
     * the microphone, the grid) from the other. Slots the bar had no room for come out of its last one.
     */
    fun inBar(upright: Boolean, end: Boolean, head: List<Bubble>, tail: List<Bubble>, areaW: Float, areaH: Float): Map<String, Box> {
        val boxes = LinkedHashMap<String, Box>()
        val pad = 12f
        val dockGap = 6f
        val length = if (upright) areaH else areaW
        val across = if (upright) BAR_WIDE else BAR_HIGH
        val middleAt = if (upright) (if (end) areaW - across / 2 else across / 2) else (if (end) areaH - across / 2 else across / 2)
        fun place(b: Bubble, along: Float) {
            boxes[b.id] = if (upright) Box(middleAt - b.w / 2, along, b.w, b.h) else Box(along, middleAt - b.h / 2, b.w, b.h)
        }
        fun lengthOf(b: Bubble) = if (upright) b.h else b.w
        // The tail from the far end: the grid last, the microphone before it, the Jolly key before that.
        var back = length - pad
        tail.reversed().forEach { b ->
            back -= lengthOf(b)
            place(b, back)
            back -= dockGap
        }
        var along = pad
        var last: Float? = null
        head.forEachIndexed { i, b ->
            val fits = along + lengthOf(b) <= back - 2f
            val at = if (fits) along else last ?: along
            place(b, at)
            if (fits) {
                last = at
                along += lengthOf(b) + if (i == 0) 8f else dockGap
            }
        }
        return boxes
    }

    /** How finely [clear] looks for a free place. */
    private const val STEP = 8f
}
