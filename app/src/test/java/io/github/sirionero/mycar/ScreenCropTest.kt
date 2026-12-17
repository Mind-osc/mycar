package io.github.sirionero.mycar

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenCropTest {

    @Test
    fun centerSplitsTheMarginAsBefore() {
        assertEquals(Insets(top = 210, bottom = 211, left = 294, right = 294), Crop.insets(588, 421, Crop.CENTER, Crop.CENTER))
    }

    @Test
    fun fordCutsTheWidthOffTheRight() {
        // Ford Transit 2024, SYNC 4.0: 1920x1080, margin 588x421, taps x 2..1330.
        val insets = Crop.insets(588, 421, Crop.END, Crop.CENTER)
        assertEquals(0, insets.left)
        assertEquals(588, insets.right)
        assertEquals(210, insets.top)
        assertEquals(0, Crop.END.start(588))
    }

    @Test
    fun noneKeepsTheWholeFrame() {
        assertEquals(Insets.NONE, Crop.insets(588, 421, Crop.NONE, Crop.NONE))
    }

    @Test
    fun theFordIsKnownWithoutAFile() {
        val ford = ServiceDiscovery.HeadUnitInfo("Ford", "Ford Transit", "2024", "Ford", "SYNC 4.0")
        assertEquals(Crop.END, VehicleProfiles.find(VehicleProfiles.BUILT_IN, ford)?.cropX)
        val other = ServiceDiscovery.HeadUnitInfo("Uconnect", "Dodge Challenger", "2018", "FCA", "Uconnect 4")
        assertEquals(null, VehicleProfiles.find(VehicleProfiles.BUILT_IN, other))
    }

    @Test
    fun cropIsReadFromTheFile() {
        val json = """{"vehicles":[{"name":"A","match":{"headUnitMake":"X"},"crop":{"x":"end","y":"none"}}]}"""
        val profile = VehicleProfiles.parse(json).single()
        assertEquals(Crop.END, profile.cropX)
        assertEquals(Crop.NONE, profile.cropY)
        assertEquals(null, profile.insets)
    }

    @Test
    fun keysParseAndDefaultToCenter() {
        assertEquals(Crop.END, Crop.of("END"))
        assertEquals(Crop.NONE, Crop.of(" none "))
        assertEquals(Crop.CENTER, Crop.of(null))
        assertEquals(Crop.CENTER, Crop.of("sideways"))
    }
}
