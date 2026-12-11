package dev.cantacard.nearby

import android.content.Context
import android.os.SystemClock
import dev.cantacard.data.CardRepository
import dev.cantacard.data.CatalogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Riga "Qui vicino": id delle tessere, quando è stata calcolata (`elapsedRealtime`) e quali sono
 * nella riga solo per un luogo imparato ([hideable]: per loro c'è "Non mostrarla qui"). Con
 * [invite] al suo posto c'è l'invito ad attivarla: "Negozi delle catene" è acceso di default, ma
 * manca ancora il permesso di posizione.
 */
data class NearbyRow(
    val ids: List<String> = emptyList(),
    val at: Long = 0L,
    val hideable: Set<String> = emptySet(),
    val invite: Boolean = false,
)

/** Le due fonti delle tessere vicine, ognuna col suo interruttore nelle impostazioni (scelta dell'utente). */
enum class NearbySource {
    /** Punti vendita OpenStreetMap delle catene del catalogo (file scaricato). */
    STORES,

    /** Luoghi in cui l'utente ha aperto ogni tessera. */
    LEARNED,
}

/**
 * Tessere vicine (facoltative: due fonti, [NearbySource], ognuna col suo interruttore nelle
 * impostazioni; la riga c'è se ne è accesa almeno una). "Negozi delle catene" è acceso di default
 * (scelta dell'utente dell'11/12/2026), ma senza il permesso di posizione non fa niente: niente
 * download, niente posizione; la lista mostra solo l'invito ad attivarla ([NearbyRow.invite]), che
 * chiede il permesso. "Impara dove usi le tessere" resta spento finché l'utente non lo accende.
 * - all'apertura della lista, le tessere dei negozi vicini nella riga "Qui vicino" (`CantaCardApp.nearbyCards`);
 * - all'apertura di una tessera, il luogo viene annotato ([onCardShown]) se i punti vendita OSM non
 *   lo spiegano già (catene regionali, "Altro negozio").
 *
 * La posizione si legge solo in quei due momenti, mai in background, e non esce dal telefono; i
 * luoghi imparati finiscono nelle tessere (backup e sincronizzazione compresi, scelta dell'utente).
 */
class Nearby(
    context: Context,
    private val cards: CardRepository,
    /**
     * Tessere della riga "Qui vicino", dalla più vicina. Il flusso vive nell'`Application`: la lista
     * lo legge senza creare questo oggetto (e leggere le preferenze) sul thread principale.
     */
    private val row: MutableStateFlow<NearbyRow>,
    private val scope: CoroutineScope,
    /**
     * Catalogo, letto solo con i punti vendita accesi: dice quali voci si cercano per categoria di
     * luoghi (la tessera sanitaria nelle farmacie, la biblioteca nelle biblioteche).
     */
    private val catalog: () -> CatalogRepository,
) {
    private val prefs = context.getSharedPreferences("nearby", Context.MODE_PRIVATE)
    private val _stores = MutableStateFlow(prefs.getBoolean(KEY_STORES, DEFAULT_STORES))
    private val _learned = MutableStateFlow(prefs.getBoolean(KEY_LEARNED, false))

    val locator = Locator(context)
    val stores = StorePlacesRepository(context)

    /** Punti vendita OSM attivati dall'utente (il permesso va controllato a parte: si può togliere da Android). */
    val storesEnabled: StateFlow<Boolean> = _stores.asStateFlow()

    /** Luoghi imparati attivati dall'utente. */
    val learnedEnabled: StateFlow<Boolean> = _learned.asStateFlow()

    private val anyEnabled: Boolean get() = _stores.value || _learned.value

    @Volatile private var listJob: Job? = null

    /** Posizione con cui è stata calcolata la riga, per "Non mostrarla qui". */
    @Volatile private var rowFix: Fix? = null

    /** Ultima posizione precisa letta (lista o tessera), riusata per qualche minuto. */
    @Volatile private var recent: Pair<Long, Fix>? = null

    /**
     * Accende o spegne una fonte. I punti vendita si scaricano all'accensione e si cancellano allo
     * spegnimento; spegnere i luoghi imparati smette di annotarli e di usarli, ma non li cancella
     * (per quello c'è "Dimentica i luoghi imparati").
     */
    fun setEnabled(source: NearbySource, on: Boolean) {
        when (source) {
            NearbySource.STORES -> {
                _stores.value = on
                prefs.edit().putBoolean(KEY_STORES, on).apply()
                scope.launch { if (on) stores.refresh(force = true) else stores.delete() }
            }
            NearbySource.LEARNED -> {
                _learned.value = on
                prefs.edit().putBoolean(KEY_LEARNED, on).apply()
            }
        }
        // La riga si ricalcola alla prossima apertura della lista, con le fonti accese.
        listJob?.cancel()
        row.value = NearbyRow()
        if (!anyEnabled) recent = null
    }

    /** Riprova il download delle posizioni dei negozi (dalle impostazioni). */
    fun retryDownload() {
        if (_stores.value) scope.launch { stores.refresh(force = true) }
    }

    /**
     * All'apertura della lista. La posizione si chiede subito, mentre si caricano tessere e punti
     * vendita; la riga compare appena arriva, anche dopo qualche secondo (scelta dell'utente: al
     * primo uso il GPS può metterci un po'), e smette di aspettare alla chiusura della lista
     * ([onListStop]) o dopo [LIST_TIMEOUT_MS].
     */
    fun onListStart() {
        listJob?.cancel()
        if (!anyEnabled) {
            row.value = NearbyRow()
            return
        }
        val useStores = _stores.value
        if (!locator.hasPermission()) {
            // Senza permesso niente posizione né download: al massimo l'invito ad attivarla, solo a chi
            // ha tessere che i punti vendita possono riconoscere. Un invito già mostrato resta fino
            // alla risposta (non sparisce e ricompare a ogni apertura della lista).
            if (!row.value.invite) row.value = NearbyRow()
            if (useStores) {
                listJob = scope.launch(Dispatchers.Default) {
                    val all = cards.cards.filterNotNull().first()
                    val catalog = catalog().catalog.filterNotNull().first()
                    row.value = NearbyRow(invite = NearbyQuery.storesCanHelp(all, catalog))
                }
            } else {
                row.value = NearbyRow()
            }
            return
        }
        // Permesso appena concesso dall'invito: l'invito sparisce subito, la riga arriva con la posizione.
        if (row.value.invite) row.value = NearbyRow()
        val useLearned = _learned.value
        listJob = scope.launch(Dispatchers.Default) {
            val download = if (useStores) async { stores.refresh(force = false) } else null
            val quick = recentFix(LIST_MAX_AGE_MS) ?: locator.lastKnown(LIST_MAX_AGE_MS, LIST_MAX_ACCURACY)
            val fresh = if (quick == null || quick.accuracy > GOOD_ACCURACY) {
                async { locator.current(LIST_TIMEOUT_MS) }
            } else {
                null
            }
            val all = cards.cards.filterNotNull().first()
            val today = LocalDate.now().toEpochDay()
            // Punti vendita riletti a ogni posizione (sono in memoria): al primo uso il file può
            // arrivare mentre si aspetta il GPS.
            suspend fun show(fix: Fix) {
                var places = if (useStores) loadStores() else null
                // Primo uso (appena attivata dall'invito): il file non c'è ancora, si aspetta il download.
                if (useStores && places == null && download != null) {
                    download.await()
                    places = loadStores()
                }
                val ids = NearbyQuery.near(all, fix, places, today, useLearned)
                val hideable = all.filter { it.id in ids && !NearbyQuery.nearStore(it, fix, places) }.map { it.id }.toSet()
                rowFix = fix
                row.value = NearbyRow(ids, SystemClock.elapsedRealtime(), hideable)
            }
            if (quick != null) show(quick)
            fresh?.await()?.let { fix ->
                keep(fix)
                if (fix.accuracy <= LIST_MAX_ACCURACY) show(fix)
            }
        }
    }

    /**
     * "Non mostrarla qui" su una tessera della riga: nasconde i suoi luoghi imparati vicini (la
     * tessera non compare più qui e non si reimpara) e la toglie subito dalla riga.
     */
    fun hideHere(cardId: String) {
        val fix = rowFix ?: return
        val current = row.value
        row.value = current.copy(ids = current.ids - cardId, hideable = current.hideable - cardId)
        cards.hidePlace(cardId, fix.lat, fix.lon, NearbyQuery.radius(fix).toDouble(), LocalDate.now().toEpochDay())
    }

    /** Punti vendita scaricati, con le categorie di luoghi delle voci del catalogo che le usano. */
    private suspend fun loadStores(): StorePlaces? {
        val places = stores.load() ?: return null
        val keys = catalog().catalog.filterNotNull().first().placeKeys
        return places.withKeys(keys)
    }

    /** Lista chiusa o nascosta: niente richieste di posizione in sospeso (mai in background). */
    fun onListStop() {
        listJob?.cancel()
    }

    /** Posizione letta da poco dall'app (lista o tessera), se non più vecchia di [maxAgeMs]. */
    private fun recentFix(maxAgeMs: Long): Fix? =
        recent?.takeIf { SystemClock.elapsedRealtime() - it.first <= maxAgeMs }?.second

    private fun keep(fix: Fix) {
        if (fix.accuracy <= RECORD_MAX_ACCURACY) recent = SystemClock.elapsedRealtime() to fix
    }

    /**
     * Una tessera è stata mostrata (in cassa, di solito): si annota il luogo con una posizione
     * recente e precisa. [scope] è quello della schermata: chiusa la tessera, si smette di aspettare.
     */
    fun onCardShown(cardId: String, scope: CoroutineScope) {
        if (!_learned.value || !locator.hasPermission()) return
        val useStores = _stores.value
        scope.launch(Dispatchers.Default) {
            val fix = recentFix(RECORD_MAX_AGE_MS)
                ?: locator.lastKnown(RECORD_MAX_AGE_MS, RECORD_MAX_ACCURACY)
                ?: locator.current(RECORD_TIMEOUT_MS)?.takeIf { it.accuracy <= RECORD_MAX_ACCURACY }
                ?: return@launch
            keep(fix)
            val card = cards.find(cardId) ?: return@launch
            // Senza i punti vendita OSM si impara ogni luogo: nient'altro spiega la tessera aperta qui.
            if (!NearbyQuery.shouldLearn(card, fix, if (useStores) loadStores() else null)) return@launch
            cards.recordPlace(cardId, fix.lat, fix.lon, LocalDate.now().toEpochDay())
        }
    }

    companion object {
        /**
         * Sul thread principale, prima che la lista si mostri: una riga calcolata tempo fa (altrove)
         * non compare nemmeno per un istante.
         */
        fun clearIfStale(row: MutableStateFlow<NearbyRow>) {
            val current = row.value
            if (current.ids.isNotEmpty() && SystemClock.elapsedRealtime() - current.at > STALE_MS) row.value = NearbyRow()
        }

        private const val KEY_STORES = "stores"

        /** "Negozi delle catene" acceso finché l'utente non lo spegne (scelta dell'utente dell'11/12/2026). */
        private const val DEFAULT_STORES = true
        private const val KEY_LEARNED = "learned"

        /** Attesa massima di una posizione nuova per la riga (il GPS a freddo ci mette qualche secondo). */
        private const val LIST_TIMEOUT_MS = 15_000L
        private const val STALE_MS = 5 * 60_000L
        private const val LIST_MAX_AGE_MS = 2 * 60_000L
        private const val LIST_MAX_ACCURACY = 200f
        private const val GOOD_ACCURACY = 60f

        /** Per imparare un luogo serve una posizione più precisa che per mostrare la riga. */
        private const val RECORD_MAX_ACCURACY = 100f
        private const val RECORD_MAX_AGE_MS = 2 * 60_000L
        private const val RECORD_TIMEOUT_MS = 20_000L
    }
}
