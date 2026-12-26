package dev.cantacard.data

/**
 * Negozio del catalogo. [domain] e [formatName] possono mancare: nel catalogo si lasciano vuoti
 * quando non sono certi (mai inventati).
 */
data class Store(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val domain: String? = null,
    val color: Int? = null,
    /** Nome dell'enum ZXing suggerito (es. `"EAN_13"`); il formato scansionato prevale. */
    val formatName: String? = null,
    val countries: List<String> = emptyList(),
    /**
     * Indirizzo HTTPS di un'immagine del logo sul sito del negozio (stesso dominio), provato prima
     * della ricerca automatica: per i siti che dichiarano solo icone SVG (es. CTS).
     */
    val icon: String? = null,
    /**
     * [icon] sta sul sito del gruppo a cui appartiene il negozio (es. Bricocenter su adeo.com): se
     * non risponde non si cerca altro, perché lì si troverebbe il logo del gruppo.
     */
    val iconOnly: Boolean = false,
    /**
     * Colori che il negozio aveva in versioni precedenti del catalogo: una tessera salvata con uno
     * di questi ha ancora il colore automatico (non scelto dall'utente) e segue quello nuovo.
     */
    val formerColors: List<Int> = emptyList(),
    /**
     * Tessera che non è di un negozio (tessera sanitaria, biblioteca, palestra...): nella scelta del
     * negozio sta nella sezione "Altre tessere". Nessun dominio, quindi nessuna icona dal sito.
     */
    val generic: Boolean = false,
    /** Il codice contiene dati personali (es. il codice fiscale): "Condividi" mostra un avviso. */
    val personal: Boolean = false,
    /**
     * Categoria di luoghi di OpenStreetMap in cui la tessera serve (es. `"pharmacy"` per la tessera
     * sanitaria), cercata in `places.txt` al posto dell'id: righe uniche per più voci del catalogo.
     */
    val placesKey: String? = null,
    /**
     * Simbolo disegnato da noi e incluso nell'app (es. `"health"` per la tessera sanitaria), usato
     * come icona delle voci senza sito ([dev.cantacard.image.StoreSymbols]). Mai un logo di un marchio.
     */
    val symbol: String? = null,
    /** Cifre che il codice a barre ha davanti al numero stampato sulla tessera (es. OVS). */
    val codePrefix: CodePrefix? = null,
    /**
     * Voce ritirata: non si propone più (scelta del negozio, ricerca della lista), ma resta nel
     * catalogo per le tessere già salvate, che ne usano ancora [personal], [placesKey] e il colore.
     */
    val hidden: Boolean = false,
) {
    val initial: String get() = Card.initialOf(name)

    /** Formato suggerito, se valido per questa versione dell'app. */
    val format: CodeFormat? get() = formatName?.let(CodeFormat::fromName)
}

/** Catalogo completo, con la sua versione (si usa la copia con versione più alta). */
class Catalog(val version: Int, val stores: List<Store>) {

    private val byId: Map<String, Store> = stores.associateBy { it.id }

    /** Id del negozio → categoria di luoghi da cercare in `places.txt` (solo dove è diversa dall'id). */
    val placeKeys: Map<String, String> = stores.mapNotNull { s -> s.placesKey?.let { s.id to it } }.toMap()

    fun find(id: String?): Store? = id?.let(byId::get)

    companion object {
        val EMPTY = Catalog(0, emptyList())
    }
}
