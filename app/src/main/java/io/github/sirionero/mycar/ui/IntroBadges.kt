package io.github.sirionero.mycar.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.github.sirionero.mycar.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * The badges of the 0.8 intro's pages (see IntroScreen), drawn like the others in the 48-unit icon
 * box and always moving a little. Every clock is read in the drawing only, so a page doesn't
 * compose again at each frame.
 */

/**
 * Your cars: two cars side by side, each with its own setting (a slider above it, its knob in its own
 * place), lit one after the other with a hop, as myCar takes up each car's settings.
 */
@Composable
internal fun CarsIcon(color: Color, back: Color) {
    val clock = rememberInfiniteTransition(label = "cars").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3_600, easing = LinearEasing)), label = "cars",
    )
    Canvas(Modifier.fillMaxSize()) {
        inIconBox {
            val t = clock.value
            listOf(Triple(3f, 0f, 0.3f), Triple(25f, 0.5f, 0.78f)).forEach { (x, from, knobAt) ->
                // Lit for its half of the loop: in, held, out.
                val local = (t - from + 1f) % 1f
                val lit = when {
                    local < 0.12f -> FastOutSlowInEasing.transform(local / 0.12f)
                    local < 0.45f -> 1f
                    local < 0.57f -> 1f - FastOutSlowInEasing.transform((local - 0.45f) / 0.12f)
                    else -> 0f
                }
                val hop = -3f * sin(PI.toFloat() * (local / 0.12f).coerceIn(0f, 1f))
                // Its setting: a slider whose knob runs to the car's own place while it's lit.
                val y = 13f
                drawLine(color.copy(alpha = 0.35f + 0.35f * lit), Offset(x + 2f, y), Offset(x + 18f, y), 2.5f, StrokeCap.Round)
                val knob = x + 2f + 16f * (0.5f + (knobAt - 0.5f) * lit)
                drawCircle(color.copy(alpha = 0.5f + 0.5f * lit), 2.8f, Offset(knob, y))
                translate(x, 22f + hop) { car(color, back, lit) }
            }
        }
    }
}

/** A car seen from the side in a 20 by 13 box: filled when [lit], drawn in outline when not. */
private fun DrawScope.car(color: Color, back: Color, lit: Float) {
    val body = Path().apply {
        moveTo(1f, 10f)
        lineTo(1f, 7.5f)
        quadraticBezierTo(1f, 6f, 3f, 5.6f)
        lineTo(5f, 5.2f)
        lineTo(7.6f, 1.6f)
        quadraticBezierTo(8.2f, 1f, 9f, 1f)
        lineTo(13.4f, 1f)
        quadraticBezierTo(14.2f, 1f, 14.8f, 1.7f)
        lineTo(17.2f, 5.2f)
        quadraticBezierTo(19f, 5.6f, 19f, 7.5f)
        lineTo(19f, 10f)
        close()
    }
    drawPath(body, color.copy(alpha = lit))
    drawPath(body, color, style = Stroke(2.2f, join = StrokeJoin.Round))
    listOf(5.2f, 14.8f).forEach { wheel ->
        drawCircle(color, 2.6f, Offset(wheel, 10.5f))
        drawCircle(back, 1.1f, Offset(wheel, 10.5f))
    }
}

/**
 * Your dock: a car's screen whose bar goes round its edges (left, top, right, foot), then breaks into
 * bubbles scattered over it (Roger), which gather back into the bar on the left.
 */
@Composable
internal fun DockPlacesIcon(color: Color, back: Color) {
    val clock = rememberInfiniteTransition(label = "dock").animateFloat(
        0f, DOCK_STATES.size.toFloat(), infiniteRepeatable(tween(DOCK_STATES.size * 1_150, easing = LinearEasing)), label = "dock",
    )
    Canvas(Modifier.fillMaxSize()) {
        inIconBox {
            drawRoundRect(color, Offset(3f, 9f), Size(42f, 30f), CornerRadius(6f), style = Stroke(3.5f))
            val t = clock.value
            val i = t.toInt().coerceAtMost(DOCK_STATES.lastIndex)
            // Still for most of each step, then on to the next.
            val move = FastOutSlowInEasing.transform(((t - i - 0.55f) / 0.45f).coerceIn(0f, 1f))
            val a = DOCK_STATES[i]
            val b = DOCK_STATES[(i + 1) % DOCK_STATES.size]
            val bubbles = a.bubbles + (b.bubbles - a.bubbles) * move
            // The bar: from one edge to the next, or fading as it breaks into bubbles and back.
            val bar = when {
                a.bar != null && b.bar != null -> lerpRect(a.bar, b.bar, move)
                else -> a.bar ?: b.bar
            }
            if (bar != null && bubbles < 1f) {
                drawRoundRect(color.copy(alpha = 1f - bubbles), Offset(bar[0], bar[1]), Size(bar[2], bar[3]), CornerRadius(2.5f))
            }
            a.dots.forEachIndexed { k, from ->
                val at = lerp(from, b.dots[k], move)
                // A hole in the bar, a bubble out of it.
                val r = 1.5f + 2.3f * bubbles
                drawCircle(lerp(back, color, bubbles), r, at)
            }
        }
    }
}

