package io.github.sirionero.mycar.games

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import io.github.sirionero.mycar.car.design.MyCarPalette
import kotlin.math.roundToInt

/**
 * A game's screen: its picture, sharp (every console pixel a square of the screen's), and its
 * keys around it or over it ([PadLayouts]); without [showKeys], the picture alone (the phone holds
 * the keys). Any number of fingers at once, sliding from key to key; the keys go to [running] as
 * [source]. A finger down where there's no key calls [onTapAway].
 */
@Composable
fun GameSurface(
    running: RunningGame,
    screen: GameScreen,
    source: KeySource,
    modifier: Modifier = Modifier,
    /** A buzz under the finger for each key: only on the phone (in the car it would buzz the phone in a pocket). */
    haptics: Boolean = false,
    showKeys: Boolean = true,
    /** In a part of a page: see [PadLayouts.layout]. */
    part: Boolean = false,
    onTapAway: () -> Unit = {},
) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    var pressed by remember { mutableIntStateOf(0) }
    // The touches are read by a handler made once: it calls the newest of these.
    val tapAway by rememberUpdatedState(onTapAway)
    val buzz by rememberUpdatedState(haptics)
    val advance = running.game.advance
    // Before the emulator says, the console's own size.
    val pw = running.width.takeIf { it > 0 } ?: if (advance) 240 else 160
    val ph = running.height.takeIf { it > 0 } ?: if (advance) 160 else 144
    DisposableEffect(running, source) {
        onDispose { running.setKeys(source, 0) }
    }
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val layout = remember(w, h, pw, ph, advance, density, showKeys, part) {
            PadLayouts.layout(w, h, density, pw, ph, advance, showKeys, part)
        }
        val cross = remember(layout) { Cross(layout.dpad) }
        Canvas(
            Modifier
                .fillMaxSize()
                .keyTouches(layout, running, source) { keys, away ->
                    if (buzz && keys and pressed.inv() != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pressed = keys
                    if (away) tapAway()
                },
        ) {
            // Read here, in the drawing only: each new frame draws again, nothing composes again.
            if (running.frame < 0) return@Canvas
            val picture = layout.picture
            running.picture(screen)?.let { image ->
                drawImage(
                    image,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(pw.coerceAtMost(image.width), ph.coerceAtMost(image.height)),
                    dstOffset = IntOffset(picture.left.roundToInt(), picture.top.roundToInt()),
                    dstSize = IntSize(picture.width.roundToInt(), picture.height.roundToInt()),
                    filterQuality = FilterQuality.None,
                )
            }
            if (layout.hasKeys) drawKeys(layout, cross, pressed, measurer, density)
        }
    }
}

/**
 * The phone as the controller of the game on the car's screen: no picture, only its keys, big,
 * with a buzz under the finger for each one ([PadLayouts.controller]).
 */
@Composable
fun GameController(running: RunningGame, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    var pressed by remember { mutableIntStateOf(0) }
    val advance = running.game.advance
    DisposableEffect(running) {
        onDispose { running.setKeys(KeySource.PHONE_TOUCH, 0) }
    }
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val layout = remember(w, h, advance, density) { PadLayouts.controller(w, h, density, advance) }
        val cross = remember(layout) { Cross(layout.dpad) }
        Canvas(
            Modifier
                .fillMaxSize()
                .keyTouches(layout, running, KeySource.PHONE_TOUCH) { keys, _ ->
                    if (keys and pressed.inv() != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pressed = keys
                },
        ) {
            drawKeys(layout, cross, pressed, measurer, density)
        }
    }
}

/**
 * Fingers on [layout]'s keys, any number at once and sliding from key to key: what they press goes
 * to [running] as [source], and to [onKeys] with whether a finger came down where there's no key.
 */
private fun Modifier.keyTouches(layout: PadLayout, running: RunningGame, source: KeySource, onKeys: (Int, Boolean) -> Unit): Modifier =
    pointerInput(layout, running, source) {
        try {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    var keys = 0
                    var away = false
                    for (change in event.changes) {
                        if (change.pressed) {
                            val at = layout.keysAt(change.position.x, change.position.y)
                            keys = keys or at
                            if (at == 0 && change.changedToDown()) away = true
                        }
                        change.consume()
                    }
                    running.setKeys(source, keys)
                    onKeys(keys, away)
                }
            }
        } finally {
            running.setKeys(source, 0)
            onKeys(0, false)
        }
    }

