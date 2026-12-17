package io.github.sirionero.mycar.car

import android.text.SpannableString
import android.text.Spanned
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Distance
import androidx.car.app.model.DistanceSpan
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.navigation.model.PlaceListNavigationTemplate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.car.design.MyCarCarTheme
import io.github.sirionero.mycar.car.design.MyCarSize

/**
 * Debug only, for CarPreviewActivity's --ez mapStart true: a map app's first screen as Vela opens with
 * its places in a real car (a list over the map), over a stand-in map, drawn by the real chrome and
 * folded by the real rule ("Map suggestions at start", --ez mapSuggestions false): the emulator's Vela
 * has no places to suggest and opens on the map alone. What the driver taps goes in the log.
 */
@Composable
internal fun MapStartPreview() {
    val context = LocalContext.current.applicationContext
    remember(context) { CarServices.init(context) }
    val template = remember { suggestions() }
    val start = remember { MapStart() }
    val suggestionsOn by MapSuggestionsSetting.on.collectAsState()
    val foldedNow = remember(start, template) { start.see(template) }
    val fold = CardFold(folded = foldedNow && !start.opened && !suggestionsOn, open = {
        MyCarLog.i("preview: suggestions opened")
        start.open()
    })
    MyCarLog.i("preview: suggestions ${if (fold.folded) "folded" else "shown"}")
    MyCarCarTheme(dark = true) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().background(Color.Black)) {
            Spacer(Modifier.width(MyCarSize.DockWidth).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow))
            Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFFDDE3E8))) {
                Text("Map", Modifier.align(Alignment.Center), color = Color(0xFF7A8794))
                CompositionLocalProvider(LocalCardFold provides fold) {
                    TemplateChrome(template, Modifier.fillMaxSize())
                }
            }
        }
    }
}

private fun suggestions(): PlaceListNavigationTemplate {
    // A list of places wants a distance on every row (the library checks): a span over the first character.
    fun place(name: String, km: Double, detail: String): Row {
        val text = SpannableString("  · $detail")
        text.setSpan(DistanceSpan.create(Distance.create(km, Distance.UNIT_KILOMETERS)), 0, 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        return Row.Builder()
            .setTitle(name)
            .addText(text)
            .setOnClickListener { MyCarLog.i("preview: place \"$name\"") }
            .build()
    }
    val list = ItemList.Builder()
        .addItem(place("Home", 6.2, "Via Torino 12"))
        .addItem(place("Work", 9.8, "Viale Monza 140"))
        .addItem(place("Castello Sforzesco", 2.4, "Piazza Castello"))
        .addItem(place("Fuel", 0.8, "Corso Sempione 3"))
        .build()
    return PlaceListNavigationTemplate.Builder()
        .setTitle("Suggestions")
        .setItemList(list)
        .setActionStrip(
            ActionStrip.Builder()
                .addAction(Action.Builder().setIcon(CarIcon.APP_ICON).setOnClickListener { MyCarLog.i("preview: search") }.build())
                .build(),
        )
        .build()
}
