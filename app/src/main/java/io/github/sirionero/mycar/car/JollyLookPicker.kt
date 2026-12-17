package io.github.sirionero.mycar.car

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.design.AppIconShape

/**
 * The Jolly key's colour and picture, picked with a tap each: the colours as round swatches, the
 * pictures as the key itself in its colour, the ones it has now ringed. The same in the car's chooser
 * (under the kinds, [item] a finger's width) and in the phone's window, on the same settings, so
 * either shows a change at once. [onChosen] after each choice (the phone's preview plays the flourish).
 */
@Composable
internal fun JollyLookChoices(item: Dp, gap: Dp, onChosen: () -> Unit = {}) {
    val look by JollySetting.look.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Text(stringResource(R.string.jolly_look_color), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Grid(JollyColor.entries, item, gap) { color ->
            Swatch(color, look.color == color, item) {
                JollySetting.setColor(color)
                onChosen()
            }
        }
        Text(stringResource(R.string.jolly_look_icon), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Grid(JollyGlyph.entries, item, gap) { glyph ->
            GlyphChoice(look.copy(glyph = glyph), look.glyph == glyph, item) {
                JollySetting.setGlyph(glyph)
                onChosen()
            }
        }
    }
}

/** [items] in rows as wide as there's room for, [item] square each, [gap] apart. */
@Composable
private fun <T> Grid(items: List<T>, item: Dp, gap: Dp, content: @Composable (T) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + gap) / (item + gap)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { content(it) } }
            }
        }
    }
}

/** A colour as a round swatch, the key's light and shade on it; the one chosen ringed, with a tick. */
@Composable
private fun Swatch(color: JollyColor, chosen: Boolean, item: Dp, onClick: () -> Unit) {
    val c = Color(color.argb)
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(item)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = chosen }
            .then(if (chosen) Modifier.border(3.dp, ring, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(item * 0.72f)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(lerp(c, Color.White, 0.2f), lerp(c, Color.Black, 0.12f))))
                // A black swatch on the dark theme still has an edge.
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (chosen) Icon(painterResource(R.drawable.sym_check), contentDescription = null, tint = Color.White, modifier = Modifier.size(item * 0.4f))
        }
    }
}

/** A picture as the key would show it, in its colour; the one chosen ringed. */
@Composable
private fun GlyphChoice(look: JollyLook, chosen: Boolean, item: Dp, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(item)
            .clip(AppIconShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = chosen }
            .then(if (chosen) Modifier.border(3.dp, ring, AppIconShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val tile = item - 12.dp
        JollyTile(look, tile, tile * 0.56f)
    }
}
