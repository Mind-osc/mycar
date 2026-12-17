package io.github.sirionero.mycar.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameFilesTest {

    @Test
    fun idsAreFileNames() {
        assertEquals("hh-gb-2048gb", GameIds.catalog("gb", "2048gb"))
        assertEquals("hh-gba-my_game_", GameIds.catalog("gba", "My Game!"))
        assertEquals("_", GameIds.safe(".."))
        assertEquals("a_b", GameIds.safe("a/b"))
        assertEquals("file-0123456789abcdef", GameIds.file("0123456789ABCDEF" + "0".repeat(48)))
        assertTrue(GameIds.isCatalog("hh-gb-x"))
        assertFalse(GameIds.isCatalog("file-x"))
    }

    @Test
    fun sha256() {
        assertTrue(GameIds.isSha256("3ea2376b15b34bd26b10e6b31d2753bf8b086098dbdb5ee84d9c0f03d66d3d7f"))
        assertFalse(GameIds.isSha256("3EA2376B15B34BD26B10E6B31D2753BF8B086098DBDB5EE84D9C0F03D66D3D7F"))
        assertFalse(GameIds.isSha256("abc"))
    }

    @Test
    fun urlParts() {
        assertEquals("Hello%20World%21.gb", GameIds.urlPart("Hello World!.gb"))
        assertEquals("caf%C3%A9", GameIds.urlPart("café"))
        assertEquals("a-b_c.d~e", GameIds.urlPart("a-b_c.d~e"))
    }

    @Test
    fun names() {
        assertTrue(GameFiles.isRomName("game.GBA"))
        assertTrue(GameFiles.isRomName("x.gbc"))
        assertFalse(GameFiles.isRomName("x.zip"))
        assertTrue(GameFiles.isZipName("Pack.ZIP"))
        assertEquals("Super Game (v1.1)", GameFiles.titleFromName("Super_Game  (v1.1).gba"))
        assertEquals("Tiny", GameFiles.titleFromName("folder/Tiny.zip"))
        assertNull(GameFiles.titleFromName(".gb"))
    }

    @Test
    fun headers() {
        val gb = ByteArray(0x150)
        "TETRIS".forEachIndexed { i, c -> gb[0x134 + i] = c.code.toByte() }
        assertEquals("TETRIS", GameFiles.titleFromHeader(1, gb))
        assertEquals("GB", GameFiles.platformFor(1, gb))
        assertEquals("gb", GameFiles.extensionFor(1, gb))
        gb[0x143] = 0x80.toByte()
        assertEquals("GBC", GameFiles.platformFor(1, gb))
        assertEquals("gbc", GameFiles.extensionFor(1, gb))
        val gba = ByteArray(0xC0)
        "MYGAME".forEachIndexed { i, c -> gba[0xA0 + i] = c.code.toByte() }
        assertEquals("MYGAME", GameFiles.titleFromHeader(2, gba))
        assertEquals("GBA", GameFiles.platformFor(2, gba))
        assertNull(GameFiles.titleFromHeader(2, ByteArray(10)))
    }
}
