package io.github.sirionero.mycar.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.BubbleSetting
import io.github.sirionero.mycar.car.DockDiagram
import io.github.sirionero.mycar.car.DockPlace
import io.github.sirionero.mycar.car.DockSetting

/**
 * Where the car's dock goes, from the phone: the same pictures as in the car's Settings, on the same
 * key, so a choice here moves the dock on the car screen at once. The four edges in a row, the bubbles
 * under them with what they do, and the way to put the bubbles back where they start.
 */
@Composable
internal fun DockPlaceSection() {
    val current by DockSetting.place.collectAsState()
    SettingsSection(stringResource(R.string.car_dock_place), footer = stringResource(R.string.car_dock_place_detail)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DockPlace.entries.filter { it.bar }.forEach { place ->
                Column(
                    Modifier.weight(1f).placeTile(place, current).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Picture(place, current, Modifier.fillMaxWidth(), 56.dp)
                    Label(place, current, TextAlign.Center, small = true)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp).placeTile(DockPlace.BUBBLES, current).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Picture(DockPlace.BUBBLES, current, Modifier.width(88.dp), 56.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Label(DockPlace.BUBBLES, current, TextAlign.Start)
                Text(
                    stringResource(R.string.car_dock_bubbles_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (current == DockPlace.BUBBLES && BubbleSetting.spots.isNotEmpty()) {
            SettingsDivider()
            SettingsRow(stringResource(R.string.car_dock_bubbles_reset), Modifier.clickable { BubbleSetting.reset() })
        }
    }
}

private fun Modifier.placeTile(place: DockPlace, current: DockPlace): Modifier =
    clip(RoundedCornerShape(12.dp)).selectable(place == current, role = Role.RadioButton) { DockSetting.set(place) }

@Composable
private fun Picture(place: DockPlace, current: DockPlace, modifier: Modifier, height: Dp) {
    val chosen = place == current
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .height(height)
            .border(if (chosen) 3.dp else 1.dp, if (chosen) scheme.primary else scheme.outlineVariant, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        DockDiagram(place, if (chosen) scheme.primary else scheme.onSurfaceVariant, Modifier.size(width = 56.dp, height = 36.dp))
    }
}

@Composable
private fun Label(place: DockPlace, current: DockPlace, align: TextAlign, small: Boolean = false) {
    val chosen = place == current
    Text(
        stringResource(place.label),
        // Four in a row on a narrow phone: "Izquierda" whole.
        style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
