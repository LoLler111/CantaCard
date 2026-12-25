package dev.cantacard.image

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Il logo nella "cornice" della tessera: un riquadro bianco largo quasi quanto la tessera, in cui il
 * logo è grande quanto ci sta. I margini vuoti (trasparenti o bianchi, invisibili sul bianco) si
 * tolgono, perché un logo largo è salvato su un quadrato e altrimenti resterebbe piccolo.
 *
 * Solo per disegnare: l'immagine salvata non cambia.
 */
object LogoFrame {

    /** Riquadro del logo dentro i margini: `right` e `bottom` esclusi. */
    data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = right - left
        val height get() = bottom - top
    }

    /** Parte di un'immagine [w]×[h] (pixel ARGB) che si vede sul bianco; tutta se non si vede niente. */
    fun visibleBounds(pixels: IntArray, w: Int, h: Int): Bounds {
        var left = w
        var right = -1
        var top = h
        var bottom = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!isVisible(pixels[y * w + x])) continue
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                bottom = y
            }
        }
        return if (right < 0) Bounds(0, 0, w, h) else Bounds(left, top, right + 1, bottom + 1)
    }

    /** Un'icona con il fondo colorato fino agli angoli: si disegna con gli angoli arrotondati. */
    fun fillsCorners(pixels: IntArray, w: Int, bounds: Bounds): Boolean = with(bounds) {
        isVisible(pixels[top * w + left]) && isVisible(pixels[top * w + right - 1]) &&
            isVisible(pixels[(bottom - 1) * w + left]) && isVisible(pixels[(bottom - 1) * w + right - 1])
    }

    /** Il pixel, messo sul bianco, si distingue dal bianco. */
    private fun isVisible(p: Int): Boolean {
        val alpha = p ushr 24
        val darkest = min(p shr 16 and 0xFF, min(p shr 8 and 0xFF, p and 0xFF))
        return alpha * (255 - darkest) > MIN_DIFFERENCE * 255
    }

    /**
     * Misura (px dello schermo) di un logo [width]×[height] in uno spazio [boxWidth]×[boxHeight].
     *
     * Un'immagine piccola non si ingrandisce oltre [MAX_UPSCALE] volte, perché si vedrebbe sgranata,
     * ma nemmeno resta più piccola di prima, quando l'intera icona (lato [sourceSide]) era larga
     * [formerSide] nel tondo bianco. [starWidth]×[starHeight] è l'angolo in alto a destra occupato
     * dalla stella: un logo che ci finirebbe sotto si stringe.
     */
    fun size(
        width: Int,
        height: Int,
        sourceSide: Int,
        boxWidth: Float,
        boxHeight: Float,
        formerSide: Float,
        starWidth: Float = 0f,
        starHeight: Float = 0f,
    ): Pair<Float, Float> {
        val sharp = max(MAX_UPSCALE, formerSide / sourceSide)
        fun fit(maxWidth: Float, maxHeight: Float) =
            min(sharp, min(maxWidth / width, maxHeight / height)).coerceAtLeast(0f)
        var scale = fit(boxWidth, boxHeight)
        val underStar = width * scale / 2 > boxWidth / 2 - starWidth && height * scale / 2 > boxHeight / 2 - starHeight
        if (starWidth > 0f && underStar) {
            scale = max(fit(boxWidth - 2 * starWidth, boxHeight), fit(boxWidth, boxHeight - 2 * starHeight))
        }
        return width * scale to height * scale
    }

    /** Differenza dal bianco (0–255) da cui un pixel si vede: il WebP sporca un po' i fondi bianchi. */
    private const val MIN_DIFFERENCE = 10
    private const val MAX_UPSCALE = 2f
}

/** Logo senza margini vuoti, pronto per la cornice. */
class Logo(val bitmap: Bitmap, val sourceSide: Int, val rounded: Boolean) {
    companion object {
        /** Da chiamare fuori dal thread principale (legge tutti i pixel, al massimo 256×256). */
        fun of(icon: Bitmap): Logo {
            val w = icon.width
            val h = icon.height
            val side = max(w, h)
            val pixels = IntArray(w * h)
            try {
                icon.getPixels(pixels, 0, w, 0, 0, w, h)
            } catch (e: IllegalStateException) {
                return Logo(icon, side, rounded = true) // bitmap hardware
            }
            val bounds = LogoFrame.visibleBounds(pixels, w, h)
            val whole = bounds.width == w && bounds.height == h
            val logo = if (whole) icon else Bitmap.createBitmap(icon, bounds.left, bounds.top, bounds.width, bounds.height)
            return Logo(logo, side, LogoFrame.fillsCorners(pixels, w, bounds))
        }
    }
}
