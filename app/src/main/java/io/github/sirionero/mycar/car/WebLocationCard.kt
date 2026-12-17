package io.github.sirionero.mycar.car

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.design.MyCarSpace
import io.github.sirionero.mycar.car.theme.GsButton
import io.github.sirionero.mycar.car.theme.GsTone
import kotlinx.coroutines.delay

/**
 * A page in the car asks for the phone's location (WebLocation): the driver answers on the car's screen,
 * with the site's host to check it by. "Allow" lets that site have it from then on (taken back in the
 * phone's Cinema settings); "Not now", the car's Back, a tap beside the card or no answer in two minutes
 * is a no for half an hour.
 */
@Composable
internal fun WebLocationCard() {
    val asked by WebLocation.asked.collectAsState()
    val ask = asked ?: return
    val context = LocalContext.current
    LaunchedEffect(ask) {
        delay(WebLocationRule.ASK_MS)
        WebLocation.answer(context, ask, allow = false)
    }
    CardBackKey(CardBack::webLocation) { WebLocation.answer(context, ask, allow = false) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = { WebLocation.answer(context, ask, allow = false) },
        ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            // Taps on the card stay on it, off the scrim's "Not now".
            onClick = {},
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(MyCarSpace.L).widthIn(max = CARD_WIDTH).fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(MyCarSpace.XXL),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.web_location_ask),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    ask.host,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MyCarSpace.L)) {
                    GsButton(
                        onClick = { WebLocation.answer(context, ask, allow = false) },
                        tone = GsTone.Outline,
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) {
                        Text(stringResource(R.string.common_not_now), style = MaterialTheme.typography.titleMedium)
                    }
                    GsButton(onClick = { WebLocation.answer(context, ask, allow = true) }, modifier = Modifier.weight(1f).height(56.dp)) {
                        Text(stringResource(R.string.common_allow), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** As wide as a question and its two buttons need: on a wide screen, not across the whole of it. */
private val CARD_WIDTH = 600.dp
