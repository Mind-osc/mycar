package io.github.sirionero.mycar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.games.GameSession

/**
 * On the phone's Home while a game is on the car's screen: "Control on phone", a tap from its keys,
 * alone and big. Nothing otherwise.
 */
@Composable
internal fun GameOnCarCard() {
    val running by GameSession.current.collectAsStateWithLifecycle()
    val game = running?.takeIf { it.onCar && it.problem == null } ?: return
    val context = LocalContext.current
    Spacer(Modifier.height(16.dp))
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.games_on_car_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(game.game.title, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { GameActivity.openControllerHere(context, game.game.id) }, modifier = Modifier.padding(top = 4.dp)) {
                Icon(ImageVector.vectorResource(R.drawable.sym_smartphone), null, Modifier.size(18.dp))
                Text(stringResource(R.string.games_phone_keys), Modifier.padding(start = 8.dp))
            }
        }
    }
}
