package dev.cantacard.news

import dev.cantacard.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NewsTest {

    @Test
    fun entriesAreNewestFirstAndValid() {
        val codes = News.entries.map { it.versionCode }
        assertEquals(codes.sortedDescending(), codes)
        assertEquals(codes.size, codes.toSet().size)
        assertTrue("Voce delle Novità più nuova dell'app", News.latest <= BuildConfig.VERSION_CODE)
        val dates = News.entries.map { LocalDate.parse(it.date) }
        assertEquals(dates.sortedDescending(), dates)
    }

    @Test
    fun freshInstallHasNothingNew() {
        assertFalse(News.hasUnseen(News.initialSeen(freshInstall = true)))
        assertTrue(News.hasUnseen(News.initialSeen(freshInstall = false)))
        assertFalse(News.hasUnseen(News.latest))
        assertTrue(News.hasUnseen(News.latest - 1))
    }

    @Test
    fun badgeForTwoVersionsOrUntilUsed() {
        assertTrue(News.badgeVisible(since = 18, currentVersion = 18, used = false))
        assertTrue(News.badgeVisible(since = 18, currentVersion = 19, used = false))
        assertFalse(News.badgeVisible(since = 18, currentVersion = 20, used = false))
        assertFalse(News.badgeVisible(since = 18, currentVersion = 18, used = true))
    }
}
