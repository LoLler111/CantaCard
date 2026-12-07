package dev.cantacard.nearby

import android.content.Context
import android.os.SystemClock
import dev.cantacard.data.CardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Riga "Qui vicino": id delle tessere e quando è stata calcolata (`elapsedRealtime`). */
data class NearbyRow(val ids: List<String> = emptyList(), val at: Long = 0L)

/** Le due fonti delle tessere vicine, ognuna col suo interruttore nelle impostazioni (scelta dell'utente). */
enum class NearbySource {
    /** Punti vendita OpenStreetMap delle catene del catalogo (file scaricato). */
    STORES,

    /** Luoghi in cui l'utente ha aperto ogni tessera. */
    LEARNED,
}

/**
 * Tessere vicine (facoltative: due fonti, [NearbySource], spente finché l'utente non le attiva
 * dalle impostazioni; la riga c'è se ne è accesa almeno una):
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
) {
    private val prefs = context.getSharedPreferences("nearby", Context.MODE_PRIVATE)
    private val _stores = MutableStateFlow(prefs.getBoolean(KEY_STORES, false))
    private val _learned = MutableStateFlow(prefs.getBoolean(KEY_LEARNED, false))

    val locator = Locator(context)
    val stores = StorePlacesRepository(context)

    /** Punti vendita OSM attivati dall'utente (il permesso va controllato a parte: si può togliere da Android). */
    val storesEnabled: StateFlow<Boolean> = _stores.asStateFlow()

    /** Luoghi imparati attivati dall'utente. */
    val learnedEnabled: StateFlow<Boolean> = _learned.asStateFlow()

    private val anyEnabled: Boolean get() = _stores.value || _learned.value

    @Volatile private var listJob: Job? = null

    /** Ultima posizione usata per annotare un luogo, riusata per le tessere sfogliate subito dopo. */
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
     * All'apertura della lista. La riga può comparire o cambiare solo nei primi [WINDOW_MS]: dopo,
     * la lista non si muove più sotto il dito fino all'apertura successiva.
     */
    fun onListStart() {
        listJob?.cancel()
        val now = SystemClock.elapsedRealtime()
        if (!anyEnabled || !locator.hasPermission()) {
            row.value = NearbyRow()
            return
        }
        val useStores = _stores.value
        val useLearned = _learned.value
        listJob = scope.launch(Dispatchers.Default) {
            if (useStores) launch { stores.refresh(force = false) }
            val all = cards.cards.filterNotNull().first()
            val places = if (useStores) stores.load() else null
            val today = LocalDate.now().toEpochDay()
            fun show(fix: Fix) {
                row.value = NearbyRow(NearbyQuery.near(all, fix, places, today, useLearned), SystemClock.elapsedRealtime())
            }
            val quick = locator.lastKnown(LIST_MAX_AGE_MS, LIST_MAX_ACCURACY)
            if (quick != null) show(quick)
            if (quick == null || quick.accuracy > GOOD_ACCURACY) {
                val left = WINDOW_MS - (SystemClock.elapsedRealtime() - now)
                locator.current(left)?.takeIf { it.accuracy <= LIST_MAX_ACCURACY }?.let(::show)
            }
        }
    }

    /**
     * Una tessera è stata mostrata (in cassa, di solito): si annota il luogo con una posizione
     * recente e precisa. [scope] è quello della schermata: chiusa la tessera, si smette di aspettare.
     */
    fun onCardShown(cardId: String, scope: CoroutineScope) {
        if (!_learned.value || !locator.hasPermission()) return
        val useStores = _stores.value
        scope.launch(Dispatchers.Default) {
            val now = SystemClock.elapsedRealtime()
            val fix = recent?.takeIf { now - it.first <= RECORD_MAX_AGE_MS }?.second
                ?: locator.lastKnown(RECORD_MAX_AGE_MS, RECORD_MAX_ACCURACY)
                ?: locator.current(RECORD_TIMEOUT_MS)?.takeIf { it.accuracy <= RECORD_MAX_ACCURACY }
                ?: return@launch
            recent = SystemClock.elapsedRealtime() to fix
            val card = cards.find(cardId) ?: return@launch
            // Senza i punti vendita OSM si impara ogni luogo: nient'altro spiega la tessera aperta qui.
            if (!NearbyQuery.shouldLearn(card, fix, if (useStores) stores.load() else null)) return@launch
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
        private const val KEY_LEARNED = "learned"

        /** Tempo concesso alla riga per comparire dopo l'apertura della lista. */
        private const val WINDOW_MS = 2_500L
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
