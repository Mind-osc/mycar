package io.github.sirionero.mycar.car

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import io.github.sirionero.mycar.R

/**
 * At the top of the car's Settings, during a drive: whether this car keeps settings of its own
 * (CarProfiles), so what the driver changes below stays with it. Nothing without a car (the preview).
 */
@Composable
internal fun ThisCarSettings() {
    val drive by CarProfiles.drive.collectAsState()
    val cars by CarProfiles.cars.collectAsState()
    val car = cars.firstOrNull { it.id == drive } ?: return
    ChoiceRow(
        stringResource(R.string.car_settings_this_car),
        listOf(false to stringResource(R.string.car_settings_this_car_all), true to stringResource(R.string.car_settings_this_car_own)),
        car.own,
    ) { CarProfiles.setOwn(car.id, it) }
    if (car.own) {
        Text(
            stringResource(R.string.car_settings_this_car_note, car.name.ifEmpty { stringResource(R.string.cars_unnamed) }),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
