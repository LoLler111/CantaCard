package dev.cantacard.image

import dev.cantacard.data.Card
import dev.cantacard.image.SiteIconRefresher.Companion.FAILURE_INTERVAL_MS
import dev.cantacard.image.SiteIconRefresher.Companion.SUCCESS_INTERVAL_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteIconRefresherTest {

    private val card = Card(id = "a", name = "Negozio", number = "123", formatName = "EAN_13", color = 0, storeId = "s")

    @Test
    fun onlySiteIconsAndMissingImagesAreRefreshedForSure() {
        assertEquals(SiteIconRefresher.Kind.AUTOMATIC, SiteIconRefresher.kind(card))
        assertEquals(SiteIconRefresher.Kind.AUTOMATIC, SiteIconRefresher.kind(card.copy(image = "a-1.webp", siteIcon = true)))
        // Immagine senza segno (foto, galleria o tessera salvata prima della 0.4.3): va confrontata con la cache.
        assertEquals(SiteIconRefresher.Kind.UNKNOWN, SiteIconRefresher.kind(card.copy(image = "a-1.webp")))
    }

    @Test
    fun atMostOnceAWeekAfterSuccessOnceADayAfterFailure() {
        val now = 1_800_000_000_000L
        assertTrue(SiteIconRefresher.isDue(0L, now))
        val afterSuccess = SiteIconRefresher.nextAttempt(now, success = true)
        assertEquals(now + SUCCESS_INTERVAL_MS, afterSuccess)
        assertFalse(SiteIconRefresher.isDue(afterSuccess, now + SUCCESS_INTERVAL_MS - 1))
        assertTrue(SiteIconRefresher.isDue(afterSuccess, now + SUCCESS_INTERVAL_MS))
        val afterFailure = SiteIconRefresher.nextAttempt(now, success = false)
        assertEquals(now + FAILURE_INTERVAL_MS, afterFailure)
        assertTrue(SiteIconRefresher.isDue(afterFailure, now + FAILURE_INTERVAL_MS))
    }

    @Test
    fun clockMovedBackDoesNotBlockForever() {
        val now = 1_800_000_000_000L
        val next = SiteIconRefresher.nextAttempt(now, success = true)
        // Orologio spostato indietro di un mese: il prossimo tentativo sembrerebbe lontanissimo.
        assertTrue(SiteIconRefresher.isDue(next, now - SUCCESS_INTERVAL_MS * 4))
    }
}
