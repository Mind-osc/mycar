package io.github.sirionero.mycar.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A page asking for the phone's location: the name on the card, and "Not now" that doesn't nag. */
class WebLocationTest {

    @Test fun `the card names the host`() {
        assertEquals("abetterrouteplanner.com", WebLocationRule.hostOf("https://abetterrouteplanner.com/"))
        assertEquals("abetterrouteplanner.com", WebLocationRule.hostOf("https://www.abetterrouteplanner.com/"))
        assertEquals("192.168.1.10", WebLocationRule.hostOf("http://192.168.1.10:8096/"))
    }

    @Test fun `not now holds half an hour`() {
        assertFalse(WebLocationRule.stillDenied(null, 1_000_000))
        assertTrue(WebLocationRule.stillDenied(0, WebLocationRule.DENIED_FOR_MS - 1))
        assertFalse(WebLocationRule.stillDenied(0, WebLocationRule.DENIED_FOR_MS))
    }

    @Test fun `only web pages with a host`() {
        assertTrue(WebLocationRule.askable("https://abetterrouteplanner.com/"))
        assertTrue(WebLocationRule.askable("http://192.168.1.10:8096/"))
        assertFalse(WebLocationRule.askable("file:///android_asset/"))
        assertFalse(WebLocationRule.askable("data:text/html,x"))
        assertFalse(WebLocationRule.askable("https://"))
    }
}
