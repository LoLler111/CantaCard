package dev.cantacard.data

/**
 * Cosa proporre di aggiungere durante una ricerca nella lista: sotto le tessere trovate, o al loro
 * posto se la lista non ne trova (idea di un utente, 23/12/2026; sempre, anche con tessere trovate,
 * per scelta dell'utente del 24/12/2026).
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

        /** [shown]: le tessere che la lista mostra già per questa ricerca. */
        fun of(cards: List<Card>, stores: List<Store>, query: String, shown: List<Card> = emptyList()): SearchMiss {
            val text = query.trim()
            // Solo punteggiatura: StoreQuery la leggerebbe come ricerca vuota, cioè tutto il catalogo.
            val matching =
                if (StoreQuery.key(text).isEmpty()) emptyList() else StoreQuery.search(stores, text, includeHidden = true)
            // Le tessere di una voce ritirata si trovano ancora, ma la voce non si propone.
            val ids = matching.mapTo(HashSet()) { it.id }
            val found = matching.filterNot { it.hidden }
            val byText = if (text.isEmpty()) emptyList() else CardQuery.filter(cards, text)
            val owned = (byText + cards.filter { it.storeId in ids }).distinctBy { it.id }
            val isNumber = text.none(Char::isLetter) && text.count(Char::isDigit) >= NUMBER_DIGITS
            // Trovate per un nome scelto dall'utente, un'etichetta o il numero: si ripropone il loro negozio.
            val proposed = found.ifEmpty {
                val byId = stores.associateBy { it.id }
                shown.mapNotNull { byId[it.storeId] }.filterNot { it.hidden }.distinctBy { it.id }
            }
            return SearchMiss(owned, proposed, text.takeIf { it.isNotEmpty() && !isNumber })
        }
    }
}
