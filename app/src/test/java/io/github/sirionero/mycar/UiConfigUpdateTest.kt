package io.github.sirionero.mycar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiConfigUpdateTest {

    private fun insets(top: Long, bottom: Long, left: Long, right: Long) =
        Protobuf.varintField(1, top) + Protobuf.varintField(2, bottom) +
            Protobuf.varintField(3, left) + Protobuf.varintField(4, right)

    @Test
    fun readsTheMargins() {
        val config = Protobuf.bytesField(1, insets(210, 211, 0, 588)) + Protobuf.bytesField(2, insets(0, 0, 0, 0))
        val parsed = UiConfigUpdate.parse(Protobuf.bytesField(1, config))!!
        assertEquals(Insets(top = 210, bottom = 211, left = 0, right = 588), parsed.margins)
        assertEquals(Insets.NONE, parsed.contentInsets)
        assertNull(parsed.stableInsets)
    }

    @Test
    fun zeroFieldsAreLeftOut() {
        // Protobuf doesn't write zeros: a margin of 0x421 has only top and bottom.
        val margins = Protobuf.varintField(1, 210) + Protobuf.varintField(2, 211)
        val parsed = UiConfigUpdate.parse(Protobuf.bytesField(1, Protobuf.bytesField(1, margins)))!!
        assertEquals(Insets(top = 210, bottom = 211), parsed.margins)
    }

    @Test
    fun somethingElseIsNotAConfig() {
        assertNull(UiConfigUpdate.parse(Protobuf.varintField(1, 3)))
        assertNull(UiConfigUpdate.parse(byteArrayOf()))
    }

    @Test
    fun onlyMarginsThatLeaveAPictureCount() {
        assertTrue(UiConfigUpdate.usable(Insets(210, 211, 0, 588), 1920, 1080))
        assertFalse(UiConfigUpdate.usable(Insets(540, 540, 0, 0), 1920, 1080))
        assertFalse(UiConfigUpdate.usable(Insets(0, 0, 1000, 920), 1920, 1080))
        assertFalse(UiConfigUpdate.usable(Insets(-1, 0, 0, 0), 1920, 1080))
    }
}