private val KeyFill = Color.White.copy(alpha = 0.14f)
private val KeyFillOver = Color.White.copy(alpha = 0.16f)
private val KeyEdge = Color.White.copy(alpha = 0.32f)
private val KeyLabel = Color.White.copy(alpha = 0.85f)

/**
 * The arrows' cross as one shape (two see-through bars, one over the other, left the middle
 * lighter), with a small arrowhead in each arm. Made once for each layout, not at each frame.
 */
private class Cross(d: PadBox) {
    private val r = d.width / 2
    private val arm = r * 0.62f
    private val thick = r * 0.62f
    val cx = d.centerX
    val cy = d.centerY

    val outline: Path = Path().apply {
        val corner = CornerRadius(thick * 0.22f)
        val across = Path().apply { addRoundRect(RoundRect(Rect(cx - arm, cy - thick / 2, cx + arm, cy + thick / 2), corner)) }
        val down = Path().apply { addRoundRect(RoundRect(Rect(cx - thick / 2, cy - arm, cx + thick / 2, cy + arm), corner)) }
        op(across, down, PathOperation.Union)
    }

    /** The part of the cross an arrow lights: its arm, from the edge of the middle out. */
    fun arm(bit: Int): Rect = when (bit) {
        GameKeys.RIGHT -> Rect(cx + thick / 2, cy - thick / 2, cx + arm, cy + thick / 2)
        GameKeys.LEFT -> Rect(cx - arm, cy - thick / 2, cx - thick / 2, cy + thick / 2)
        GameKeys.UP -> Rect(cx - thick / 2, cy - arm, cx + thick / 2, cy - thick / 2)
        else -> Rect(cx - thick / 2, cy + thick / 2, cx + thick / 2, cy + arm)
    }

    /** A small arrowhead in the middle of each arm, pointing out. */
    val heads: Path = Path().apply {
        val size = thick * 0.2f
        val at = (thick / 2 + arm) / 2
        for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to -1f, 0f to 1f)) {
            val tipX = cx + dx * (at + size * 0.6f)
            val tipY = cy + dy * (at + size * 0.6f)
            val baseX = cx + dx * (at - size * 0.6f)
            val baseY = cy + dy * (at - size * 0.6f)
            moveTo(tipX, tipY)
            lineTo(baseX - dy * size, baseY + dx * size)
            lineTo(baseX + dy * size, baseY - dx * size)
            close()
        }
    }
}

private val CrossFill = Color.White.copy(alpha = 0.28f)
private val CrossHead = Color.White.copy(alpha = 0.5f)

private fun DrawScope.drawKeys(
    layout: PadLayout,
    cross: Cross,
    pressed: Int,
    measurer: androidx.compose.ui.text.TextMeasurer,
    density: Float,
) {
    val fill = if (layout.overlay) KeyFillOver else KeyFill
    val down = MyCarPalette.Accent.copy(alpha = if (layout.overlay) 0.7f else 0.9f)
    // The arrows: a cross on a round pad, the pressed arm lit.
    val d = layout.dpad
    drawCircle(fill, d.width / 2, Offset(d.centerX, d.centerY))
    drawPath(cross.outline, CrossFill)
    val lit = pressed and (GameKeys.RIGHT or GameKeys.LEFT or GameKeys.UP or GameKeys.DOWN)
    if (lit != 0) {
        clipPath(cross.outline) {
            for (bit in listOf(GameKeys.RIGHT, GameKeys.LEFT, GameKeys.UP, GameKeys.DOWN)) {
                if (lit and bit == 0) continue
                val arm = cross.arm(bit)
                drawRect(down, arm.topLeft, arm.size)
            }
        }
    }
    drawPath(cross.heads, CrossHead)
    // A and B: round, lettered.
    fun round(box: PadBox, label: String, bit: Int) {
        val on = pressed and bit != 0
        drawCircle(if (on) down else fill, box.width / 2, Offset(box.centerX, box.centerY))
        drawCircle(KeyEdge, box.width / 2, Offset(box.centerX, box.centerY), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * density))
        label(measurer, label, box, (box.width * 0.36f / density), FontWeight.Bold)
    }
    round(layout.a, "A", GameKeys.A)
    round(layout.b, "B", GameKeys.B)
    // The small ones: pills with their names.
    fun pill(box: PadBox, label: String, bit: Int) {
        val on = pressed and bit != 0
        drawRoundRect(if (on) down else fill, Offset(box.left, box.top), Size(box.width, box.height), CornerRadius(box.height / 2))
        drawRoundRect(
            KeyEdge, Offset(box.left, box.top), Size(box.width, box.height), CornerRadius(box.height / 2),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * density),
        )
        label(measurer, label, box, 11f, FontWeight.SemiBold)
    }
    pill(layout.select, "SELECT", GameKeys.SELECT)
    pill(layout.start, "START", GameKeys.START)
    layout.l?.let { pill(it, "L", GameKeys.L) }
    layout.r?.let { pill(it, "R", GameKeys.R) }
}