private class DockState(val bar: FloatArray?, val dots: List<Offset>, val bubbles: Float)

private fun alongBar(bar: FloatArray, upright: Boolean): List<Offset> = List(4) { k ->
    if (upright) Offset(bar[0] + bar[2] / 2, bar[1] + 3.2f + k * (bar[3] - 6.4f) / 3)
    else Offset(bar[0] + 4.5f + k * (bar[2] - 9f) / 3, bar[1] + bar[3] / 2)
}

private val BAR_LEFT = floatArrayOf(7f, 13f, 6.5f, 22f)
private val BAR_TOP = floatArrayOf(7f, 13f, 34f, 6.5f)
private val BAR_RIGHT = floatArrayOf(34.5f, 13f, 6.5f, 22f)
private val BAR_FOOT = floatArrayOf(7f, 28.5f, 34f, 6.5f)

private val DOCK_STATES = listOf(
    DockState(BAR_LEFT, alongBar(BAR_LEFT, true), 0f),
    DockState(BAR_TOP, alongBar(BAR_TOP, false), 0f),
    DockState(BAR_RIGHT, alongBar(BAR_RIGHT, true), 0f),
    DockState(BAR_FOOT, alongBar(BAR_FOOT, false), 0f),
    // Roger: no bar, the bubbles where the driver put them; then back into the bar on the left.
    DockState(null, listOf(Offset(12f, 16f), Offset(35f, 17f), Offset(24f, 25f), Offset(14f, 32.5f)), 1f),
)

private fun lerpRect(a: FloatArray, b: FloatArray, f: Float) = FloatArray(4) { a[it] + (b[it] - a[it]) * f }

/**
 * The Jolly key: its sparkles, a tap now and then: the key squashes and springs back, turns once, and a
 * ring and eight sparks go out from it, as it does in the car.
 */
@Composable
internal fun JollyBadgeIcon(color: Color) {
    val clock = rememberInfiniteTransition(label = "jolly").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2_200, easing = LinearEasing)), label = "jolly",
    )
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            inIconBox {
                val t = (clock.value / 0.45f).coerceIn(0f, 1f)
                if (t in 0.001f..0.999f) {
                    val center = Offset(24f, 24f)
                    val grow = FastOutSlowInEasing.transform(t)
                    drawCircle(color.copy(alpha = 0.7f * (1f - t)), 14f + 12f * grow, center, style = Stroke(2.5f * (1f - t) + 0.5f))
                    repeat(8) { k ->
                        val angle = k / 8f * 2 * PI.toFloat() + 0.3f
                        val d = 16f + 9f * grow
                        drawCircle(color.copy(alpha = 1f - t), 1.8f * (1f - t) + 0.4f, center + Offset(cos(angle) * d, sin(angle) * d))
                    }
                }
            }
        }
        Icon(
            ImageVector.vectorResource(R.drawable.sym_auto_awesome), contentDescription = null, tint = color,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val t = clock.value
                // Pressed and back (the first fifth), one turn (to the first third), a pop.
                val squash = if (t < 0.2f) 1f - 0.18f * sin(PI.toFloat() * t / 0.2f) else 1f
                val pop = 1f + 0.22f * sin(PI.toFloat() * (t / 0.4f).coerceIn(0f, 1f))
                scaleX = squash * pop
                scaleY = squash * pop
                rotationZ = 360f * FastOutSlowInEasing.transform((t / 0.33f).coerceIn(0f, 1f))
            },
        )
    }
}

/**
 * Games: a pocket console, its screen showing a little hero that hops along, the two buttons pressed in
 * turn and the cross rocking, as a game is played.
 */
