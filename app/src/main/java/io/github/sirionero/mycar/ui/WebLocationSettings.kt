package io.github.sirionero.mycar.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.WebLocation
import io.github.sirionero.mycar.car.WebLocationRule

/**
 * In the phone's Cinema settings, under the sites: each site the driver allowed the phone's location on
 * the car's screen (WebLocation), with a button that takes it back. Nothing when there's none.
 */
@Composable
internal fun WebLocationRows() {
    val context = LocalContext.current
    remember { WebLocation.load(context) }
    val allowed by WebLocation.allowed.collectAsState()
    allowed.orEmpty().sorted().forEach { origin ->
        val host = WebLocationRule.hostOf(origin)
        SettingsDivider()
        SettingsRow(
            host,
            subtitle = stringResource(R.string.web_location_allowed),
            icon = Icons.Filled.LocationOn,
            trailing = {
                IconButton(onClick = { WebLocation.forget(context, origin) }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.web_location_forget, host))
                }
            },
        )
    }
}
