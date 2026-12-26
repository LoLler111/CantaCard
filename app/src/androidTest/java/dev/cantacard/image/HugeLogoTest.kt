package dev.cantacard.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * Un logo leggero da scaricare ma enorme una volta aperto (8192 px di larghezza) diventa un'icona
 * da 256 px senza essere mai letto a grandezza piena. Solo un disegno inventato, mai loghi veri.
 */
@RunWith(AndroidJUnit4::class)
class HugeLogoTest {

    @Test
    fun hugeLogoIsReadSmallerAndBecomesAnIcon() {
        val png = png(8192, 1500)
        val logo = checkNotNull(Bitmaps.decodeBytes(png))
        assertEquals(1024, logo.width)
        assertTrue("altezza ${logo.height}", logo.height in 186..189)
        val icon = Bitmaps.fit(Bitmaps.padToSquare(Bitmaps.trimTransparent(logo)), ImageStore.ICON_MAX_SIDE)
        assertEquals(256, icon.width)
        assertEquals(256, icon.height)
        // Metà rossa e metà blu, con sopra e sotto trasparenti.
        assertEquals(Color.RED, icon.getPixel(64, 128))
        assertEquals(Color.BLUE, icon.getPixel(192, 128))
        assertEquals(0, Color.alpha(icon.getPixel(128, 20)))
    }

    @Test
    fun normalIconKeepsItsSize() {
        val icon = checkNotNull(Bitmaps.decodeBytes(png(300, 200)))
        assertEquals(300, icon.width)
        assertEquals(200, icon.height)
    }

    @Test
    fun notAnImageGivesNothing() {
        assertNull(Bitmaps.decodeBytes("<svg/>".encodeToByteArray()))
        assertNull(Bitmaps.decodeBytes(ByteArray(0)))
    }

    private fun png(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { color = Color.RED }
        canvas.drawRect(0f, 0f, width / 2f, height.toFloat(), paint)
        paint.color = Color.BLUE
        canvas.drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), paint)
        return ByteArrayOutputStream().also { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
        }.toByteArray()
    }
}
