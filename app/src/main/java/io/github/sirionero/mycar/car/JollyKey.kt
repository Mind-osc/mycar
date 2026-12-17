package io.github.sirionero.mycar.car

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import io.github.sirionero.mycar.car.design.GlassTile
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * The Jolly key's flourish when tapped, about 650 ms: the tile squashes and springs back a touch
 * bigger, its picture turns once and pops, a flash of light crosses it, a ring of its colour spreads
 * out and fades, and eight sparks fly off. Only the draw phase reads it (graphicsLayer and
 * drawWithContent), so the dock doesn't compose again for each frame; at rest nothing is drawn.
 * Each new tap plays it from the start.
 */
@Stable
internal class JollyFlourish {
    /** 0 at rest, then 0 → 1 over a flourish. */
    internal val time = Animatable(0f)
    internal val squash = Animatable(1f)

    suspend fun play() = coroutineScope {
        launch {
            squash.snapTo(1f)
            squash.animateTo(
                1f,
                keyframes {
                    durationMillis = SQUASH_MS
                    0.84f at 90 using FastOutLinearInEasing
                    1.14f at 250 using LinearOutSlowInEasing
                    0.95f at 400 using FastOutSlowInEasing
                    1.02f at 500 using FastOutSlowInEasing
                },
            )
        }
        time.snapTo(0f)
        time.animateTo(1f, tween(FLOURISH_MS, easing = LinearEasing))
        time.snapTo(0f)
    }

    private companion object {
        const val SQUASH_MS = 580
        const val FLOURISH_MS = 650
    }
}

/**
 * The Jolly key's tile, in the driver's colour and picture (see JollyLook), squashing and turning with
 * [flourish] when there is one. The ring and the sparks reach past the tile: [jollyBurst] draws them
 * in the room around it, outside the dock slot's clip.
 */
@Composable
internal fun JollyTile(look: JollyLook, size: Dp, glyphSize: Dp, flourish: JollyFlourish? = null, modifier: Modifier = Modifier) {
    GlassTile(
        Color(look.color.argb),
        look.glyph.drawable,
        size,
        modifier = if (flourish == null) modifier else modifier.graphicsLayer {
            val s = flourish.squash.value
            scaleX = s
            scaleY = s
        },
        glyphSize = glyphSize,
        glyphModifier = if (flourish == null) Modifier else Modifier.graphicsLayer {
            val t = flourish.time.value
            // One turn, quick then settling, done by three quarters of the way.
            rotationZ = 360f * FastOutSlowInEasing.transform((t / 0.75f).coerceIn(0f, 1f))
            val pop = 1f + 0.3f * sin(PI.toFloat() * (t / 0.55f).coerceIn(0f, 1f))
            scaleX = pop
            scaleY = pop
        },
    )
}

/**
 * The flourish's light around a [tile]-sized key in the middle of this element: the flash over the key,
 * the ring spreading from its outline and the sparks flying off, in [color]'s light. [round] for a bubble's key.
 */
internal fun Modifier.jollyBurst(flourish: JollyFlourish, color: Color, tile: Dp, round: Boolean = false): Modifier = drawWithContent {
    drawContent()
    val t = flourish.time.value
    if (t <= 0f || t >= 1f) return@drawWithContent
    val side = tile.toPx()
    val c = Offset(size.width / 2, size.height / 2)
    val light = lerp(color, Color.White, 0.55f)
    val out = 1f - (1f - t).pow(3)
    // The flash: the key lit up for a moment, as if it caught the light.
    if (t < 0.35f) {
        val a = 0.45f * (1f - t / 0.35f)
        drawRoundRect(Color.White.copy(alpha = a), Offset(c.x - side / 2, c.y - side / 2), Size(side, side), CornerRadius(side * (if (round) 0.5f else 0.22f)))
    }
    // The ring: the key's outline growing and thinning as it fades.
    val grow = side / 2 + SPREAD * side * out
    drawRoundRect(
        light.copy(alpha = 0.8f * (1f - t).pow(1.5f)),
        Offset(c.x - grow, c.y - grow),
        Size(grow * 2, grow * 2),
        CornerRadius(grow * (if (round) 1f else 0.44f)),
        style = Stroke(width = side * (0.06f * (1f - t) + 0.015f)),
    )
    // The sparks: eight, every other one white, flying off between the ring's corners.
    val fly = side * (0.42f + FLY * out)
    val dot = side * 0.075f * (1f - t * 0.85f)
    val alpha = (1f - t).pow(1.2f)
    for (i in 0 until SPARKS) {
        val angle = (i * 360f / SPARKS + 22.5f) * PI.toFloat() / 180f
        val far = if (i % 2 == 0) fly else fly * 0.86f
        drawCircle(
            (if (i % 2 == 0) Color.White else light).copy(alpha = alpha),
            radius = dot,
            center = Offset(c.x + cos(angle) * far, c.y + sin(angle) * far),
        )
    }
}

/** The ring reaches this much of the key's side past its outline, the sparks this much past its middle. */
private const val SPREAD = 0.3f
private const val FLY = 0.46f
private const val SPARKS = 8
