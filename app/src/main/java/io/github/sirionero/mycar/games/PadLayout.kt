package io.github.sirionero.mycar.games

import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min

/** A rectangle in pixels. */
data class PadBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2

    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom

    fun overlaps(o: PadBox) = left < o.right && o.left < right && top < o.bottom && o.top < bottom

    companion object {
        fun around(cx: Float, cy: Float, w: Float, h: Float) = PadBox(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
    }
}

/**
 * Where the picture and the keys go on a screen: the arrows (a round pad), A and B, Select and
 * Start, and for the Game Boy Advance L and R. Beside the picture where there's room (the car's
 * wide screens, a phone held sideways), under it on a phone held upright, over it, see-through,
 * where there's room for neither.
 */
data class PadLayout(
    val picture: PadBox,
    val dpad: PadBox,
    val a: PadBox,
    val b: PadBox,
    val select: PadBox,
    val start: PadBox,
    val l: PadBox?,
    val r: PadBox?,
    /** The keys are over the picture, drawn see-through. */
    val overlay: Boolean,
    /** False for the picture alone, while another screen holds the keys (the phone as controller). */
    val hasKeys: Boolean = true,
) {
    /** The keys a finger at [x], [y] presses: a little more than each key's own outline counts. */
    fun keysAt(x: Float, y: Float): Int {
        if (!hasKeys) return 0
        var keys = 0
        keys = keys or dpadKeys(x, y)
        if (inCircle(a, x, y, ROUND_GRACE)) keys = keys or GameKeys.A
        if (inCircle(b, x, y, ROUND_GRACE)) keys = keys or GameKeys.B
        if (grown(select).contains(x, y)) keys = keys or GameKeys.SELECT
        if (grown(start).contains(x, y)) keys = keys or GameKeys.START
        l?.let { if (grown(it).contains(x, y)) keys = keys or GameKeys.L }
        r?.let { if (grown(it).contains(x, y)) keys = keys or GameKeys.R }
        return keys
    }

    private fun dpadKeys(x: Float, y: Float): Int {
        val radius = dpad.width / 2
        val dx = x - dpad.centerX
        val dy = y - dpad.centerY
        val distance = hypot(dx, dy)
        // The middle presses nothing: a thumb resting there moves nothing.
        if (distance > radius * DPAD_GRACE || distance < radius * DEAD_ZONE) return 0
        // Eight ways: within 22.5 degrees of a diagonal, both of its arrows.
        val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).let { if (it < 0) it + 360 else it }
        val sector = ((angle + 22.5) / 45).toInt() % 8
        return when (sector) {
            0 -> GameKeys.RIGHT
            1 -> GameKeys.RIGHT or GameKeys.DOWN
            2 -> GameKeys.DOWN
            3 -> GameKeys.DOWN or GameKeys.LEFT
            4 -> GameKeys.LEFT
            5 -> GameKeys.LEFT or GameKeys.UP
            6 -> GameKeys.UP
            else -> GameKeys.UP or GameKeys.RIGHT
        }
    }

    private fun inCircle(box: PadBox, x: Float, y: Float, grace: Float) =
        hypot(x - box.centerX, y - box.centerY) <= box.width / 2 * grace

    /** A small key's touch area: a little wider, and much taller (it's thin). */
    private fun grown(box: PadBox): PadBox {
        val dx = box.width * (PILL_GRACE - 1) / 2
        val dy = box.height * PILL_TALLER / 2
        return PadBox(box.left - dx, box.top - dy, box.right + dx, box.bottom + dy)
    }

    companion object {
        const val DEAD_ZONE = 0.18f
        const val DPAD_GRACE = 1.3f
        const val ROUND_GRACE = 1.2f
        const val PILL_GRACE = 1.25f
        const val PILL_TALLER = 0.6f
    }
}

object PadLayouts {

    /**
     * The layout for a screen [width] by [height] pixels with [dp] pixels to a dp, for a picture of
     * [pictureW] by [pictureH] (160x144 or 240x160). Without [keys], the picture alone, as big as fits.
     * [part]: a part of a page (the Home's, beside the map), where keys over the picture would hide
     * much of a small game: on a wide one the keys keep beside the picture down to half its size, in
     * narrower columns ([PART_SIDE_DP]), and the keys keep above the strip at the bottom where the
     * page's dots are ([PART_DOTS_DP]: Start was under them). An upright part keeps its keys as
     * they are: there Select and Start sit in its middle, off the dots, and the room is short.
     */
    fun layout(
        width: Float, height: Float, dp: Float, pictureW: Int, pictureH: Int, advance: Boolean,
        keys: Boolean = true, part: Boolean = false,
    ): PadLayout =
        when {
            !keys -> pictureOnly(width, height, pictureW, pictureH)
            height > width * 1.1f -> upright(width, height, dp, pictureW, pictureH, advance)
            else -> wide(width, height, dp, pictureW, pictureH, advance, part)
        }

