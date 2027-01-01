package dev.cantacard.review

/** Quando proporre una recensione: solo a chi usa davvero l'app, e di rado. */
object ReviewRules {
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    const val MIN_DAYS = 10
    const val MIN_OPENS = 10

    /**
     * Ogni quanto si riprova (scelta dell'utente). L'app non sa se il riquadro è stato chiuso o se la
     * recensione c'è già: lo sa Google, che non lo mostra a chi ha recensito né troppo spesso.
     */
    const val REPEAT_DAYS = 7

    /** Oltre questo tempo dal momento tranquillo si potrebbe essere di nuovo in cassa. */
    const val MOMENT_MS = 30_000L

    /**
     * [opens] = tessere aperte in tutto; [askedAt] = ultima richiesta (0 = mai), [rated] = ha già
     * toccato "Lascia una recensione" nelle impostazioni.
     */
    fun shouldAsk(now: Long, installedAt: Long, opens: Int, askedAt: Long, rated: Boolean): Boolean =
        !rated &&
            opens >= MIN_OPENS &&
            now - installedAt >= MIN_DAYS * DAY_MS &&
            (askedAt == 0L || now - askedAt >= REPEAT_DAYS * DAY_MS)

    /** [momentAt] e [now] da `elapsedRealtime`; `null` = nessun momento tranquillo. */
    fun isFresh(momentAt: Long?, now: Long): Boolean = momentAt != null && now - momentAt in 0..MOMENT_MS
}
