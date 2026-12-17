package io.github.sirionero.mycar.car

import androidx.annotation.DrawableRes
import io.github.sirionero.mycar.R

/**
 * The Jolly key's colour, saved by [id]: the tile's colour before the glass's light and shade
 * (GlassTile). Violet is the key as it always was.
 */
internal enum class JollyColor(val id: String, val argb: Long) {
    VIOLET("violet", 0xFFA855F7),
    INDIGO("indigo", 0xFF6C63FF),
    BLUE("blue", 0xFF3D8BFF),
    CYAN("cyan", 0xFF22B8E0),
    TEAL("teal", 0xFF14B8A6),
    GREEN("green", 0xFF32C45E),
    AMBER("amber", 0xFFFFB020),
    ORANGE("orange", 0xFFFF7A1A),
    RED("red", 0xFFFF4D45),
    PINK("pink", 0xFFEC4899),
    GRAPHITE("graphite", 0xFF6B6B72),
    BLACK("black", 0xFF1C1C1E),
}

/**
 * The Jolly key's picture, saved by [id] (the Material Symbols name): white on the tile. The sparkles
 * are the key as it always was. Not the microphone: the assistant's key is just under it.
 */
internal enum class JollyGlyph(val id: String, @DrawableRes val drawable: Int) {
    SPARKLES("auto_awesome", R.drawable.sym_auto_awesome),
    BOLT("bolt", R.drawable.sym_bolt),
    STAR("star", R.drawable.sym_star),
    HEART("favorite", R.drawable.sym_favorite_fill),
    ROCKET("rocket_launch", R.drawable.sym_rocket_launch),
    HOME("home", R.drawable.sym_home),
    GARAGE("garage", R.drawable.sym_garage),
    KEY("key", R.drawable.sym_key),
    LIGHT("lightbulb", R.drawable.sym_lightbulb),
    CALL("call", R.drawable.sym_call),
    NAVIGATION("navigation", R.drawable.sym_navigation),
    MUSIC("music_note", R.drawable.sym_music_note),
    COFFEE("local_cafe", R.drawable.sym_local_cafe),
    PETS("pets", R.drawable.sym_pets),
    GAMES("sports_esports", R.drawable.sym_sports_esports),
    FIRE("local_fire_department", R.drawable.sym_local_fire_department),
    DIAMOND("diamond", R.drawable.sym_diamond),
    FLAG("flag", R.drawable.sym_flag),
    SAILING("sailing", R.drawable.sym_sailing),
    ANCHOR("anchor", R.drawable.sym_anchor),
    SKULL("skull", R.drawable.sym_skull),
}

/** How the Jolly key looks: its colour and its picture. */
internal data class JollyLook(val color: JollyColor = JollyColor.VIOLET, val glyph: JollyGlyph = JollyGlyph.SPARKLES)

internal object JollyLooks {
    /** The colour saved as [id]; one this version doesn't know (or none) is the key as it always was. */
    fun color(id: String?): JollyColor = JollyColor.entries.find { it.id == id } ?: JollyColor.VIOLET

    /** The picture saved as [id]; one this version doesn't know (or none) is the sparkles. */
    fun glyph(id: String?): JollyGlyph = JollyGlyph.entries.find { it.id == id } ?: JollyGlyph.SPARKLES
}
