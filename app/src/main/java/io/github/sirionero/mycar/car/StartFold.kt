package io.github.sirionero.mycar.car

/**
 * The card of suggestions a map app opens with (Vela's places: a list over the map), folded away at the
 * start when the driver turned "Map suggestions at start" off; without Android. Folded while the app's
 * first list over the map is up and the driver hasn't asked for it; over for the rest of the app's
 * connection once the driver opens it, or once the app moves on from it to another screen (a search, a
 * route, a drive): from then on the app's lists show as they always have. A screen the app shows before
 * its suggestions (the map alone while it finds where the car is) doesn't end it.
 */
class StartFold {
    enum class Kind {
        /** No screen from the app yet. */
        NONE,

        /** A list over the map: suggestions, places, favourites. */
        SUGGESTIONS,

        /** Anything else: the map alone, a search, a route, a place with Start, a message. */
        OTHER,
    }

    private var seen = false

    /** The start is over: the app's lists show again. */
    var over = false
        private set

    /** The app's screen now: true while its card stays folded. */
    fun see(kind: Kind): Boolean {
        when (kind) {
            Kind.SUGGESTIONS -> seen = true
            Kind.OTHER -> if (seen) over = true
            Kind.NONE -> Unit
        }
        return !over && kind == Kind.SUGGESTIONS
    }

    /** The driver asked for the card. */
    fun open() {
        over = true
    }
}
