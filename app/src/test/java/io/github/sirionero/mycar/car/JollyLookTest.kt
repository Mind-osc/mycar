package io.github.sirionero.mycar.car

import org.junit.Assert.assertEquals
import org.junit.Test

class JollyLookTest {

    @Test
    fun nothingSavedIsTheKeyAsItWas() {
        assertEquals(JollyColor.VIOLET, JollyLooks.color(null))
        assertEquals(JollyColor.VIOLET, JollyLooks.color(""))
        assertEquals(JollyGlyph.SPARKLES, JollyLooks.glyph(null))
        assertEquals(JollyLook(JollyColor.VIOLET, JollyGlyph.SPARKLES), JollyLook())
    }

    @Test
    fun aChoiceFromALaterVersionIsTheKeyAsItWas() {
        assertEquals(JollyColor.VIOLET, JollyLooks.color("gold"))
        assertEquals(JollyGlyph.SPARKLES, JollyLooks.glyph("treasure_chest"))
    }

    @Test
    fun everyChoiceComesBackAsSaved() {
        for (c in JollyColor.entries) assertEquals(c, JollyLooks.color(c.id))
        for (g in JollyGlyph.entries) assertEquals(g, JollyLooks.glyph(g.id))
    }

    @Test
    fun idsAreTheirOwn() {
        assertEquals(JollyColor.entries.size, JollyColor.entries.map { it.id }.toSet().size)
        assertEquals(JollyGlyph.entries.size, JollyGlyph.entries.map { it.id }.toSet().size)
        assertEquals(JollyGlyph.entries.size, JollyGlyph.entries.map { it.drawable }.toSet().size)
    }
}
