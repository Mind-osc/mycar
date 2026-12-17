package io.github.sirionero.mycar.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarProfileRulesTest {

    private fun car(
        id: String,
        seen: Long = 0,
        own: Boolean = false,
        values: Map<String, String> = emptyMap(),
    ) = CarProfileRules.Car(id, "bt:$id", "Car $id", false, seen, own, values)

    @Test fun theModelAndYearFirst() =
        assertEquals("Tayron 2025", CarProfileRules.nameFor("VW BT 4567", "Tayron", "2025", "VW", "MIB3", "MIB"))

    @Test fun aYearAlreadyInTheModelOnce() =
        assertEquals("Golf 2019", CarProfileRules.nameFor(null, "Golf 2019", "2019", "", "", ""))

    @Test fun noYearThatIsntOne() =
        assertEquals("Outback", CarProfileRules.nameFor(null, "Outback", "0", "", "", ""))

    @Test fun theBluetoothNameWithoutAModel() =
        assertEquals("VW BT 4567", CarProfileRules.nameFor("VW BT 4567", " ", "2025", "VW", "MIB3", "MIB"))

    @Test fun theHeadUnitWithoutEither() =
        assertEquals("Denso Car", CarProfileRules.nameFor(null, "", "", "Denso", "Car", "Unit"))

    @Test fun theSameMakerAndModelOnce() =
        assertEquals("ZLink", CarProfileRules.nameFor("", "", "", "ZLink", "ZLink", ""))

    @Test fun nothingAtAll() = assertEquals("", CarProfileRules.nameFor(null, "", "", "", "", ""))

    @Test fun theIdHasNoColons() {
        val id = CarProfileRules.idFor("bt:AA:BB:CC:DD:EE:FF")
        assertEquals(16, id.length)
        assertTrue(id.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(id, CarProfileRules.idFor("bt:AA:BB:CC:DD:EE:FF"))
        assertNotEquals(id, CarProfileRules.idFor("bt:AA:BB:CC:DD:EE:00"))
    }

    @Test fun ownValuesOnlyWithOwnSettingsOn() {
        val values = mapOf("car_scale" to "1.25")
        assertEquals("1.25", CarProfileRules.valueFor(car("a", own = true, values = values), "car_scale"))
        assertNull(CarProfileRules.valueFor(car("a", own = false, values = values), "car_scale"))
        assertNull(CarProfileRules.valueFor(null, "car_scale"))
    }

    /** A setting the car has no value for is at its default for the car: never every car's. */
    @Test fun unsetIsTheDefaultNotEveryCars() {
        val golf = car("a", own = true, values = mapOf("car_scale" to "1.25"))
        assertTrue(CarProfileRules.owns(golf, "car_wallpaper"))
        assertNull(CarProfileRules.valueFor(golf, "car_wallpaper"))
    }

    @Test fun withoutOwnSettingsEveryCarsDecide() {
        assertTrue(!CarProfileRules.owns(car("a", own = false), "car_scale"))
        assertTrue(!CarProfileRules.owns(null, "car_scale"))
        assertTrue(!CarProfileRules.owns(car("a", own = true), "car_assistant"))
    }

    /** Turned on, a car takes every car's settings as stored, and none of the driver's own. */
    @Test fun theCopyTakesTheCarSettingsOnly() =
        assertEquals(
            mapOf("car_scale" to "1.5", "car_wallpaper" to "waves"),
            CarProfileRules.snapshot(mapOf("car_scale" to "1.5", "car_wallpaper" to "waves", "car_assistant" to "gemini", "startup_url" to "x")),
        )

    /** The driver's settings stay every car's even if a value was ever stored. */
    @Test fun notACarSetting() =
        assertNull(CarProfileRules.valueFor(car("a", own = true, values = mapOf("car_assistant" to "x")), "car_assistant"))

    @Test fun theRouteIsKeptElsewhere() = assertTrue("car_audio_route" !in CarProfileRules.PER_CAR)

    @Test fun readFromTheStoredKeys() {
        val entries = mapOf<String, Any>(
            "key.a1" to "bt:AA", "name.a1" to "Golf", "seen.a1" to 10L, "own.a1" to true,
            "v.a1.car_scale" to "1.25", "v.a1.car_home_pages" to "",
            "key.b2" to "hu:x|y", "name.b2" to "Tayron", "named.b2" to true, "seen.b2" to 20L,
            "v.b2.car_wallpaper" to "mycar",
        )
        val cars = CarProfileRules.parse(entries)
        assertEquals(listOf("b2", "a1"), cars.map { it.id })
        val golf = cars[1]
        assertEquals("bt:AA", golf.key)
        assertTrue(golf.own)
        assertEquals(mapOf("car_scale" to "1.25", "car_home_pages" to ""), golf.values)
        val tayron = cars[0]
        assertTrue(tayron.named)
        assertTrue(!tayron.own)
        assertEquals(mapOf("car_wallpaper" to "mycar"), tayron.values)
    }

    @Test fun forgetEveryKeyOfOneCar() {
        val entries = mapOf<String, Any>(
            "key.a1" to "bt:AA", "name.a1" to "Golf", "seen.a1" to 10L, "own.a1" to true, "v.a1.car_scale" to "1.25",
            "key.a12" to "bt:BB", "v.a12.car_scale" to "1",
        )
        assertEquals(
            setOf("key.a1", "name.a1", "seen.a1", "own.a1", "v.a1.car_scale"),
            CarProfileRules.keysOf(entries, "a1").toSet(),
        )
    }

    @Test fun keepUpToTheLimit() {
        val cars = (1..5).map { car("c$it", seen = it.toLong()) }
        assertEquals(emptyList<CarProfileRules.Car>(), CarProfileRules.toForget(cars, keep = null, max = 5))
    }

    @Test fun theLongestUnseenGo() {
        val cars = (1..6).map { car("c$it", seen = it.toLong()) }
        assertEquals(listOf("c1"), CarProfileRules.toForget(cars, keep = null, max = 5).map { it.id })
    }

    @Test fun neverOneWithItsOwnSettingsNorTheConnectedOne() {
        val cars = listOf(car("c1", 1, own = true), car("c2", 2), car("c3", 3), car("c4", 4))
        assertEquals(listOf("c3"), CarProfileRules.toForget(cars, keep = "c2", max = 3).map { it.id })
    }
}