@Composable
internal fun GamesIcon(color: Color, back: Color) {
    val clock = rememberInfiniteTransition(label = "games").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing)), label = "games",
    )
    Canvas(Modifier.fillMaxSize()) {
        inIconBox {
            val t = clock.value
            drawRoundRect(color, Offset(11f, 3f), Size(26f, 42f), CornerRadius(4.5f), style = Stroke(3.2f))
            drawRoundRect(color.copy(alpha = 0.22f), Offset(15f, 7.5f), Size(18f, 14f), CornerRadius(1.5f))
            // The hero: there and back across the screen, hopping twice each way.
            val across = if (t < 0.5f) t * 2f else 2f - t * 2f
            val hop = abs(sin(2 * PI.toFloat() * t * 2f)) * 4f
            drawRoundRect(color, Offset(17f + 10f * across, 15.5f - hop), Size(4f, 4f), CornerRadius(1f))
            drawLine(color.copy(alpha = 0.6f), Offset(16f, 19.8f), Offset(32f, 19.8f), 1.2f)
            // The cross, rocking to the side the hero goes.
            val tilt = if (t < 0.5f) 1f else -1f
            val press = 0.6f * sin(PI.toFloat() * ((t * 2f) % 1f))
            translate(tilt * press, 0f) {
                drawRoundRect(color, Offset(15.2f, 30.3f), Size(9.6f, 3.4f), CornerRadius(1f))
                drawRoundRect(color, Offset(18.3f, 27.2f), Size(3.4f, 9.6f), CornerRadius(1f))
            }
            // The buttons, pressed one after the other.
            listOf(Offset(32.5f, 29.5f) to 0f, Offset(28.3f, 33.2f) to 0.5f).forEach { (at, lag) ->
                val down = ((t + lag) % 1f).let { if (it < 0.18f) sin(PI.toFloat() * it / 0.18f) else 0f }
                drawCircle(color, 2.5f - 0.6f * down, at)
                if (down > 0.2f) drawCircle(back.copy(alpha = 0.5f * down), 1.1f, at)
            }
        }
    }
}

/**
 * A call in a bubble: over a car's screen, the call's pill (the caller's photo, the time running, the red
 * button) held and carried to another corner, then back, as a finger moves it; the photo pulses.
 */
@Composable
internal fun CallBubbleIcon(color: Color, back: Color) {
    val clock = rememberInfiniteTransition(label = "call").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing)), label = "call",
    )
    Canvas(Modifier.fillMaxSize()) {
        inIconBox {
            drawRoundRect(color, Offset(3f, 9f), Size(42f, 30f), CornerRadius(6f), style = Stroke(3.5f))
            val t = clock.value
            val (where, carry) = when {
                t < 0.3f -> 0f to 0f
                t < 0.5f -> (t - 0.3f) / 0.2f to (t - 0.3f) / 0.2f
                t < 0.8f -> 1f to 0f
                else -> (1f - (t - 0.8f) / 0.2f) to (t - 0.8f) / 0.2f
            }
            val at = lerp(Offset(11f, 13f), Offset(16f, 27f), FastOutSlowInEasing.transform(where))
            val held = 1f + 0.14f * sin(PI * carry).toFloat()
            scale(held, held, at + Offset(11f, 4.5f)) {
                drawRoundRect(color, at, Size(22f, 9f), CornerRadius(4.5f))
                val photo = at + Offset(4.5f, 4.5f)
                val pulse = (t * 3f) % 1f
                drawCircle(back.copy(alpha = 0.5f * (1f - pulse)), 2.6f + 2f * pulse, photo, style = Stroke(1f))
                drawCircle(back, 2.6f, photo)
                // The time, running.
                drawLine(back.copy(alpha = 0.7f), at + Offset(8.6f, 4.5f), at + Offset(8.6f + 5f * (0.5f + 0.5f * sin(2 * PI.toFloat() * t)), 4.5f), 1.6f, StrokeCap.Round)
                // The button that hangs up.
                drawCircle(back, 2.6f, at + Offset(17.5f, 4.5f))
                drawLine(color, at + Offset(16.2f, 4.9f), at + Offset(18.8f, 4.9f), 1.3f, StrokeCap.Round)
            }
        }
    }
}

/**
 * Cinema for other apps: a link flies in from outside along a curve, lands on the car's screen, and the
 * screen lights up with the play mark, as a video sent from another app opens in Cinema.
 */
