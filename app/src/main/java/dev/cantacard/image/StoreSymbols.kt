package dev.cantacard.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import dev.cantacard.R

/**
 * Simboli disegnati per CantaCard e inclusi nell'app (vector drawable, pochi byte), per le voci del
 * catalogo senza sito da cui scaricare un'icona (campo `symbol`, es. la tessera sanitaria). Mai loghi
 * di marchi o emblemi ufficiali. Un nome sconosciuto (catalogo più nuovo dell'app) non ha simbolo:
 * resta l'iniziale.
 */
object StoreSymbols {

    private val drawables: Map<String, Int> = mapOf(
        "health" to R.drawable.symbol_health,
    )

    fun isKnown(name: String?): Boolean = name != null && name in drawables

    @DrawableRes
    fun drawable(name: String?): Int? = name?.let(drawables::get)

    /**
     * Il simbolo come icona quadrata su fondo trasparente ([SIZE] px, come le icone dei siti): si
     * salva come immagine della tessera, così compare anche in widget, scorciatoie, backup e
     * sincronizzazione (anche nelle versioni dell'app che non conoscono il simbolo).
     */
    fun render(context: Context, name: String?): Bitmap? {
        val id = drawable(name) ?: return null
        val drawable = context.getDrawable(id) ?: return null
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, SIZE, SIZE)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    const val SIZE = 256
}
