package io.github.sirionero.mycar.wireless

/**
 * A drive the car showed, ended over Wi-Fi with the car's Bluetooth channel still open
 * (WirelessLink.sessionEnded). No Android here: ChannelAfterDriveTest.
 *
 * Some cars start over on that channel: their Wi-Fi details come again within seconds and the phone
 * joins once more. Some adapters keep it open and never do: a Honda CR-V's ended the drive when the
 * car showed its reversing camera, dropped its Wi-Fi a second later, and minutes on the channel was
 * still open and silent (GitHub #40). myCar waited on it for good, and only Connect brought the car
 * back. So the car has [WAIT_MS] to start over; then the channel goes and the listening after a drive
 * takes over (WirelessLink.listenAgain: myCar's service published, the car's called every 15 s),
 * which is what Connect does too.
 */
internal object ChannelAfterDrive {

    /** How long a car has to start over on the channel after its drive ended. */
    const val WAIT_MS = 20_000L

    enum class Verdict {
        /** Close the channel: the listening after a drive follows. */
        CLOSE,
        /** Look again in [WAIT_MS]: Android joined the car's Wi-Fi again, and the tries decide first. */
        LATER,
        /** Nothing for this check to do: something else is under way, or nothing would follow. */
        LEAVE,
    }

    /**
     * [sameStart]: no start-up, tap, cable or Disconnect since the drive ended. [driving]: a drive is
     * up again. [channelOver]: the channel ended meanwhile (and with it came the listening).
     * [startedOver]: the car sent its Wi-Fi details again on the channel, and that join decides.
     * [triesUnderWay]: TCP tries to the car are running. [mayListen]: the listening after a drive
     * would follow (Connect wirelessly by itself on, the car allowed, myCar on); without it the
     * channel stays, as before, for a car that starts over on it later.
     */
    fun check(
        sameStart: Boolean,
        driving: Boolean,
        channelOver: Boolean,
        startedOver: Boolean,
        triesUnderWay: Boolean,
        mayListen: Boolean,
    ): Verdict = when {
        !sameStart || driving || channelOver || startedOver || !mayListen -> Verdict.LEAVE
        triesUnderWay -> Verdict.LATER
        else -> Verdict.CLOSE
    }
}
