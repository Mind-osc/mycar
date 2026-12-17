package io.github.sirionero.mycar.car

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import io.github.sirionero.mycar.MyCarLog
import io.github.sirionero.mycar.ServiceDiscovery
import io.github.sirionero.mycar.audio.CarRoutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The cars myCar has been in, and the settings each keeps for itself. A car with its own settings on
 * gets them from the moment it says who it is; one without follows every car's settings, as before.
 *
 * The settings in use stay where they always were ([io.github.sirionero.mycar.AppSettings], read into
 * [CarSettings] and the choices beside it): while a car with its own settings is "active" (the drive's
 * car, or the car being edited on the phone with no drive under way), AppSettings reads and writes
 * that car's values for the settings in [CarProfileRules.PER_CAR], and the rest are every car's. When
 * the active car changes, the car settings are read again ([CarSettings.reloadForCar]).
 */
object CarProfiles {

    private const val PREFS = "mycar_car_profiles"
    private var app: Context? = null

    private val carsFlow = MutableStateFlow<List<CarProfileRules.Car>>(emptyList())
    val cars: StateFlow<List<CarProfileRules.Car>> = carsFlow.asStateFlow()

    /** The id of the drive's car, while one is connected. */
    private val driveFlow = MutableStateFlow<String?>(null)
    val drive: StateFlow<String?> = driveFlow.asStateFlow()

    /** The car whose settings the phone is editing, with no drive under way. */
    private val editingFlow = MutableStateFlow<String?>(null)
    val editing: StateFlow<String?> = editingFlow.asStateFlow()

    /** The car whose own settings are in use, if any. */
    @Volatile private var active: CarProfileRules.Car? = null
    private val activeFlow = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = activeFlow.asStateFlow()