    private fun pictureOnly(width: Float, height: Float, pw: Int, ph: Int): PadLayout {
        val picture = fit(0f, 0f, width, height, pw, ph)
        val none = PadBox(0f, 0f, 0f, 0f)
        return PadLayout(picture, none, none, none, none, none, null, null, overlay = false, hasKeys = false)
    }

    /**
     * The phone as a controller for the game on the car's screen: no picture, only the keys, big,
     * the arrows under the left thumb and A and B under the right one, either way the phone is held.
     */
    fun controller(width: Float, height: Float, dp: Float, advance: Boolean): PadLayout {
        val edge = EDGE_DP * dp
        val pillW = PILL_W_DP * dp * CONTROLLER_PILLS
        val pillH = PILL_H_DP * dp * CONTROLLER_PILLS
        val lrRoom = if (advance) pillH + edge * 2 else 0f
        val bottomY = height - pillH / 2 - edge * 2
        val keysTop = lrRoom + edge
        val keysBottom = bottomY - pillH / 2 - edge
        val middle = (keysTop + keysBottom) / 2
        val tall = keysBottom - keysTop
        val dpadSize = min(width * 0.4f, tall * 0.95f).coerceAtLeast(MIN_DPAD_DP * dp)
        val round = min(width * 0.1f, tall * 0.24f).coerceAtLeast(MIN_ROUND_DP * dp)
        val rightX = width * 0.75f
        val dpad = PadBox.around(width * 0.25f, middle, dpadSize, dpadSize)
        val a = PadBox.around(rightX + round * 1.2f, middle - round * 0.6f, round * 2, round * 2)
        val b = PadBox.around(rightX - round * 1.2f, middle + round * 0.6f, round * 2, round * 2)
        val select = PadBox.around(width / 2 - pillW * 0.62f, bottomY, pillW, pillH)
        val start = PadBox.around(width / 2 + pillW * 0.62f, bottomY, pillW, pillH)
        val lrY = edge + pillH / 2
        val l = if (advance) PadBox(edge, lrY - pillH / 2, edge + pillW * 1.6f, lrY + pillH / 2) else null
        val r = if (advance) PadBox(width - edge - pillW * 1.6f, lrY - pillH / 2, width - edge, lrY + pillH / 2) else null
        return PadLayout(PadBox(0f, 0f, 0f, 0f), dpad, a, b, select, start, l, r, overlay = false)
    }

    private fun wide(width: Float, height: Float, dp: Float, pw: Int, ph: Int, advance: Boolean, part: Boolean): PadLayout {
        val side = (if (part) PART_SIDE_DP else SIDE_DP) * dp
        val besideMin = if (part) BESIDE_MIN_PART else BESIDE_MIN
        val full = fit(0f, 0f, width, height, pw, ph)
        val between = fit(side, 0f, width - side, height, pw, ph)
        // Beside the picture if it stays big enough there (the keys need their room), else over it.
        val overlay = between.height < full.height * besideMin || width - 2 * side < full.width * besideMin
        val picture = if (overlay) full else between
        val room = if (overlay) min(side, width * 0.24f) else side
        // The keys in the middle of the room beside the picture, which is wider than [side] where
        // the picture is narrower than the space between; over the picture, in the edge's [room].
        val leftX = if (overlay) room / 2 else picture.left / 2
        val rightX = if (overlay) width - room / 2 else (picture.right + width) / 2
        val dpadSize = min(room * 0.86f, height * 0.46f).coerceAtLeast(MIN_DPAD_DP * dp)
        val round = min(room * 0.22f, height * 0.12f).coerceAtLeast(MIN_ROUND_DP * dp)
        val pillW = PILL_W_DP * dp
        val pillH = PILL_H_DP * dp
        // The keys' floor: over the page's dots in a part (the picture may go under them).
        val floor = height - (if (part) PART_DOTS_DP * dp else 0f)
        val bottomY = floor - pillH / 2 - EDGE_DP * dp
        val dpadY = (floor * 0.56f).coerceAtMost(bottomY - pillH - dpadSize / 2)
            .coerceAtLeast(dpadSize / 2 + (if (advance) pillH + EDGE_DP * dp * 2 else EDGE_DP * dp))
        val dpad = PadBox.around(leftX, dpadY, dpadSize, dpadSize)
        val aX = rightX + room * 0.22f
        val bX = rightX - room * 0.22f
        val a = PadBox.around(aX, dpadY - round * 0.55f, round * 2, round * 2)
        val b = PadBox.around(bX, dpadY + round * 0.55f, round * 2, round * 2)
        val select = PadBox.around(leftX, bottomY, pillW, pillH)
        val start = PadBox.around(rightX, bottomY, pillW, pillH)
        val topY = pillH / 2 + EDGE_DP * dp
        val l = if (advance) PadBox.around(leftX, topY, pillW * 1.2f, pillH) else null
        val r = if (advance) PadBox.around(rightX, topY, pillW * 1.2f, pillH) else null
        return PadLayout(picture, dpad, a, b, select, start, l, r, overlay)
    }

