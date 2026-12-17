package io.github.sirionero.mycar

/**
 * The phone's ServiceDiscoveryRequest (aasdk's: small_icon 1, medium_icon 2, large_icon 3,
 * label_text 4, device_name 5, phone_info 6 = PhoneInfo { instance_id 1 }).
 *
 * myCar sends the label and the phone's model only, as it always has: the cars that work with it
 * were tried that way (protocol 1.3 and 4.1 among them). A car on protocol 1.0 or 1.1 (Hyundai
 * 2017-2018) never answered that and waited until the cable dropped; with the phone's icon at three
 * sizes and an id new at each connection, as a phone with Android Auto sends them, it went on
 * (Gearslip 0.3.40, issue #47). So those two versions get them, and no other.
 */
internal object DiscoveryRequest {

    /** Whether a car whose VersionRequest says [major].[minor] gets the icons and the id: 1.0 and 1.1. */
    fun wantsIcons(major: Int, minor: Int): Boolean = major == 1 && minor <= 1

    /**
     * Whether this connection's request carries the icons and the id: the car's version asks for them,
     * or this head unit didn't answer the request without them last time ([learned], see [afterSilence]).
     * A Kia Telluride 2021 (Hyundai Motor Group, issue #37) stopped there like the 2017-2018 Hyundais,
     * on a version myCar doesn't know it for.
     */
    fun withIcons(major: Int, minor: Int, learned: Boolean): Boolean = wantsIcons(major, minor) || learned

    /**
     * What to remember for this head unit when it hasn't answered the request: true, the icons and the
     * id next time; false, the plain request next time (with them it didn't answer either, so the two
     * take turns); null, nothing, for a car whose version decides.
     */
    fun afterSilence(major: Int, minor: Int, sentIcons: Boolean): Boolean? =
        if (wantsIcons(major, minor)) null else !sentIcons

    /**
     * What to remember once the head unit has answered, when its answer settles something ([noted]: it
     * had been silent once this connection; [learned]: it was sent the icons for its silence before):
     * the request it answered. Null when there's nothing to write.
     */
    fun afterAnswer(major: Int, minor: Int, sentIcons: Boolean, learned: Boolean, noted: Boolean): Boolean? =
        if (wantsIcons(major, minor) || !(learned || noted)) null else sentIcons

    /**
     * The request's body: [icons] (PNGs, smallest first, at most three) and [sessionId] only when
     * given; without them it's the very request myCar has always sent.
     */
    fun body(label: String, model: String, icons: List<ByteArray> = emptyList(), sessionId: String? = null): ByteArray {
        var body = ByteArray(0)
        icons.take(3).forEachIndexed { i, png -> body += Protobuf.bytesField(i + 1, png) }
        body += Protobuf.stringField(4, label) + Protobuf.stringField(5, model)
        if (sessionId != null) body += Protobuf.bytesField(6, Protobuf.stringField(1, sessionId))
        return body
    }
}
