package dev.cantacard.review

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRulesTest {

    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_000 * day

    private fun ask(days: Int = 10, opens: Int = 10, askedDaysAgo: Int? = null, rated: Boolean = false) =
        ReviewRules.shouldAsk(now, now - days * day, opens, askedDaysAgo?.let { now - it * day } ?: 0, rated)

    @Test
    fun onlyAfterTenDaysAndTenOpens() {
        assertTrue(ask())
        assertFalse(ask(days = 9))
        assertFalse(ask(opens = 9))
    }

    @Test
    fun againOnlyAfterNinetyDaysAndNeverOnceRated() {
        assertFalse(ask(days = 200, askedDaysAgo = 89))
        assertTrue(ask(days = 200, askedDaysAgo = 90))
        assertFalse(ask(rated = true))
    }

    @Test
    fun calmMomentExpires() {
        assertFalse(ReviewRules.isFresh(null, 5_000))
        assertTrue(ReviewRules.isFresh(5_000, 6_000))
        assertFalse(ReviewRules.isFresh(5_000, 5_000 + ReviewRules.MOMENT_MS + 1))
    }
}
