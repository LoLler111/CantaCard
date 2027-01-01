package dev.cantacard.review

/** Quando mostrare "Lascia una recensione": solo a chi usa davvero l'app, e poche volte. */
object ReviewRules {
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    const val MIN_DAYS = 10
    const val MIN_OPENS = 10

    /** Chiuso con la ×, torna dopo una settimana (scelta dell'utente). */
    const val REPEAT_DAYS = 7

    /** Chiuso tante volte, non torna più. */
    const val MAX_CLOSED = 3

    /**
     * [opens] = tessere aperte in tutto; [closedAt] = ultima volta chiuso con la ×, [closed] = quante;
     * [done] = ha toccato "Lascia una recensione" o "Già fatto".
     */
    fun visible(now: Long, installedAt: Long, opens: Int, closedAt: Long, closed: Int, done: Boolean): Boolean =
        !done &&
            closed < MAX_CLOSED &&
            opens >= MIN_OPENS &&
            now - installedAt >= MIN_DAYS * DAY_MS &&
            (closed == 0 || now - closedAt >= REPEAT_DAYS * DAY_MS)
}
