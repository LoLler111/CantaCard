package dev.cantacard.data

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Tessera condivisa con un'altra persona: solo quello che serve per aggiungerla (negozio, nome,
 * numero, formato e, se scelto a mano, colore). Note, foto, scadenza, etichette e statistiche
 * restano sul telefono di chi la manda.
 *
 * Viaggia come link alla pagina del sito ([BASE]) con i dati dopo il `#`
 * (`#v=1&s=esselunga&t=Esselunga&n=123&f=EAN_13&c=E30613`): il browser non manda mai al server
 * la parte dopo il `#`, quindi il numero non passa da GitHub né dalle anteprime dei link. La
 * pagina riapre l'app con un link `intent:` che porta gli stessi dati nella query (`?v=1&...`):
 * [parse] accetta tutte e due le forme. Lo stesso link si mostra come QR da inquadrare.
 *
 * Funzioni pure, testate in JVM ([parse] non si fida mai del contenuto: arriva da fuori).
 */
data class SharedCard(
    /** Id del negozio nel catalogo; `null` = "Altro negozio". */
    val storeId: String?,
    /** Nome della tessera; `null` = quello del negozio nel catalogo di chi la riceve. */
    val name: String?,
    val number: String,
    val format: CodeFormat,
    /** Colore scelto a mano da chi la manda; `null` = automatico anche per chi la riceve. */
    val color: Int? = null,
) {

    fun toLink(): String = buildString {
        append(BASE).append("#v=").append(VERSION)
        storeId?.let { append("&s=").append(encode(it)) }
        name?.let { append("&t=").append(encode(it)) }
        append("&n=").append(encode(number))
        append("&f=").append(format.name)
        color?.let { append("&c=").append("%06X".format(it and 0xFFFFFF)) }
    }

    companion object {
        /** Pagina del sito che riceve i link (`docs/t/index.html`). */
        const val BASE = "https://loller111.github.io/CantaCard/t/"
        const val VERSION = 1

        /** Prefisso riconosciuto, senza la barra finale (GitHub Pages aggiunge la barra da solo). */
        private const val PREFIX = "https://loller111.github.io/cantacard/t"
        private const val MAX_NAME = 100
        private const val MAX_NUMBER = 512
        private const val MAX_ID = 64

        /**
         * Tessera dal link (o dal testo di un QR); `null` se non è un link di CantaCard o se manca
         * qualcosa di indispensabile. Campi sconosciuti (versioni future) ignorati.
         */
        fun parse(text: String?): SharedCard? {
            val link = text?.trim() ?: return null
            if (!link.lowercase().startsWith(PREFIX)) return null
            val rest = link.substring(PREFIX.length)
            if (rest.isNotEmpty() && rest[0] !in "/?#") return null
            val hash = rest.indexOf('#')
            val query = rest.indexOf('?')
            val params = when {
                hash >= 0 -> rest.substring(hash + 1)
                query >= 0 -> rest.substring(query + 1)
                else -> return null
            }
            val values = HashMap<String, String>()
            for (pair in params.split('&')) {
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                val key = pair.substring(0, eq)
                val value = decode(pair.substring(eq + 1)) ?: return null
                values.putIfAbsent(key, value)
            }
            val number = values["n"]?.takeIf { it.isNotEmpty() && it.length <= MAX_NUMBER } ?: return null
            val format = CodeFormat.fromName(values["f"]) ?: return null
            val storeId = values["s"]?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_ID }
            val name = values["t"]
                ?.map { if (it.isISOControl()) ' ' else it }?.joinToString("")
                ?.trim()?.take(MAX_NAME)?.takeIf { it.isNotEmpty() }
            if (storeId == null && name == null) return null
            val color = values["c"]
                ?.takeIf { c -> c.length == 6 && c.all { it in '0'..'9' || it.uppercaseChar() in 'A'..'F' } }
                ?.let(CardColors::parse)
            return SharedCard(storeId, name, number, format, color)
        }

        private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

        private fun decode(value: String): String? = try {
            URLDecoder.decode(value, "UTF-8")
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}
