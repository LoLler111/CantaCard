package dev.cantacard.data

/**
 * Cosa proporre quando la ricerca nella lista non trova niente (idea di un utente, 23/12/2026).
 * Funzione pura, testata in JVM.
 */
data class SearchMiss(
    /**
     * Tessere che l'utente ha già ma che la lista non mostrava: archiviate, sotto un'altra etichetta,
     * o di un negozio trovato con un altro nome (es. "bricoman" per una tessera Tecnomat).
     */
    val owned: List<Card>,
    /** Negozi del catalogo da aggiungere, anche quelli di cui c'è già una tessera. */
    val stores: List<Store>,
    /** Nome per "Altro negozio"; `null` se si è cercato il numero di una tessera. */
    val newName: String?,
) {
    companion object {
        /** Da quante cifre in su (senza lettere) il testo cercato è un numero di tessera, non un nome. */
        private const val NUMBER_DIGITS = 6

        fun of(cards: List<Card>, stores: List<Store>, query: String): SearchMiss {
            val text = query.trim()
            // Solo punteggiatura: StoreQuery la leggerebbe come ricerca vuota, cioè tutto il catalogo.
            val found = if (StoreQuery.key(text).isEmpty()) emptyList() else StoreQuery.search(stores, text)
            val ids = found.mapTo(HashSet()) { it.id }
            val byText = if (text.isEmpty()) emptyList() else CardQuery.filter(cards, text)
            val owned = (byText + cards.filter { it.storeId in ids }).distinctBy { it.id }
            val isNumber = text.none(Char::isLetter) && text.count(Char::isDigit) >= NUMBER_DIGITS
            return SearchMiss(owned, found, text.takeIf { it.isNotEmpty() && !isNumber })
        }
    }
}
