package io.github.sirionero.mycar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.JollyFlourish
import io.github.sirionero.mycar.car.JollyLookChoices
import io.github.sirionero.mycar.car.JollySetting
import io.github.sirionero.mycar.car.JollyTile
import io.github.sirionero.mycar.car.jollyBurst
import kotlinx.coroutines.launch

/**
 * The Jolly key's look from the phone: a row with the key as it looks now, and a tap opens the window
 * with the key big at the top - its flourish, as in the car, on each choice and on a tap - and the
 * colours and pictures under it (JollyLookChoices, the car's own).
 */
@Composable
internal fun JollyLookRow() {
    val look by JollySetting.look.collectAsState()
    var open by remember { mutableStateOf(false) }
    SettingsRow(
        stringResource(R.string.jolly_look),
        Modifier.clickable { open = true },
        subtitle = stringResource(R.string.settings_jolly_look_detail, stringResource(R.string.jolly_name)),
        trailing = { JollyTile(look, 40.dp, 22.dp) },
    )
    if (open) JollyLookDialog { open = false }
}

@Composable
private fun JollyLookDialog(onDismiss: () -> Unit) {
    val look by JollySetting.look.collectAsState()
    val flourish = remember { JollyFlourish() }
    val scope = rememberCoroutineScope()
    val play: () -> Unit = { scope.launch { flourish.play() } }
    // Once as it opens, so the driver sees what a tap in the car does.
    LaunchedEffect(Unit) { flourish.play() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.jolly_look)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(128.dp).jollyBurst(flourish, Color(look.color.argb), PREVIEW),
                    contentAlignment = Alignment.Center,
                ) {
                    JollyTile(look, PREVIEW, PREVIEW * 0.56f, flourish, Modifier.clickable(onClick = play))
                }
                JollyLookChoices(item = 44.dp, gap = 8.dp, onChosen = play)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } },
    )
}

private val PREVIEW = 72.dp
