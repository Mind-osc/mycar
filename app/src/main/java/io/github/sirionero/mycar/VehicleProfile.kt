package io.github.sirionero.mycar

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Pixels of the video frame the car UI keeps clear on each side (the frame is painted, just not used). */
data class Insets(val top: Int = 0, val bottom: Int = 0, val left: Int = 0, val right: Int = 0) {
    companion object { val NONE = Insets() }
}

/**
 * Per-vehicle display tuning. Head units disagree about how they crop, offset and scale the
 * projected frame, so nothing here is applied unless a profile matches the connected unit.
 *
 * Profiles live in `vehicles.json` in the app's external files dir, so they can be edited and
 * pushed with adb without a rebuild:
 *
 *   adb push vehicles.json /sdcard/Android/data/io.github.sirionero.mycar/files/vehicles.json
 *
 * A profile matches when every key in [match] equals the head unit's value (case-insensitive);
 * keys it leaves out match anything. The first matching profile wins.
 */
data class VehicleProfile(
    val name: String,
    val match: Map<String, String>,
    /** Preferred video resolution, e.g. "800x480". Null keeps the default choice. */
    val resolution: String?,
    /** Null when the file gives none: the car's own margins apply. All 0 means no margins at all. */
    val insets: Insets?,
    /** Where the car crops its width and height margins off the frame (see [Crop]). */
    val cropX: Crop = Crop.CENTER,
    val cropY: Crop = Crop.CENTER,
)

object VehicleProfiles {

    private const val FILE = "vehicles.json"

    private val DEFAULT_JSON = """
        {
          "_comment": "Per-vehicle display tuning. match keys: headUnitName, carModel, carYear, headUnitMake, headUnitModel (see the log line 'head unit: ...'). insets are pixels of the video frame to keep clear.",
          "vehicles": [
            {
              "name": "2018 Dodge Challenger (Uconnect 4)",
              "match": { "carModel": "Dodge Challenger", "headUnitName": "Uconnect" },
              "resolution": "800x480",
              "insets": { "top": 30, "bottom": 30, "left": 0, "right": 0 }
            }
          ]
        }
    """.trimIndent()

    /**
     * Cars myCar knows without a file, after the file's own profiles so an edited one wins. The
     * 2024 Ford Transit's SYNC 4.0 cuts its whole width margin off the right (see [Crop]).
     */
    val BUILT_IN = listOf(
        VehicleProfile(
            name = "Ford SYNC 4.0",
            match = mapOf("headUnitMake" to "Ford", "headUnitModel" to "SYNC 4.0"),
            resolution = null,
            insets = null,
            cropX = Crop.END,
        ),
    )

    /** Reads the file, writing the default one first if there is none so there is something to edit. */
    fun load(context: Context): List<VehicleProfile> {
        val file = context.getExternalFilesDir(null)?.let { File(it, FILE) } ?: return BUILT_IN
        if (!file.isFile) runCatching { file.writeText(DEFAULT_JSON) }
        return runCatching { parse(file.readText()) }
            .onFailure { MyCarLog.e("could not read $FILE - ignoring vehicle profiles", it) }
            .getOrDefault(emptyList()) + BUILT_IN
    }

    /**
     * Writes [insets] and the crop into the profile called [name], adding it with [match] when the
     * file has none by that name (a built-in profile, or a car no profile matched).
     */
    fun saveFit(context: Context, name: String, insets: Insets, cropX: Crop, cropY: Crop, match: Map<String, String>): Boolean {
        val file = context.getExternalFilesDir(null)?.let { File(it, FILE) } ?: return false
        return runCatching {
            if (!file.isFile) file.writeText(DEFAULT_JSON)
            val root = JSONObject(file.readText())
            val vehicles = root.optJSONArray("vehicles") ?: JSONArray().also { root.put("vehicles", it) }
            var entry: JSONObject? = null
            for (i in 0 until vehicles.length()) {
                val v = vehicles.getJSONObject(i)
                if (v.optString("name") == name) entry = v
            }
            if (entry == null) {
                if (match.isEmpty()) return@runCatching false
                entry = JSONObject().put("name", name).put("match", JSONObject(match))
                vehicles.put(entry)
            }
            entry.put(
                "insets",
                JSONObject()
                    .put("top", insets.top).put("bottom", insets.bottom)
                    .put("left", insets.left).put("right", insets.right),
            )
            entry.put("crop", JSONObject().put("x", cropX.key).put("y", cropY.key))
            file.writeText(root.toString(2))
            true
        }.onFailure { MyCarLog.e("could not save the screen fit to $FILE", it) }.getOrDefault(false)
    }

    /** Writes [insets] into the profile called [name] in the file, leaving everything else as it was. */
    fun saveInsets(context: Context, name: String, insets: Insets): Boolean {
        val file = context.getExternalFilesDir(null)?.let { File(it, FILE) } ?: return false
        return runCatching {
            val root = JSONObject(file.readText())
            val vehicles = root.getJSONArray("vehicles")
            var found = false
            for (i in 0 until vehicles.length()) {
                val v = vehicles.getJSONObject(i)
                if (v.optString("name") == name) {
                    v.put(
                        "insets",
                        JSONObject()
                            .put("top", insets.top).put("bottom", insets.bottom)
                            .put("left", insets.left).put("right", insets.right),
                    )
                    found = true
                }
            }
            if (found) file.writeText(root.toString(2))
            found
        }.onFailure { MyCarLog.e("could not save insets to $FILE", it) }.getOrDefault(false)
    }

    fun parse(json: String): List<VehicleProfile> {
        val vehicles: JSONArray = JSONObject(json).optJSONArray("vehicles") ?: return emptyList()
        return (0 until vehicles.length()).map { i ->
            val v = vehicles.getJSONObject(i)
            val match = v.optJSONObject("match")?.let { m -> m.keys().asSequence().associateWith { m.getString(it) } }
                ?: emptyMap()
            val ins = v.optJSONObject("insets")
            VehicleProfile(
                name = v.optString("name", "vehicle $i"),
                match = match,
                resolution = v.optString("resolution").ifEmpty { null },
                insets = ins?.let { Insets(it.optInt("top"), it.optInt("bottom"), it.optInt("left"), it.optInt("right")) },
                cropX = Crop.of(v.optJSONObject("crop")?.optString("x")),
                cropY = Crop.of(v.optJSONObject("crop")?.optString("y")),
            )
        }
    }

    fun find(profiles: List<VehicleProfile>, info: ServiceDiscovery.HeadUnitInfo): VehicleProfile? {
        val values = mapOf(
            "headUnitName" to info.headUnitName,
            "carModel" to info.carModel,
            "carYear" to info.carYear,
            "headUnitMake" to info.headUnitMake,
            "headUnitModel" to info.headUnitModel,
        )
        return profiles.firstOrNull { p ->
            p.match.isNotEmpty() && p.match.all { (k, want) -> values[k].equals(want, ignoreCase = true) }
        }
    }
}
