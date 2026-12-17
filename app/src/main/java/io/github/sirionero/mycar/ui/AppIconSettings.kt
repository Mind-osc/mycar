package io.github.sirionero.mycar.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.SessionService

/**
 * Settings > General: myCar's icon in the phone's launcher (AppIcons). A row with the icon now, and a
 * window with each icon as the launcher draws it - the phone's own icon shape - to pick one. Not while
 * myCar is with the car: the launcher entry changes under the screen holding the drive, and that's a
 * risk not worth a new icon.
 */
@Composable
internal fun AppIconSection() {
    val context = LocalContext.current
    var current by remember { mutableStateOf(AppIcons.current(context)) }
    var open by remember { mutableStateOf(false) }
    val driving = SessionService.running
    SettingsSection(stringResource(R.string.settings_app_icon_title)) {
        SettingsRow(
            stringResource(current.label),
            if (driving) Modifier else Modifier.clickable { open = true },
            subtitle = if (driving) stringResource(R.string.settings_app_icon_after_drive) else null,
            trailing = { IconPicture(current, 40.dp) },
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.settings_app_icon_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppIcon.entries.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { icon ->
                                IconChoice(icon, icon == current) {
                                    if (icon != current && !SessionService.running) {
                                        AppIcons.set(context, icon)
                                        current = icon
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.settings_app_icon_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.common_done)) } },
        )
    }
}

/** One icon to pick: as the launcher draws it, its name under it, ringed when it's the one in use. */
@Composable
private fun IconChoice(icon: AppIcon, chosen: Boolean, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .width(84.dp)
            .selectable(chosen, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconPicture(
            icon,
            60.dp,
            if (chosen) Modifier.border(3.dp, ring, RoundedCornerShape(18.dp)).padding(5.dp) else Modifier.padding(5.dp),
        )
        Text(
            stringResource(icon.label),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            color = if (chosen) ring else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * [icon] as the launcher shows it: Android draws an adaptive icon in the phone's own shape (circle,
 * squircle...). [size] with [modifier]'s padding inside it.
 */
@Composable
private fun IconPicture(icon: AppIcon, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bitmap: ImageBitmap? = remember(icon, px) {
        runCatching { context.getDrawable(icon.icon)?.toBitmap(px, px)?.asImageBitmap() }.getOrNull()
    }
    val inner = Modifier.size(size).then(modifier)
    bitmap?.let { Image(it, contentDescription = null, modifier = inner) }
}
