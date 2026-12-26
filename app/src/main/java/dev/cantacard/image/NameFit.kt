package dev.cantacard.image

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/**
 * Il nome della tessera al posto del logo, per le tessere senza immagine: scritto più grande che si
 * può nel riquadro, su una, due o tre righe. È un disegno, quindi non segue la dimensione del testo.
 */
object NameFit {

    /** Righe da scrivere e altezza del carattere, nella stessa unità dello spazio passato a [fit]. */
    data class Fit(val lines: List<String>, val size: Float)

    /** Altezza di una riga rispetto al carattere. */
    const val LINE = 1.1f

    private const val MAX_LINES = 3

    /** Carattere più grande e più piccolo, rispetto all'altezza dello spazio. */
    private const val MAX_SIZE = 0.44f
    private const val MIN_SIZE = 0.15f

    /** Una riga in più si usa solo se il carattere cresce almeno così. */
    private const val WORTH_A_LINE = 1.1f

    /**
     * Come scrivere [name] in uno spazio [boxWidth]×[boxHeight]; [widthOf] dà la larghezza di un testo
     * con il carattere alto 1. [starWidth]×[starHeight] è l'angolo in alto a destra occupato dalla
     * stella: un nome che ci finirebbe sotto si stringe.
     */
    fun fit(
        name: String,
        boxWidth: Float,
        boxHeight: Float,
        starWidth: Float = 0f,
        starHeight: Float = 0f,
        widthOf: (String) -> Float,
    ): Fit {
        val full = fitBox(name, boxWidth, boxHeight, widthOf)
        val first = full.lines.firstOrNull() ?: return full
        val top = (boxHeight - full.lines.size * LINE * full.size) / 2
        val underStar = top < starHeight && (boxWidth + widthOf(first) * full.size) / 2 > boxWidth - starWidth
        return if (underStar) fitBox(name, boxWidth - 2 * starWidth, boxHeight, widthOf) else full
    }

    private fun fitBox(name: String, boxWidth: Float, boxHeight: Float, widthOf: (String) -> Float): Fit {
        val pieces = pieces(name)
        if (pieces.isEmpty() || boxWidth <= 0 || boxHeight <= 0) return Fit(emptyList(), 0f)
        var best: Fit? = null
        for (count in 1..minOf(MAX_LINES, pieces.size)) {
            for (lines in splits(pieces, count)) {
                val widest = lines.maxOf(widthOf)
                val size = minOf(boxHeight * MAX_SIZE, boxHeight / (count * LINE), if (widest > 0) boxWidth / widest else Float.MAX_VALUE)
                val previous = best
                val needed = when {
                    previous == null -> 0f
                    previous.lines.size == count -> previous.size
                    else -> previous.size * WORTH_A_LINE
                }
                if (size > needed) best = Fit(lines, size)
            }
        }
        val found = best ?: return Fit(emptyList(), 0f)
        val min = boxHeight * MIN_SIZE
        // Nome lunghissimo: carattere minimo e righe tagliate con i puntini.
        return if (found.size >= min) found else Fit(found.lines.map { ellipsize(it, boxWidth / min, widthOf) }, min)
    }

    /** Pezzi di [name] che possono stare su righe diverse; lo spazio resta in fondo al pezzo. */
    private fun pieces(name: String): List<String> {
        val pieces = mutableListOf<String>()
        val current = StringBuilder()
        val text = name.trim().replace(SPACES, " ")
        text.forEachIndexed { i, c ->
            current.append(c)
            // Dopo uno spazio, oppure dopo "&", "/" e "-" in mezzo a una parola ("Scarpe&Scarpe").
            val joined = c in "&/-" && i > 1 && text[i - 1].isLetterOrDigit() && text[i - 2].isLetterOrDigit() &&
                text.getOrNull(i + 2)?.isLetterOrDigit() == true && text[i + 1].isLetterOrDigit()
            if (c == ' ' || joined) {
                pieces += current.toString()
                current.clear()
            }
        }
        if (current.isNotEmpty()) pieces += current.toString()
        return pieces
    }

    /** Tutti i modi di dividere [pieces] in [count] righe. */
    private fun splits(pieces: List<String>, count: Int): List<List<String>> {
        if (count == 1) return listOf(listOf(pieces.joinToString("").trim()))
        return (1..pieces.size - count + 1).flatMap { n ->
            val first = pieces.take(n).joinToString("").trim()
            splits(pieces.drop(n), count - 1).map { listOf(first) + it }
        }
    }

    private fun ellipsize(line: String, width: Float, widthOf: (String) -> Float): String {
        if (widthOf(line) <= width) return line
        var end = line.length
        while (end > 0) {
            end--
            if (end > 0 && line[end - 1].isHighSurrogate()) continue
            val cut = line.substring(0, end).trimEnd() + "…"
            if (widthOf(cut) <= width) return cut
        }
        return "…"
    }

    private val SPACES = Regex("\\s+")

    /** Scrive [name] al centro di [box] con il colore [ink]; [starWidth] e [starHeight] come in [fit]. */
    fun draw(canvas: Canvas, name: String, box: RectF, ink: Int, starWidth: Float = 0f, starHeight: Float = 0f) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = ink
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = MEASURE_SIZE
        }
        val fit = fit(name, box.width(), box.height(), starWidth, starHeight) { paint.measureText(it) / MEASURE_SIZE }
        paint.textSize = fit.size
        val line = fit.size * LINE
        val top = box.centerY() - fit.lines.size * line / 2
        fit.lines.forEachIndexed { i, text ->
            canvas.drawText(text, box.centerX(), top + (i + 0.5f) * line - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    private const val MEASURE_SIZE = 100f
}
