package io.github.sirionero.mycar.car

import android.content.Context
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.PlaceListMapTemplate
import androidx.car.app.model.SectionedItemTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapTemplate
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.PlaceListNavigationTemplate
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.sirionero.mycar.AppSettings
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.R
import io.github.sirionero.mycar.car.theme.GsButton
import io.github.sirionero.mycar.car.theme.GsColors
import io.github.sirionero.mycar.car.theme.gsShape
import io.github.sirionero.mycar.host.CarAppConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.WeakHashMap

/**
 * "Map suggestions at start" (key `car_map_suggestions`, one of the car's own settings): on, as it always
 * was, the map app opens with whatever it shows first, Vela its list of places; off, that first list over
 * the map is folded away behind a "Suggestions" button and the map has the whole screen (see [StartFold]).
 */
object MapSuggestionsSetting {
    private const val KEY = "car_map_suggestions"
    private var app: Context? = null
    private val onFlow = MutableStateFlow(true)
    val on: StateFlow<Boolean> = onFlow

    fun init(context: Context) {
        val app = context.applicationContext.also { this.app = it }
        onFlow.value = AppSettings.getString(app, KEY, "true") == "true"
    }

    fun setOn(on: Boolean) {
        onFlow.value = on
        app?.let { AppSettings.putString(it, KEY, on.toString()) }
    }
}

/** What a map app's screen is, for [StartFold]: a list over the map counts as its suggestions. */
internal fun startKind(template: Template?): StartFold.Kind = when (template) {
    null -> StartFold.Kind.NONE
    is PlaceListNavigationTemplate, is PlaceListMapTemplate -> StartFold.Kind.SUGGESTIONS
    is MapTemplate -> if (template.pane == null && template.itemList != null) StartFold.Kind.SUGGESTIONS else StartFold.Kind.OTHER
    is MapWithContentTemplate -> when (template.contentTemplate) {
        is ListTemplate, is GridTemplate, is SectionedItemTemplate -> StartFold.Kind.SUGGESTIONS
        else -> StartFold.Kind.OTHER
    }
    else -> StartFold.Kind.OTHER
}

/**
 * One app connection's start, wherever its screen is drawn (Home's map, the app on its own screen): the
 * same app opened full screen from the grid keeps what the driver did with its card on Home.
 */
internal class MapStart {
    private val fold = StartFold()

    /** Read while composing: opening the card recomposes the screen that shows it. */
    var opened by mutableStateOf(false)
        private set

    private var said: StartFold.Kind? = null

    /** The app's screen now: true while its card stays folded (the setting aside). */
    fun see(template: Template?): Boolean {
        val kind = startKind(template)
        // What the app opens with, in the log while the start lasts: a map app that opens its suggestions some
        // other way (a place with Start, a message) shows here, with its template's name.
        if (!fold.over && kind != said && kind != StartFold.Kind.NONE) {
            said = kind
            val content = (template as? MapWithContentTemplate)?.contentTemplate?.javaClass?.simpleName?.let { "/$it" }.orEmpty()
            MyCarLog.i("host: map start: ${template?.javaClass?.simpleName}$content counts as ${kind.name.lowercase()}")
        }
        return fold.see(kind)
    }

    fun open() {
        fold.open()
        opened = true
    }

    companion object {
        private val starts = WeakHashMap<CarAppConnection, MapStart>()

        fun of(connection: CarAppConnection): MapStart = synchronized(starts) { starts.getOrPut(connection) { MapStart() } }
    }
}

/** Whether the map's card is folded away, and how the driver opens it. */
internal data class CardFold(val folded: Boolean = false, val open: () -> Unit = {})

internal val LocalCardFold = compositionLocalOf { CardFold() }

/** In place of the folded card: one button, where the card's top would be, that brings it back. */
@Composable
internal fun FoldedCardButton(open: () -> Unit, modifier: Modifier = Modifier) {
    // Raised off the map like the card it stands for.
    ChromeSurface(modifier, shape = gsShape(), shadowElevation = 8.dp) {
        GsButton(
            onClick = open,
            colors = GsColors(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.List, null, Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.car_map_suggestions_open), style = MaterialTheme.typography.titleMedium)
        }
    }
}
