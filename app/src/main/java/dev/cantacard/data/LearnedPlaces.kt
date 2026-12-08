package dev.cantacard.data

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Luogo in cui una tessera è stata aperta (tessere vicine, posizioni imparate). Coordinate
 * arrotondate a una griglia di circa 50 m, nessun orario: solo il giorno dell'ultima visita, che
 * serve a dimenticare i luoghi vecchi e a far valere "Dimentica i luoghi" anche tra telefoni.
 */
data class CardPlace(
    val lat: Double,
    val lon: Double,
    /** Giorni diversi in cui la tessera è stata aperta qui. */
    val visits: Int = 1,
    /** Giorno dell'ultima apertura (epoch day, vedi `LocalDate.toEpochDay`). */
    val lastDay: Long = 0L,
    /**
     * "Non mostrarla qui" (dalla riga "Qui vicino"): il luogo resta come promemoria, così la tessera
     * non compare più qui e non si reimpara aprendola di nuovo nello stesso posto.
     */
    val hidden: Boolean = false,
)

/** Regole dei luoghi imparati (funzioni pure, testate in JVM). */
object LearnedPlaces {

    /** Passo della griglia in gradi: circa 55 m di latitudine, 40 m di longitudine in Italia. */
    const val GRID = 0.0005

    /** Un'apertura entro questa distanza da un luogo noto è lo stesso luogo. */
    const val SAME_PLACE_M = 100.0

    /** Luoghi tenuti per tessera: restano i più frequentati. */
    const val MAX_PLACES = 6

    /** Un luogo non visitato da più di così si dimentica. */
    const val MAX_AGE_DAYS = 400L

    /**
     * Giorni diversi di apertura prima che un luogo conti (scelta dell'utente): al negozio si torna,
     * mentre una tessera aperta per caso a casa resta lì una volta sola.
     */
    const val MIN_VISITS = 2

    /** Distanza approssimata in metri (equirettangolare: basta per poche centinaia di metri). */
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val x = (lon2 - lon1) * cos(Math.toRadians((lat1 + lat2) / 2)) * 111_320.0
        val y = (lat2 - lat1) * 110_574.0
        return sqrt(x * x + y * y)
    }

    /** Coordinata sulla griglia, con al massimo 4 decimali. */
    fun snap(value: Double): Double = ((value / GRID).roundToLong() * GRID * 10_000).roundToLong() / 10_000.0

    /**
     * Annota un'apertura della tessera in ([lat], [lon]) nel giorno [today]. Un luogo conta una
     * visita al giorno. `null` se non cambia niente (stesso luogo già visto oggi).
     */
    fun record(places: List<CardPlace>, lat: Double, lon: Double, today: Long): List<CardPlace>? {
        val fresh = places.filter { today - it.lastDay <= MAX_AGE_DAYS }
        val near = fresh.minByOrNull { distance(it.lat, it.lon, lat, lon) }
            ?.takeIf { distance(it.lat, it.lon, lat, lon) <= SAME_PLACE_M }
        val next = when {
            near == null -> fresh + CardPlace(snap(lat), snap(lon), 1, today)
            near.lastDay >= today -> fresh
            // Luogo nascosto: non si reimpara, si tiene solo vivo il promemoria.
            near.hidden -> fresh.map { if (it === near) it.copy(lastDay = today) else it }
            else -> fresh.map { if (it === near) it.copy(visits = it.visits + 1, lastDay = today) else it }
        }
        return canonical(limit(next)).takeIf { it != places }
    }

    /**
     * "Non mostrarla qui": nasconde i luoghi validi entro [radius] metri da ([lat], [lon]). `null` se
     * non ce ne sono (la tessera era nella riga per un negozio OpenStreetMap, non per un luogo imparato).
     */
    fun hide(places: List<CardPlace>, lat: Double, lon: Double, radius: Double, today: Long): List<CardPlace>? {
        var changed = false
        val next = places.map {
            if (!it.hidden && distance(it.lat, it.lon, lat, lon) <= radius) {
                changed = true
                it.copy(hidden = true, lastDay = max(it.lastDay, today))
            } else {
                it
            }
        }
        return if (changed) canonical(next) else null
    }

    /** Al massimo [MAX_PLACES]: restano i nascosti (se no si reimparerebbero), poi i più frequentati. */
    private fun limit(places: List<CardPlace>): List<CardPlace> =
        if (places.size > MAX_PLACES) {
            places.sortedWith(
                compareByDescending<CardPlace> { it.hidden }.thenByDescending { it.visits }.thenByDescending { it.lastDay },
            ).take(MAX_PLACES)
        } else {
            places
        }

    /**
     * Unione dei luoghi di due copie della stessa tessera (telefono e file di sincronizzazione o
     * backup): un luogo azzerato da "Dimentica i luoghi" ([resetA], [resetB]) non torna dall'altra
     * copia; per lo stesso luogo si tengono le visite e l'ultimo giorno più alti, e resta nascosto se
     * lo è in una delle due copie.
     */
    fun merge(a: List<CardPlace>, resetA: Long, b: List<CardPlace>, resetB: Long): List<CardPlace> {
        if (b.isEmpty() && resetB <= resetA) return a
        if (a.isEmpty() && resetA <= resetB) return b
        val reset = max(resetA, resetB)
        val merged = (a + b)
            .filter { it.lastDay >= reset }
            .groupBy { it.lat to it.lon }
            .map { (_, same) ->
                same[0].copy(
                    visits = same.maxOf { it.visits },
                    lastDay = same.maxOf { it.lastDay },
                    hidden = same.any { it.hidden },
                )
            }
        return canonical(limit(merged))
    }

    /**
     * Distanza in metri dal luogo imparato più vicino che conta (non scaduto, non nascosto, visto in
     * almeno [MIN_VISITS] giorni), `null` se non ce ne sono.
     */
    fun nearest(places: List<CardPlace>, lat: Double, lon: Double, today: Long): Double? =
        places.filter { counts(it, today) }.minOfOrNull { distance(it.lat, it.lon, lat, lon) }

    private fun counts(place: CardPlace, today: Long): Boolean =
        !place.hidden && place.visits >= MIN_VISITS && today - place.lastDay <= MAX_AGE_DAYS

    /** Ordine fisso (per latitudine e longitudine): due copie uguali si confrontano uguali. */
    private fun canonical(places: List<CardPlace>): List<CardPlace> =
        places.sortedWith(compareBy<CardPlace> { it.lat }.thenBy { it.lon })
}
