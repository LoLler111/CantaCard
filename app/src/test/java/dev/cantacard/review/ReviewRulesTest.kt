package dev.cantacard.review

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRulesTest {

    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_000 * day

    private fun visible(days: Int = 10, opens: Int = 10, closed: Int = 0, closedDaysAgo: Int = 0, done: Boolean = false) =
        ReviewRules.visible(now, now - days * day, opens, if (closed == 0) 0 else now - closedDaysAgo * day, closed, done)

    @Test
    fun onlyAfterTenDaysAndTenOpens() {
        assertTrue(visible())
        assertFalse(visible(days = 9))
        assertFalse(visible(opens = 9))
    }

    @Test
    fun closedComesBackAfterAWeekAtMostThreeTimes() {
        assertFalse(visible(closed = 1, closedDaysAgo = 6))
        assertTrue(visible(closed = 1, closedDaysAgo = 7))
        assertTrue(visible(closed = 2, closedDaysAgo = 7))
        assertFalse(visible(closed = 3, closedDaysAgo = 300))
    }

    @Test
    fun neverAgainOnceDone() {
        assertFalse(visible(done = true))
        assertFalse(visible(days = 400, opens = 500, closed = 1, closedDaysAgo = 300, done = true))
    }
}
