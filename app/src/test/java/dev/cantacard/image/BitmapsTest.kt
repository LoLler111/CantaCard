package dev.cantacard.image

import org.junit.Assert.assertEquals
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
}
