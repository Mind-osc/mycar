package io.github.sirionero.mycar.car

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.theme.GsButton
import io.github.sirionero.mycar.car.theme.GsColors
import io.github.sirionero.mycar.car.theme.GsIconBox
import io.github.sirionero.mycar.car.theme.GsTone

/**
 * In the car's Settings: where the dock goes, each place as a little picture of the screen with its
 * name under it, bubbles last. A tap moves the dock at once, and the screen goes on as it was.
 */
@Composable
internal fun DockPlacePicker() {
    val current by DockSetting.place.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.car_dock_place), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        var width by remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
        val places = DockPlace.entries
        val roomy = width == 0 || with(density) { (width.toDp() - 12.dp * (places.size - 1)) / places.size } >= ROOMY_PLACE
        Row(
            Modifier.fillMaxWidth().onSizeChanged { width = it.width }.then(if (roomy) Modifier else Modifier.horizontalScroll(rememberScrollState())),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            places.forEach { place ->
                val on = place == current
                val scheme = MaterialTheme.colorScheme
                GsIconBox(
                    onClick = { DockSetting.set(place) },
                    modifier = (if (roomy) Modifier.weight(1f) else Modifier.widthIn(min = ROOMY_PLACE)).height(96.dp),
                    colors = if (on) GsColors(scheme.primaryContainer, scheme.onPrimaryContainer)
                    else GsColors(scheme.surfaceContainerHigh, scheme.onSurface),
                    latched = on,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DockDiagram(place, LocalContentColor.current, Modifier.size(width = 64.dp, height = 40.dp))
                        Text(
                            stringResource(place.label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        // As bubbles: how they move, and the way back to where they start.
        if (current == DockPlace.BUBBLES) {
            Text(
                stringResource(R.string.car_dock_bubbles_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (BubbleSetting.spots.isNotEmpty()) {
                GsButton(onClick = BubbleSetting::reset, tone = GsTone.Tonal, modifier = Modifier.height(56.dp)) {
                    Text(stringResource(R.string.car_dock_bubbles_reset), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** The narrowest a place gets before the row scrolls instead. */
private val ROOMY_PLACE = 104.dp
