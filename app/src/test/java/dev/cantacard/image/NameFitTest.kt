package dev.cantacard.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NameFitTest {

    /** Ogni lettera è larga metà della sua altezza. */
    private val widthOf = { text: String -> text.length * 0.5f }

    private fun fit(name: String, w: Float = 150f, h: Float = 80f, star: Float = 0f) =
        NameFit.fit(name, w, h, star, star, widthOf)

    @Test
    fun shortNameIsOnOneLine() {
        val fit = fit("Brums")
        assertEquals(listOf("Brums"), fit.lines)
        assertEquals(80f * 0.44f, fit.size, 0.01f)
    }

    @Test
    fun longNameGoesOnMoreLines() {
        assertEquals(listOf("Giulius", "Pet Shop"), fit("Giulius Pet Shop").lines)
        assertEquals(listOf("Scarpe&", "Scarpe"), fit("Scarpe&Scarpe").lines)
        assertEquals(listOf("Biblioteca", "comunale", "di Frascati"), fit("  Biblioteca  comunale di Frascati ").lines)
        // Sigle e nomi corti restano interi.
        assertEquals(listOf("H&M"), fit("H&M").lines)
        assertEquals(listOf("A&O"), fit("A&O", w = 30f).lines)
    }

    @Test
    fun everyNameStaysInTheBox() {
        val names = listOf("M", "Trony", "Tessera universitaria", "Supercalifragilistichespiralidoso", "a b c d e f g h i", "x".repeat(200), "parola ".repeat(20), "😀".repeat(80))
        for (name in names) for ((w, h) in listOf(150f to 80f, 60f to 30f, 330f to 180f)) for (star in listOf(0f, 10f)) {
            val fit = fit(name, w, h, star)
            assertTrue(name, fit.lines.size in 1..3 && fit.lines.all { it.isNotEmpty() })
            assertTrue(name, fit.lines.maxOf(widthOf) * fit.size <= w + 0.01f)
            assertTrue(name, fit.lines.size * NameFit.LINE * fit.size <= h + 0.01f)
            assertTrue(name, fit.size >= h * 0.15f - 0.01f)
            assertTrue(name, fit.lines.none { it.trimEnd('…').lastOrNull()?.isHighSurrogate() == true })
        }
    }

    @Test
    fun nameKeepsClearOfTheStar() {
        val star = 18f
        for (name in listOf("Giulius Pet Shop", "Tessera universitaria", "Biblioteca comunale di Frascati")) {
            val fit = fit(name, star = star)
            val top = (80f - fit.lines.size * NameFit.LINE * fit.size) / 2
            val right = (150f + widthOf(fit.lines.first()) * fit.size) / 2
            assertTrue(name, top >= star || right <= 150f - star + 0.01f)
        }
        // Un nome che non arriva all'angolo non cambia.
        assertEquals(fit("Brums"), fit("Brums", star = star))
    }

    @Test
    fun blankNameDrawsNothing() {
        assertEquals(emptyList<String>(), fit("  ").lines)
    }
}
