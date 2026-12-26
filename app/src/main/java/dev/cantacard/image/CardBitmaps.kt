package dev.cantacard.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import dev.cantacard.data.Card
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Le tessere disegnate come bitmap, con lo stesso aspetto dell'app (cornice nel colore del negozio e
 * logo sul bianco): servono alle scorciatoie e ai widget, che non possono usare Compose. Nelle
 * scorciatoie, ritagliate dal launcher, l'icona resta nel tondo bianco sul colore del negozio.
 */
object CardBitmaps {

    private const val CARD_RATIO = 1.586f

    /**
     * Tessera larga [width] px; con [withName] il nome centrato in basso (non con una foto né senza logo,
     * dove il nome è già scritto grande nel riquadro).
     */
    fun tile(card: Card, image: Bitmap?, width: Int, withName: Boolean): Bitmap {
        val height = (width / CARD_RATIO).roundToInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val corner = width * 0.08f
        canvas.clipPath(Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) })
        canvas.drawColor(card.color or 0xFF000000.toInt())

        if (image != null && ImageStore.isPhoto(image.width, image.height)) {
            drawCrop(canvas, image, rect)
            return bitmap
        }
        // Come CardArt: riquadro bianco col logo e sotto la fascia col nome (più sottile senza nome).
        val frame = width * 0.035f
        val band = if (image == null) frame else height * (if (withName) 0.27f else 0.13f)
        val panel = RectF(frame, frame, width - frame, height - band)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (image != null) Color.WHITE else mix(card.color, Color.WHITE, 0.88f)
        }
        canvas.drawRoundRect(panel, corner - frame, corner - frame, fill)
        if (image != null) {
            drawLogo(canvas, Logo.of(image), panel, pad = panel.height() * 0.11f, formerSide = height * 0.36f)
        } else {
            val ink = if (luminance(card.color) < 0.4) card.color or 0xFF000000.toInt() else 0xFF14201E.toInt()
            val pad = panel.height() * 0.09f
            NameFit.draw(canvas, card.name, RectF(panel.left + pad, panel.top + pad, panel.right - pad, panel.bottom - pad), ink)
            return bitmap
        }
        if (withName) {
            val paint = textPaint(onColor(card.color), height * 0.135f).apply { textAlign = Paint.Align.CENTER }
            val name = TextUtils.ellipsize(card.name, paint, width - 4 * frame, TextUtils.TruncateAt.END)
            val baseline = height - band / 2f - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(name, 0, name.length, width / 2f, baseline, paint)
        }
        return bitmap
    }

    /** Logo senza margini vuoti, grande quanto ci sta nel riquadro. */
    private fun drawLogo(canvas: Canvas, logo: Logo, panel: RectF, pad: Float, formerSide: Float) {
        val (w, h) = LogoFrame.size(
            logo.bitmap.width, logo.bitmap.height, logo.sourceSide,
            boxWidth = panel.width() - 2 * pad, boxHeight = panel.height() - 2 * pad, formerSide = formerSide,
        )
        val dst = RectF(panel.centerX() - w / 2, panel.centerY() - h / 2, panel.centerX() + w / 2, panel.centerY() + h / 2)
        canvas.save()
        if (logo.rounded) {
            val radius = minOf(w, h) * 0.16f
            canvas.clipPath(Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) })
        }
        canvas.drawBitmap(logo.bitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
    }

    private fun drawInitial(canvas: Canvas, letter: String, box: RectF, paint: TextPaint) {
        val bounds = Rect()
        paint.getTextBounds(letter, 0, letter.length, bounds)
        canvas.drawText(letter, box.centerX() - paint.measureText(letter) / 2f, box.centerY() + bounds.height() / 2f, paint)
    }

    /**
     * Icona adattiva delle scorciatoie: [size] px pieni (108 dp), con il contenuto importante nel
     * cerchio centrale (72 dp), perché il launcher ritaglia la forma.
     */
    fun shortcutIcon(card: Card, image: Bitmap?, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val full = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawColor(card.color or 0xFF000000.toInt())
        if (image != null && ImageStore.isPhoto(image.width, image.height)) {
            drawCrop(canvas, image, full)
            return bitmap
        }
        val inner = size * 0.5f
        val offset = (size - inner) / 2f
        drawMark(canvas, card, image, RectF(offset, offset, offset + inner, offset + inner), initialScale = 0.62f)
        return bitmap
    }

    /** Icona nel tondo bianco, oppure iniziale su un tondo chiaro trasparente (come nell'app). */
    private fun drawMark(canvas: Canvas, card: Card, image: Bitmap?, box: RectF, initialScale: Float) {
        val circle = Paint(Paint.ANTI_ALIAS_FLAG)
        if (image != null) {
            circle.color = Color.WHITE
            canvas.drawOval(box, circle)
            val pad = box.width() * 0.14f
            val target = RectF(box.left + pad, box.top + pad, box.right - pad, box.bottom - pad)
            drawFit(canvas, image, target)
            return
        }
        val on = onColor(card.color)
        circle.color = on
        circle.alpha = 0x33
        canvas.drawOval(box, circle)
        drawInitial(canvas, card.initial, box, textPaint(on, box.height() * initialScale))
    }

    private fun drawFit(canvas: Canvas, image: Bitmap, target: RectF) {
        val scale = minOf(target.width() / image.width, target.height() / image.height)
        val w = image.width * scale
        val h = image.height * scale
        val dst = RectF(target.centerX() - w / 2, target.centerY() - h / 2, target.centerX() + w / 2, target.centerY() + h / 2)
        canvas.drawBitmap(image, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    private fun drawCrop(canvas: Canvas, image: Bitmap, target: RectF) {
        val scale = max(target.width() / image.width, target.height() / image.height)
        val w = target.width() / scale
        val h = target.height() / scale
        val left = ((image.width - w) / 2).roundToInt()
        val top = ((image.height - h) / 2).roundToInt()
        val src = Rect(left, top, (left + w).roundToInt(), (top + h).roundToInt())
        canvas.drawBitmap(image, src, target, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    private fun textPaint(color: Int, size: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    /** Testo bianco sulle tinte scure, quasi nero su quelle chiare (stessa soglia di `contentColorOn`). */
    private fun onColor(background: Int): Int = if (luminance(background) > 0.55) 0xFF111111.toInt() else Color.WHITE

    private fun luminance(background: Int): Double {
        val r = Color.red(background) / 255.0
        val g = Color.green(background) / 255.0
        val b = Color.blue(background) / 255.0
        fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    /** [color] (opaco) spostato verso [other] di [fraction]. */
    private fun mix(color: Int, other: Int, fraction: Float): Int {
        fun part(a: Int, b: Int) = (a + (b - a) * fraction).roundToInt()
        return Color.rgb(
            part(Color.red(color), Color.red(other)),
            part(Color.green(color), Color.green(other)),
            part(Color.blue(color), Color.blue(other)),
        )
    }
}