    private fun upright(width: Float, height: Float, dp: Float, pw: Int, ph: Int, advance: Boolean): PadLayout {
        val edge = EDGE_DP * dp
        val picture = fit(0f, edge, width, height * PICTURE_SHARE, pw, ph)
        val top = picture.bottom + edge
        val room = height - top
        val overlay = room < MIN_KEYS_DP * dp
        val areaTop = if (overlay) height * 0.5f else top
        val area = height - areaTop
        val pillW = PILL_W_DP * dp
        val pillH = PILL_H_DP * dp
        val lrH = if (advance) pillH + edge else 0f
        val bottomY = height - pillH / 2 - edge * 2
        val keysTop = areaTop + lrH
        val keysBottom = bottomY - pillH / 2 - edge
        val middle = (keysTop + keysBottom) / 2
        val dpadSize = min(width * 0.42f, (keysBottom - keysTop) * 0.92f).coerceAtLeast(MIN_DPAD_DP * dp)
        val round = min(width * 0.1f, (keysBottom - keysTop) * 0.2f).coerceAtLeast(MIN_ROUND_DP * dp)
        val dpad = PadBox.around(width * 0.26f, middle, dpadSize, dpadSize)
        val a = PadBox.around(width * 0.84f, middle - round * 0.6f, round * 2, round * 2)
        val b = PadBox.around(width * 0.84f - round * 2.4f, middle + round * 0.6f, round * 2, round * 2)
        val select = PadBox.around(width / 2 - pillW * 0.62f, bottomY, pillW, pillH)
        val start = PadBox.around(width / 2 + pillW * 0.62f, bottomY, pillW, pillH)
        val lrY = areaTop + pillH / 2
        val l = if (advance) PadBox(edge, lrY - pillH / 2, edge + pillW * 1.4f, lrY + pillH / 2) else null
        val r = if (advance) PadBox(width - edge - pillW * 1.4f, lrY - pillH / 2, width - edge, lrY + pillH / 2) else null
        return PadLayout(picture, dpad, a, b, select, start, l, r, overlay)
    }

    /**
     * The picture as big as fits in the box, centred, at a whole number of pixels to the console's
     * pixel when that loses little (every pixel the same size).
     */
    fun fit(left: Float, top: Float, right: Float, bottom: Float, pw: Int, ph: Int): PadBox {
        val w = right - left
        val h = bottom - top
        if (w <= 0 || h <= 0 || pw <= 0 || ph <= 0) return PadBox(left, top, left, top)
        var scale = min(w / pw, h / ph)
        if (scale >= 2f) {
            val whole = floor(scale)
            if (whole / scale >= WHOLE_PIXELS) scale = whole
        }
        val sw = pw * scale
        val sh = ph * scale
        val x = left + (w - sw) / 2
        val y = top + (h - sh) / 2
        return PadBox(x, y, x + sw, y + sh)
    }

    private const val SIDE_DP = 176f
    private const val BESIDE_MIN = 0.72f

    /** In a part of a page: the keys beside a picture down to half its size... */
    const val BESIDE_MIN_PART = 0.5f

    /** ...in columns this wide, where A and B are still some 64 dp across. */
    private const val PART_SIDE_DP = 148f

    /** The strip at the bottom of a page where its dots and pencil are (HomePager). */
    private const val PART_DOTS_DP = 48f
    private const val PICTURE_SHARE = 0.52f
    private const val MIN_KEYS_DP = 220f
    private const val MIN_DPAD_DP = 104f
    private const val MIN_ROUND_DP = 26f
    private const val PILL_W_DP = 68f
    private const val PILL_H_DP = 30f
    private const val EDGE_DP = 8f
    private const val WHOLE_PIXELS = 0.86f
    private const val CONTROLLER_PILLS = 1.3f
}
