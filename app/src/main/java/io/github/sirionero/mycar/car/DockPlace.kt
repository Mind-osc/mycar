package io.github.sirionero.mycar.car

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import io.github.sirionero.mycar.AppSettings
import io.github.sirionero.mycar.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where the dock goes on the car's screen: down its left (as always, the default) or its right, or
 * across its top or its foot. Each car with settings of its own keeps its own (see [CarProfiles]).
 */
enum class DockPlace(val id: String, val label: Int) {
    LEFT("left", R.string.car_dock_place_left),
    RIGHT("right", R.string.car_dock_place_right),
    TOP("top", R.string.car_dock_place_top),
    BOTTOM("bottom", R.string.car_dock_place_bottom),

    /** No bar: each of its buttons a bubble over the screen, where the driver puts it (see [DockBubbles]). */
    BUBBLES("bubbles", R.string.car_dock_place_bubbles),
    ;

    /** Down a side, a column; across the top or the foot, a row. */
    val upright: Boolean get() = this == LEFT || this == RIGHT

    /** A bar along an edge, which the screen goes beside (bubbles float over it). */
    val bar: Boolean get() = this != BUBBLES

    companion object {
        /** A place this version doesn't know is the left, as before. */
        fun byId(id: String?): DockPlace = entries.firstOrNull { it.id == id } ?: LEFT
    }
}

/** The dock's place, on its key (one of the car's own settings, [CarProfileRules.PER_CAR]). */
internal object DockSetting {
    const val KEY = "car_dock_place"
    private var app: Context? = null
    private val placeFlow = MutableStateFlow(DockPlace.LEFT)
    val place: StateFlow<DockPlace> = placeFlow.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext.also { this.app = it }
        placeFlow.value = DockPlace.byId(AppSettings.getString(app, KEY, DockPlace.LEFT.id))
    }

    fun set(place: DockPlace) {
        val was = placeFlow.value
        placeFlow.value = place
        app?.let { AppSettings.putString(it, KEY, place.id) }
        // Roger over a bar: its welcome plays the next time the car shows its dashboards (see RogerIntro);
        // a bar again, and it no longer waits.
        if (place == DockPlace.BUBBLES && was.bar) RogerIntro.arm(was) else if (place.bar) RogerIntro.done()
    }
}

/**
 * The dock and the screen beside it, the dock on its [place]. One layout for every place, with the
 * dock and the screen always in the same order: moving the dock only moves them, so the screen (and
 * Home under it, with the map's surface) stays as it is.
 */
@Composable
internal fun DockBeside(place: DockPlace, dock: @Composable () -> Unit, screen: @Composable () -> Unit) {
    Layout(contents = listOf(dock, screen)) { (docks, screens), constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        if (place.upright) {
            val d = docks.map { it.measure(Constraints(minWidth = 0, maxWidth = w, minHeight = h, maxHeight = h)) }
            val dockW = d.maxOfOrNull { it.width } ?: 0
            val s = screens.map { it.measure(Constraints.fixed((w - dockW).coerceAtLeast(0), h)) }
            layout(w, h) {
                val right = place == DockPlace.RIGHT
                d.forEach { it.place(if (right) w - dockW else 0, 0) }
                s.forEach { it.place(if (right) 0 else dockW, 0) }
            }
        } else {
            val d = docks.map { it.measure(Constraints(minWidth = w, maxWidth = w, minHeight = 0, maxHeight = h)) }
            val dockH = d.maxOfOrNull { it.height } ?: 0
            val s = screens.map { it.measure(Constraints.fixed(w, (h - dockH).coerceAtLeast(0))) }
            layout(w, h) {
                val bottom = place == DockPlace.BOTTOM
                d.forEach { it.place(0, if (bottom) h - dockH else 0) }
                s.forEach { it.place(0, if (bottom) 0 else dockH) }
            }
        }
    }
}

/**
 * A small picture of a car screen with the dock on [place]: the screen's outline, the dock as a bar
 * in [color] with three apps cut out of it. Used by the choice in the car and on the phone.
 */
@Composable
internal fun DockDiagram(place: DockPlace, color: Color, modifier: Modifier) {
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val stroke = 1.5f * density
        val corner = CornerRadius(4f * density)
        val inset = stroke / 2
        drawRoundRect(color.copy(alpha = 0.16f), Offset(inset, inset), Size(size.width - stroke, size.height - stroke), corner)
        drawRoundRect(color.copy(alpha = 0.55f), Offset(inset, inset), Size(size.width - stroke, size.height - stroke), corner, style = Stroke(stroke))
        val bar = size.minDimension * 0.30f
        val (topLeft, barSize) = when (place) {
            DockPlace.LEFT -> Offset.Zero to Size(bar, size.height)
            DockPlace.RIGHT -> Offset(size.width - bar, 0f) to Size(bar, size.height)
            DockPlace.TOP -> Offset.Zero to Size(size.width, bar)
            DockPlace.BOTTOM, DockPlace.BUBBLES -> Offset(0f, size.height - bar) to Size(size.width, bar)
        }
        if (place == DockPlace.BUBBLES) {
            // Bubbles scattered over the screen: two down the left as the dock was, the others moved.
            val r = size.minDimension * 0.11f
            listOf(0.14f to 0.25f, 0.14f to 0.55f, 0.52f to 0.30f, 0.80f to 0.72f, 0.14f to 0.80f).forEach { (fx, fy) ->
                drawCircle(color, r, Offset(size.width * fx, size.height * fy))
            }
            return@Canvas
        }
        drawRoundRect(color, topLeft, barSize, corner)
        // Three apps in the bar, cut out so they show whatever the picture is drawn on.
        val dot = bar * 0.17f
        repeat(3) { i ->
            val along = (i + 1) / 4.5f
            val center = if (place.upright) {
                Offset(topLeft.x + bar / 2, size.height * along)
            } else {
                Offset(size.width * along, topLeft.y + bar / 2)
            }
            drawCircle(Color.Black, dot, center, blendMode = BlendMode.Clear)
        }
    }
}