private fun DrawScope.label(measurer: androidx.compose.ui.text.TextMeasurer, text: String, box: PadBox, sizeSp: Float, weight: FontWeight) {
    val measured = measurer.measure(text, TextStyle(color = KeyLabel, fontSize = sizeSp.sp, fontWeight = weight))
    drawText(
        measured,
        topLeft = Offset(box.centerX - measured.size.width / 2f, box.centerY - measured.size.height / 2f),
    )
}

/**
 * Keys from hardware: a gamepad or keyboard on the phone, the car's knob and arrows. Kept as
 * they're held, added to the other sources by [RunningGame].
 */
class HardKeys(private val source: KeySource, private val running: () -> RunningGame?) {

    private var buttons = 0
    private var stick = 0

    /** True if the key is a game's (and so taken). */
    fun onKey(event: KeyEvent): Boolean {
        val bit = bitFor(event.keyCode, source)
        if (bit == 0) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> buttons = buttons or bit
            KeyEvent.ACTION_UP -> buttons = buttons and bit.inv()
        }
        push()
        return true
    }

    /** A gamepad's stick or hat: eight ways. True if taken. */
    fun onMotion(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK || event.action != MotionEvent.ACTION_MOVE) return false
        val x = event.getAxisValue(MotionEvent.AXIS_HAT_X).takeIf { it != 0f } ?: event.getAxisValue(MotionEvent.AXIS_X)
        val y = event.getAxisValue(MotionEvent.AXIS_HAT_Y).takeIf { it != 0f } ?: event.getAxisValue(MotionEvent.AXIS_Y)
        var keys = 0
        if (x > STICK) keys = keys or GameKeys.RIGHT
        if (x < -STICK) keys = keys or GameKeys.LEFT
        if (y > STICK) keys = keys or GameKeys.DOWN
        if (y < -STICK) keys = keys or GameKeys.UP
        stick = keys
        push()
        return true
    }

    fun release() {
        buttons = 0
        stick = 0
        push()
    }

    private fun push() {
        running()?.setKeys(source, buttons or stick)
    }

    companion object {
        private const val STICK = 0.5f

        fun bitFor(code: Int, source: KeySource): Int = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> GameKeys.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> GameKeys.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> GameKeys.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> GameKeys.RIGHT
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A -> GameKeys.A
            KeyEvent.KEYCODE_BUTTON_B -> GameKeys.B
            KeyEvent.KEYCODE_BUTTON_START -> GameKeys.START
            KeyEvent.KEYCODE_BUTTON_SELECT -> GameKeys.SELECT
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2 -> GameKeys.L
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2 -> GameKeys.R
            // A keyboard on the phone: Enter starts, the rest as on a computer's emulator.
            KeyEvent.KEYCODE_ENTER -> if (source == KeySource.CAR_KEYS) GameKeys.A else GameKeys.START
            KeyEvent.KEYCODE_X -> if (source == KeySource.GAMEPAD) GameKeys.A else 0
            KeyEvent.KEYCODE_Z -> if (source == KeySource.GAMEPAD) GameKeys.B else 0
            KeyEvent.KEYCODE_DEL -> if (source == KeySource.GAMEPAD) GameKeys.SELECT else 0
            else -> 0
        }
    }
}