@Composable
internal fun CinemaShareIcon(color: Color) {
    val clock = rememberInfiniteTransition(label = "share").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2_800, easing = LinearEasing)), label = "share",
    )
    Canvas(Modifier.fillMaxSize()) {
        inIconBox {
            val t = clock.value
            val fly = FastOutSlowInEasing.transform((t / 0.4f).coerceIn(0f, 1f))
            val playing = ((t - 0.4f) / 0.15f).coerceIn(0f, 1f) * (1f - ((t - 0.9f) / 0.1f).coerceIn(0f, 1f))
            drawRoundRect(color.copy(alpha = 0.18f * playing), Offset(9f, 7f), Size(34f, 24f), CornerRadius(4f))
            drawRoundRect(color, Offset(9f, 7f), Size(34f, 24f), CornerRadius(4f), style = Stroke(3.2f))
            drawLine(color, Offset(20f, 35f), Offset(32f, 35f), 3f, StrokeCap.Round)
            // The play mark, popping as the video starts.
            val pop = 1f + 0.3f * sin(PI.toFloat() * ((t - 0.4f) / 0.2f).coerceIn(0f, 1f))
            scale(pop * (0.6f + 0.4f * playing), pop * (0.6f + 0.4f * playing), Offset(26f, 19f)) {
                val play = Path().apply {
                    moveTo(23f, 13.5f)
                    lineTo(31f, 19f)
                    lineTo(23f, 24.5f)
                    close()
                }
                drawPath(play, color.copy(alpha = 0.35f + 0.65f * playing))
            }
            // The link on its way: from the bottom left corner, a short trail behind it.
            if (t < 0.42f) {
                fun on(f: Float): Offset {
                    val a = Offset(3f, 45f)
                    val c = Offset(4f, 20f)
                    val b = Offset(25f, 19f)
                    val u = 1f - f
                    return a * (u * u) + c * (2 * u * f) + b * (f * f)
                }
                repeat(4) { k ->
                    val f = (fly - k * 0.07f).coerceAtLeast(0f)
                    drawCircle(color.copy(alpha = 1f - k * 0.25f), 3f - k * 0.5f, on(f))
                }
            }
        }
    }
}

/**
 * A new look: myCar's icon on a raised panel, turning over now and then to show its next style: filled,
 * in outline, light, and Roger's with the crossbones behind the lock.
 */
@Composable
internal fun LookIcon(color: Color, back: Color) {
    val clock = rememberInfiniteTransition(label = "look").animateFloat(
        0f, 4f, infiniteRepeatable(tween(4 * 1_300, easing = LinearEasing)), label = "look",
    )
    Canvas(Modifier.fillMaxSize()) {
        inIconBox {
            val t = clock.value
            val style = t.toInt() % 4
            val f = t - t.toInt()
            // Turning over in the last part of each step: the next style shows from the middle of the turn.
            val turn = ((f - 0.75f) / 0.25f).coerceIn(0f, 1f)
            val shown = if (turn < 0.5f) style else (style + 1) % 4
            // Never flat: at the middle of the turn a thin edge, as a card's, not a scale of nearly nothing
            // (the strokes under it squeezed to a hair; the CI's emulator went away twice on this page).
            val width = abs(cos(PI.toFloat() * turn)).coerceAtLeast(0.08f)
            // The panel under it, raised: a soft shadow below.
            drawRoundRect(color.copy(alpha = 0.18f), Offset(9f, 11f), Size(30f, 30f), CornerRadius(9f))
            scale(width, 1f, Offset(24f, 24f)) {
                val box = Offset(10f, 8f)
                val boxSize = Size(28f, 28f)
                val r = CornerRadius(8f)
                when (shown) {
                    0 -> drawRoundRect(color, box, boxSize, r)
                    1 -> drawRoundRect(color, box, boxSize, r, style = Stroke(2.6f))
                    2 -> drawRoundRect(color.copy(alpha = 0.35f), box, boxSize, r)
                    else -> drawRoundRect(color, box, boxSize, r)
                }
                val ink = if (shown == 0 || shown == 3) back else color
                if (shown == 3) {
                    // Roger: the crossbones behind the lock.
                    drawLine(ink.copy(alpha = 0.8f), Offset(15f, 14f), Offset(33f, 31f), 2.2f, StrokeCap.Round)
                    drawLine(ink.copy(alpha = 0.8f), Offset(33f, 14f), Offset(15f, 31f), 2.2f, StrokeCap.Round)
                }
                lock(ink, Offset(24f, 22f))
            }
        }
    }
}

/** myCar's padlock, its body's top middle at [at]. */
private fun DrawScope.lock(color: Color, at: Offset) {
    drawArc(color, 180f, 180f, false, at + Offset(-4f, -6.5f), Size(8f, 10f), style = Stroke(2.4f))
    drawRoundRect(color, at + Offset(-6f, -1.5f), Size(12f, 9.5f), CornerRadius(2f))
}
