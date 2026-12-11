package dev.cantacard.nearby

import java.io.BufferedReader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Punti vendita delle catene del catalogo, da OpenStreetMap (© contributori di OpenStreetMap,
 * licenza ODbL), generati due volte al mese da `tools/osm` in `places/places.txt` e scaricati dall'app
 * solo con le tessere vicine attive.
 *
 * Formato (testo, una riga per negozio, ordinato):
 * ```
 * # cantacard-places 1 20261207
 * conad 45.46421 9.18951
 * ```
 * Prima riga: formato (1) e versione dei dati (data di generazione). Righe malformate o di catene
 * sconosciute si ignorano; un formato più recente di [FORMAT] non si legge (resta la copia vecchia).
 *
 * Oltre alle catene, categorie di luoghi in cui serve una tessera che non è di un negozio (es.
 * `pharmacy 45.46421 9.18951` per la tessera sanitaria): una voce del catalogo le usa con il campo
 * `places` ([withKeys]). Le versioni dell'app che non le conoscono ignorano quelle righe.
 */
class StorePlaces private constructor(
    /** Versione dei dati (yyyyMMdd). */
    val version: Long,
    /** Negozi letti. */
    val count: Int,
    /** Id della catena → coordinate in milionesimi di grado ×10 (5 decimali), lat e lon alternate. */
    private val points: Map<String, IntArray>,
    /** Id del negozio → categoria di luoghi da cercare al posto dell'id ([withKeys]). */
    private val keys: Map<String, String> = emptyMap(),
) {
    /**
     * Le stesse posizioni, cercando per i negozi in [keys] la loro categoria di luoghi (es. la
     * tessera sanitaria nelle farmacie). [keys] viene dal catalogo (`Catalog.placeKeys`).
     */
    fun withKeys(keys: Map<String, String>): StorePlaces =
        if (keys == this.keys) this else StorePlaces(version, count, points, keys)

    private fun pointsOf(storeId: String): IntArray? = points[keys[storeId] ?: storeId]

    /**
     * Distanza in metri dal negozio di [storeId] più vicino (stessa approssimazione di
     * `LearnedPlaces.distance`); infinita se non ce n'è uno entro ~1 km, `null` se la catena non ha negozi.
     */
    fun nearest(storeId: String, lat: Double, lon: Double): Double? {
        val coords = pointsOf(storeId) ?: return null
        val latE5 = lat * E5
        val lonE5 = lon * E5
        val lonScale = cos(Math.toRadians(lat))
        var best = Double.MAX_VALUE
        var i = 0
        while (i < coords.size) {
            val dLat = coords[i] - latE5
            // Scarto rapido: più di ~1 km in latitudine.
            if (abs(dLat) < SKIP_E5) {
                val dLon = (coords[i + 1] - lonE5) * lonScale
                val d = sqrt(dLat * dLat * LAT_M2 + dLon * dLon * LON_M2)
                if (d < best) best = d
            }
            i += 2
        }
        return if (best == Double.MAX_VALUE) Double.POSITIVE_INFINITY else best
    }

    fun hasStore(storeId: String): Boolean = pointsOf(storeId) != null

    companion object {
        const val FORMAT = 1
        private const val HEADER = "# cantacard-places"
        private const val E5 = 100_000.0
        private const val SKIP_E5 = 1_000 // 0,01° ≈ 1,1 km
        private const val LAT_M2 = (110_574.0 / E5) * (110_574.0 / E5)
        private const val LON_M2 = (111_320.0 / E5) * (111_320.0 / E5)

        /** `null` se il testo non è un file di posizioni di un formato leggibile. */
        fun parse(reader: BufferedReader): StorePlaces? {
            val header = reader.readLine()?.trim() ?: return null
            if (!header.startsWith(HEADER)) return null
            val parts = header.removePrefix(HEADER).trim().split(' ')
            val format = parts.getOrNull(0)?.toIntOrNull() ?: return null
            if (format > FORMAT) return null
            val version = parts.getOrNull(1)?.toLongOrNull() ?: 0L
            val lists = HashMap<String, IntList>()
            var count = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty() || line[0] == '#') continue
                val a = line.indexOf(' ')
                val b = line.indexOf(' ', a + 1)
                if (a <= 0 || b <= a) continue
                val lat = line.substring(a + 1, b).toDoubleOrNull() ?: continue
                val lon = line.substring(b + 1).trim().toDoubleOrNull() ?: continue
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                lists.getOrPut(line.substring(0, a)) { IntList() }.add((lat * E5).roundToInt(), (lon * E5).roundToInt())
                count++
            }
            return StorePlaces(version, count, lists.mapValues { it.value.toArray() })
        }
    }

    private class IntList {
        private var data = IntArray(16)
        private var size = 0

        fun add(a: Int, b: Int) {
            if (size + 2 > data.size) data = data.copyOf(data.size * 2)
            data[size++] = a
            data[size++] = b
        }

        fun toArray(): IntArray = data.copyOf(size)
    }
}
