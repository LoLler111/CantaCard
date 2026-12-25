package dev.cantacard.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoFrameTest {

    private val white = 0xFFFFFFFF.toInt()
    private val nearlyWhite = 0xFFFAFBFC.toInt()
    private val transparent = 0x00FF0000
    private val red = 0xFFE2001A.toInt()

    /** Immagine [w]×[h] col fondo [background] e un rettangolo rosso. */
    private fun image(w: Int, h: Int, background: Int, logo: LogoFrame.Bounds): IntArray =
        IntArray(w * h) { i ->
            if (i % w in logo.left until logo.right && i / w in logo.top until logo.bottom) red else background
        }

    @Test
    fun emptyMarginsAreRemoved() {
        val logo = LogoFrame.Bounds(0, 40, 100, 62)
        for (background in listOf(white, nearlyWhite, transparent)) {
            assertEquals(logo, LogoFrame.visibleBounds(image(100, 100, background, logo), 100, 100))
        }
    }

    @Test
    fun invisibleLogoIsKeptWhole() {
        val all = LogoFrame.Bounds(0, 0, 8, 6)
        assertEquals(all, LogoFrame.visibleBounds(IntArray(48) { white }, 8, 6))
        assertEquals(all, LogoFrame.visibleBounds(IntArray(48) { transparent }, 8, 6))
    }

    @Test
    fun onlyIconsWithFullBackgroundGetRoundCorners() {
        val all = LogoFrame.Bounds(0, 0, 10, 10)
        val full = IntArray(100) { red }
        assertTrue(LogoFrame.fillsCorners(full, 10, all))
        assertFalse(LogoFrame.fillsCorners(full.copyOf().also { it[9] = transparent }, 10, all))
    }

    /** Tessera di un telefono a 3 px per dp: spazio per il logo 414×150 px, prima tondo da 111 px. */
    private fun size(w: Int, h: Int, side: Int, star: Float = 0f) =
        LogoFrame.size(w, h, side, 414f, 150f, 111f, star, star)

    @Test
    fun logosFillTheFrameWithoutDistortion() {
        assertEquals(150f to 150f, size(256, 256, 256))
        val (w, h) = size(256, 64, 256)
        assertEquals(414f, w, 0.01f)
        assertEquals(4f, w / h, 0.001f)
    }

    @Test
    fun smallIconsAreNotBlurredButNeverShrink() {
        // 64 px: al massimo il doppio; 32 px: come nel tondo di prima.
        assertEquals(128f, size(64, 64, 64).first, 0.01f)
        assertEquals(111f, size(32, 32, 32).first, 0.01f)
    }

    @Test
    fun wideLogoStaysClearOfTheStar() {
        val star = 54f
        val (w, h) = size(256, 90, 256, star)
        assertTrue(w / 2 <= 414f / 2 - star + 0.01f || h / 2 <= 150f / 2 - star + 0.01f)
        // Un logo quadrato non arriva alla stella: resta della sua misura.
        assertEquals(150f, size(256, 256, 256, star).first, 0.01f)
    }
}
