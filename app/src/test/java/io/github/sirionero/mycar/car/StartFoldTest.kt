package io.github.sirionero.mycar.car

import io.github.sirionero.mycar.car.StartFold.Kind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartFoldTest {
    @Test fun theFirstListIsFolded() {
        val fold = StartFold()
        assertFalse(fold.see(Kind.NONE))
        assertTrue(fold.see(Kind.SUGGESTIONS))
    }

    /** Vela shows the map alone while it finds the car, then its places. */
    @Test fun theMapAloneFirstDoesNotEndIt() {
        val fold = StartFold()
        assertFalse(fold.see(Kind.OTHER))
        assertTrue(fold.see(Kind.SUGGESTIONS))
    }

    /** The app refreshing its list (a new place nearby) keeps it folded. */
    @Test fun aRefreshedListStaysFolded() {
        val fold = StartFold()
        fold.see(Kind.SUGGESTIONS)
        assertTrue(fold.see(Kind.SUGGESTIONS))
        assertTrue(fold.see(Kind.SUGGESTIONS))
    }

    @Test fun openedItShowsForGood() {
        val fold = StartFold()
        fold.see(Kind.SUGGESTIONS)
        fold.open()
        assertFalse(fold.see(Kind.SUGGESTIONS))
        assertTrue(fold.over)
    }

    /** A search or a route after the suggestions: back from it, the list shows as the app has it. */
    @Test fun anotherScreenAfterItEndsTheStart() {
        val fold = StartFold()
        fold.see(Kind.SUGGESTIONS)
        assertFalse(fold.see(Kind.OTHER))
        assertFalse(fold.see(Kind.SUGGESTIONS))
    }

    @Test fun seeingTheSameScreenTwiceChangesNothing() {
        val fold = StartFold()
        fold.see(Kind.OTHER)
        fold.see(Kind.OTHER)
        assertTrue(fold.see(Kind.SUGGESTIONS))
        assertTrue(fold.see(Kind.SUGGESTIONS))
    }
}