    private val lock = Any()

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        load()
    }

    fun car(id: String?): CarProfileRules.Car? = id?.let { wanted -> carsFlow.value.firstOrNull { it.id == wanted } }

    /**
     * The drive's car said who it is (before its music channel opens, with the screen still to
     * come): remembered, with its name, and its own settings in use if it has them.
     */
    fun connected(info: ServiceDiscovery.HeadUnitInfo, bluetoothAddress: String?) {
        val prefs = prefs() ?: return
        val key = CarRoutes.keyFor(info, bluetoothAddress)
        val id = CarProfileRules.idFor(key)
        val name = CarProfileRules.nameFor(
            bluetoothName(bluetoothAddress), info.carModel, info.carYear,
            info.headUnitMake, info.headUnitModel, info.headUnitName,
        )
        synchronized(lock) {
            val edit = prefs.edit()
                .putString(CarProfileRules.keyKey(id), key)
                .putLong(CarProfileRules.seenKey(id), System.currentTimeMillis())
            if (!prefs.getBoolean(CarProfileRules.namedKey(id), false) && name.isNotEmpty()) {
                edit.putString(CarProfileRules.nameKey(id), name)
            }
            edit.apply()
            load()
            val all = prefs.all
            val gone = CarProfileRules.toForget(carsFlow.value, keep = id)
            if (gone.isNotEmpty()) {
                val trim = prefs.edit()
                gone.forEach { car -> CarProfileRules.keysOf(all, car.id).forEach(trim::remove) }
                trim.apply()
                load()
            }
            driveFlow.value = id
            editingFlow.value = null
        }
        val own = car(id)?.own == true
        MyCarLog.i("car profile: ${if (own) "this car has settings of its own" else "this car follows every car's settings"}")
        settle()
    }

    /**
     * Debug builds only, for the CI's phone shots (`--es fakeCars "Golf 2019,Tayron 2025"`): cars as if
     * driven once, the last named first in the list. Nothing if myCar already remembers a car.
     */
    fun seedForPreview(names: List<String>) {
        if (!io.github.sirionero.mycar.BuildConfig.DEBUG || carsFlow.value.isNotEmpty()) return
        names.map { it.trim() }.filter { it.isNotEmpty() }.forEach { name ->
            connected(ServiceDiscovery.HeadUnitInfo("", name, "", "", ""), null)
            disconnected()
        }
    }

    /** The drive's car went away: every car's settings again. */
    fun disconnected() {
        if (driveFlow.value == null) return
        driveFlow.value = null
        settle()
    }

    /**
     * The phone edits the settings of the car [id] (null: every car's), when no drive is under way:
     * during a drive the settings in use are the drive's car's. False if that's why it can't.
     */
    fun edit(id: String?): Boolean {
        val drive = driveFlow.value
        if (id != null && drive != null && id != drive) return false
        editingFlow.value = if (drive != null) null else id
        settle()
        return true
    }

    /**
     * Whether the car [id] keeps settings of its own. Turned on the first time, the car takes a copy of
     * every car's settings and audio route as they are, and from then on changes for every car don't
     * reach it. Off, its own values stay, for when it's on again.
     */
    fun setOwn(id: String, on: Boolean) {
        val prefs = prefs() ?: return
        val car = car(id) ?: return
        synchronized(lock) {
            val edit = prefs.edit().putBoolean(CarProfileRules.ownKey(id), on)
            if (on && car.values.isEmpty()) copyEveryCar(edit, id)
            edit.apply()
            load()
        }
        if (on && CarRoutes.routeFor(car.key) == null) CarRoutes.keepFor(car.key, CarSettings.everyCarRoute())
        if (!on && editingFlow.value == id) editingFlow.value = null
        settle(force = on && active?.id == id)
    }

    private fun copyEveryCar(edit: android.content.SharedPreferences.Editor, id: String) {
        val context = app ?: return
        CarProfileRules.snapshot(io.github.sirionero.mycar.AppSettings.everyCarValues(context, CarProfileRules.PER_CAR))
            .forEach { (key, value) -> edit.putString(CarProfileRules.valueKey(id, key), value) }
    }

    fun rename(id: String, name: String) {
        val prefs = prefs() ?: return
        val trimmed = name.trim()
        synchronized(lock) {
            if (trimmed.isEmpty()) {
                prefs.edit().remove(CarProfileRules.nameKey(id)).putBoolean(CarProfileRules.namedKey(id), false).apply()
            } else {
                prefs.edit().putString(CarProfileRules.nameKey(id), trimmed).putBoolean(CarProfileRules.namedKey(id), true).apply()
            }
            load()
        }
    }

    /** Forgets the car [id]: its name, its own settings and its audio route. Not the drive's car. */
    fun forget(id: String) {
        if (id == driveFlow.value) return
        val prefs = prefs() ?: return
        val key = car(id)?.key
        synchronized(lock) {
            val edit = prefs.edit()
            CarProfileRules.keysOf(prefs.all, id).forEach(edit::remove)
            edit.apply()
            load()
        }
        key?.let(CarRoutes::forget)
        if (editingFlow.value == id) editingFlow.value = null
        settle()
    }

    /** Starts the car [id] again from every car's settings: its own become a fresh copy of them. */
    fun copyEveryCarAgain(id: String) {
        val prefs = prefs() ?: return
        val car = car(id) ?: return
        synchronized(lock) {
            val edit = prefs.edit()
            prefs.all.keys.filter { it.startsWith("v.$id.") }.forEach(edit::remove)
            copyEveryCar(edit, id)
            edit.apply()
            load()
        }
        CarRoutes.keepFor(car.key, CarSettings.everyCarRoute())
        if (active?.id == id) settle(force = true)
    }

    /** The keys ([CarRoutes]) of the cars with settings of their own. */
    fun ownKeys(): Set<String> = carsFlow.value.filter { it.own }.map { it.key }.toSet()

    /** The car [id]'s own value for [key] (null: the setting's default, if it has settings of its own). */
    fun valueOf(id: String, key: String): String? = CarProfileRules.valueFor(car(id), key)

    /** Sets the car [id]'s own value for [key], whether or not it's the active car. */
    fun putFor(id: String, key: String, value: String) {
        if (key !in CarProfileRules.PER_CAR) return
        val prefs = prefs() ?: return
        synchronized(lock) {
            prefs.edit().putString(CarProfileRules.valueKey(id, key), value).apply()
            load()
        }
        if (active?.id == id) settle(force = true)
    }

    /** For AppSettings: whether the active car decides [key] itself (its own value, or the default). */
    fun owns(key: String): Boolean = CarProfileRules.owns(active, key)

    /** For AppSettings: the active car's own value for [key] (null: the default, if it [owns] it). */
    fun read(key: String): String? = CarProfileRules.valueFor(active, key)

    /** For AppSettings: keeps [value] as the active car's own; false when it's every car's. */
    fun write(key: String, value: String): Boolean {
        if (key !in CarProfileRules.PER_CAR) return false
        val car = active ?: return false
        val prefs = prefs() ?: return false
        synchronized(lock) {
            prefs.edit().putString(CarProfileRules.valueKey(car.id, key), value).apply()
            active = car.copy(values = car.values + (key to value))
            carsFlow.value = carsFlow.value.map { if (it.id == car.id) it.copy(values = it.values + (key to value)) else it }
        }
        return true
    }

    /** Puts in use the settings of the car that should be active now, and reads them again if they changed. */
    private fun settle(force: Boolean = false) {
        val id = driveFlow.value ?: editingFlow.value
        val car = car(id)?.takeIf { it.own }
        val changed = car?.id != active?.id
        active = car
        activeFlow.value = car?.id
        if (changed || force) CarSettings.reloadForCar()
    }

    private fun load() {
        val prefs = prefs() ?: return
        carsFlow.value = CarProfileRules.parse(prefs.all)
        // The same car with its values as stored; whether it stays active is for settle() to say.
        active = active?.let { current -> carsFlow.value.firstOrNull { it.id == current.id } ?: current.copy(own = false) }
    }

    @SuppressLint("MissingPermission")
    private fun bluetoothName(address: String?): String? {
        val context = app ?: return null
        if (address.isNullOrBlank() || !BluetoothAdapter.checkBluetoothAddress(address.uppercase())) return null
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return null
        return runCatching { adapter.getRemoteDevice(address.uppercase()).let { it.alias ?: it.name } }.getOrNull()
    }

    private fun prefs() = app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
