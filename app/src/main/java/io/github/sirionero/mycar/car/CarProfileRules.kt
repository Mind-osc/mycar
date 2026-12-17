package io.github.sirionero.mycar.car

import java.security.MessageDigest

/**
 * Car profiles without Android: which settings a car can keep for itself, how a car is named, and
 * how its profile is stored (see [CarProfiles]).
 *
 * A car with settings of its own keeps a whole copy of them: taken from every car's when they are
 * turned on, then changed only for it. A change for every car never reaches it (the driver's wish:
 * "general settings can't change a car's own"); a setting it has no value for is the setting's default.
 */
object CarProfileRules {

    /**
     * The settings that can be a car's own: what its screen looks like and shows, and how the sound
     * reaches it. The car audio route is kept for each car anyway ([io.github.sirionero.mycar.audio.CarRoutes]).
     * The rest (the voice assistant, language, accounts, units, the warnings once seen) is the
     * driver's, in every car.
     */
    val PER_CAR: Set<String> = setOf(
        "car_scale", "car_player_size", "car_open_on_connect", "car_night_mode", "car_app_theme",
        "car_ui_theme", "car_autoplay", "car_radio_first", "car_speak_directions", "car_bluetooth_warning",
        "car_player_title", "car_pinned_apps", "car_app_order", "car_app_grid", "car_wallpaper",
        "car_side_pane", "car_mini_player", "car_mini_player_at", "car_call_pill_at", "car_video_cover",
        "car_hidden_apps", "car_jolly", "car_jolly_shown", "car_jolly_color", "car_jolly_icon",
        "car_home_pages", "car_dock_place", "car_dock_bubbles", "car_map_suggestions",
    )

    /** The setting a car's page in My cars shows beside its audio route. */
    const val RADIO_FIRST = "car_radio_first"

    /** Cars remembered at most; past that the longest unseen without settings of their own go. */
    const val MAX_CARS = 20

    data class Car(
        val id: String,
        /** The car as [io.github.sirionero.mycar.audio.CarRoutes.keyFor] knows it. */
        val key: String,
        /** Blank when the car said nothing that names it. */
        val name: String,
        /** Renamed by the driver: the car's own name no longer replaces it. */
        val named: Boolean,
        val seen: Long,
        val own: Boolean,
        val values: Map<String, String>,
    )

    /** A short id for the car's key, usable inside a preference key (a Bluetooth address has colons). */
    fun idFor(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(8).joinToString("") { "%02x".format(it) }

    /**
     * What the car is called, until the driver names it: its model as it says it (with the year), or
     * its Bluetooth name, or its head unit's maker and model, or the head unit's name.
     */
    fun nameFor(
        bluetoothName: String?,
        carModel: String,
        carYear: String,
        headUnitMake: String,
        headUnitModel: String,
        headUnitName: String,
    ): String {
        val model = carModel.trim()
        val year = carYear.trim().takeIf { it.length == 4 && it.all(Char::isDigit) }
        if (model.isNotEmpty()) return if (year != null && !model.contains(year)) "$model $year" else model
        bluetoothName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val unit = listOf(headUnitMake.trim(), headUnitModel.trim()).filter { it.isNotEmpty() }.distinct().joinToString(" ")
        if (unit.isNotEmpty()) return unit
        return headUnitName.trim()
    }

    /** Whether [car] decides the setting [key] itself, with its own value or the setting's default. */
    fun owns(car: Car?, key: String): Boolean = car != null && car.own && key in PER_CAR

    /** The setting [key] for [car]: its own value; null for every car's (or, if it [owns] it, the default). */
    fun valueFor(car: Car?, key: String): String? = if (owns(car, key)) car!!.values[key] else null

    /**
     * The values a car takes when its own settings are turned on: every car's, as they are now
     * ([everyCar]: the stored ones; a setting not stored is at its default, and stays so for the car).
     */
    fun snapshot(everyCar: Map<String, String>): Map<String, String> = everyCar.filterKeys { it in PER_CAR }

    // Stored keys, one preference each, in their own file: "key.<id>", "name.<id>" and so on.
    fun keyKey(id: String) = "key.$id"
    fun nameKey(id: String) = "name.$id"
    fun namedKey(id: String) = "named.$id"
    fun seenKey(id: String) = "seen.$id"
    fun ownKey(id: String) = "own.$id"
    fun valueKey(id: String, setting: String) = "v.$id.$setting"

    /** The cars in a profile file's entries, the last one seen first. */
    fun parse(entries: Map<String, *>): List<Car> {
        val ids = entries.keys.filter { it.startsWith("key.") }.map { it.removePrefix("key.") }
        return ids.mapNotNull { id ->
            val key = entries[keyKey(id)] as? String ?: return@mapNotNull null
            val prefix = "v.$id."
            Car(
                id = id,
                key = key,
                name = entries[nameKey(id)] as? String ?: "",
                named = entries[namedKey(id)] as? Boolean ?: false,
                seen = (entries[seenKey(id)] as? Long) ?: 0L,
                own = entries[ownKey(id)] as? Boolean ?: false,
                values = entries.entries
                    .filter { it.key.startsWith(prefix) && it.value is String }
                    .associate { it.key.removePrefix(prefix) to it.value as String },
            )
        }.sortedByDescending { it.seen }
    }

    /** Every stored key of the car [id], to forget it. */
    fun keysOf(entries: Map<String, *>, id: String): List<String> =
        entries.keys.filter { it == keyKey(id) || it == nameKey(id) || it == namedKey(id) || it == seenKey(id) || it == ownKey(id) || it.startsWith("v.$id.") }

    /**
     * The cars to forget so that at most [max] stay: the longest unseen first, never one with
     * settings of its own (the driver set those up) or the one connected now ([keep]).
     */
    fun toForget(cars: List<Car>, keep: String?, max: Int = MAX_CARS): List<Car> {
        if (cars.size <= max) return emptyList()
        return cars.filter { !it.own && it.id != keep }.sortedBy { it.seen }.take(cars.size - max)
    }
}
