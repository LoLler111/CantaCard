package dev.cantacard.image

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BitmapsTest {

    @Test
    fun hugeDownloadsAreReadSmaller() {
        assertEquals(8, Bitmaps.sampleSize(8192, 1499, 1024))
        assertEquals(8, Bitmaps.sampleSize(1499, 8192, 1024))
        assertEquals(16, Bitmaps.sampleSize(30000, 30000, 1024))
        assertEquals(2, Bitmaps.sampleSize(2048, 2048, 1024))
    }

    @Test
    fun normalIconsAreReadAsTheyAre() {
        for (side in listOf(1, 16, 256, 512, 1024, 2047)) assertEquals(1, Bitmaps.sampleSize(side, side, 1024))
    }

    @Test
    fun whiteLogoBecomesDarkKeepingItsShape() {
        val pixels = argb(0x00000000, 0xFFFFFFFF, 0x80FFFFFF, 0x10FFFFFF, 0xFFF4F4F4)
        assertTrue(Bitmaps.darkenWhite(pixels))
        assertArrayEquals(argb(0x00222222, 0xFF222222, 0x80222222, 0x10222222, 0xFF222222), pixels)
    }

    @Test
    fun otherLogosKeepTheirColors() {
        // Bianco con un po' di rosso, bianco senza trasparenza, tutto trasparente.
        for (logo in listOf(
            argb(0x00000000, 0xFFFFFFFF, 0xFFDA1C20),
            argb(0xFFFFFFFF, 0xFFFFFFFF),
            argb(0x00000000, 0x00000000),
        )) {
            val before = logo.copyOf()
            assertFalse(Bitmaps.darkenWhite(logo))
            assertArrayEquals(before, logo)
        }
    }

    private fun argb(vararg colors: Long) = IntArray(colors.size) { colors[it].toInt() }
}
