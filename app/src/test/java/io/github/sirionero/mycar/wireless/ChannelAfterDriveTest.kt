package io.github.sirionero.mycar.wireless

import io.github.sirionero.mycar.wireless.ChannelAfterDrive.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

/** What becomes of the car's Bluetooth channel, still open after a drive the car ended on Wi-Fi. */
class ChannelAfterDriveTest {

    private fun check(
        sameStart: Boolean = true,
        driving: Boolean = false,
        channelOver: Boolean = false,
        startedOver: Boolean = false,
        triesUnderWay: Boolean = false,
        mayListen: Boolean = true,
    ) = ChannelAfterDrive.check(sameStart, driving, channelOver, startedOver, triesUnderWay, mayListen)

    @Test
    fun `the channel open and silent after the drive (GitHub #40) - it closes, and the listening follows`() {
        assertEquals(Verdict.CLOSE, check())
    }

    @Test
    fun `the car started over on the channel - that join decides`() {
        assertEquals(Verdict.LEAVE, check(startedOver = true))
        assertEquals(Verdict.LEAVE, check(startedOver = true, triesUnderWay = true))
    }

    @Test
    fun `Android joined the car's Wi-Fi again - the tries go first, then another look`() {
        assertEquals(Verdict.LATER, check(triesUnderWay = true))
    }

    @Test
    fun `a drive up again, the channel over, or another start-up - nothing to do`() {
        assertEquals(Verdict.LEAVE, check(driving = true))
        assertEquals(Verdict.LEAVE, check(channelOver = true))
        assertEquals(Verdict.LEAVE, check(sameStart = false))
    }

    @Test
    fun `no listening would follow (connect by itself off, the car not allowed) - the channel stays, as before`() {
        assertEquals(Verdict.LEAVE, check(mayListen = false))
    }
}
