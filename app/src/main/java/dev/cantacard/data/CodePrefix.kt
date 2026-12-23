package dev.cantacard.data

/**
 * Cifre che il codice a barre di un negozio ha davanti al numero stampato sulla tessera (es. OVS:
 * numero `233...` di 9 cifre, codice `99999233...`). In chiaro si vede il numero senza prefisso, nel
 * codice a barre c'è sempre, sia che il numero sia stato scritto a mano sia che sia stato scansionato.
 *
 * Il numero salvato nella tessera **non si modifica mai**: il prefisso si aggiunge quando si disegna il
 * codice. Così valgono subito anche per le tessere già salvate le correzioni fatte nel catalogo.
 */
data class CodePrefix(
    val prefix: String,
    /** Quante cifre ha il numero stampato, senza prefisso: un numero di altra lunghezza resta com'è. */
    val digits: Int,
) {
    /** Contenuto del codice a barre per il numero [number]. */
    fun content(number: String, format: CodeFormat?): String {
        val compact = compactOrNull(number, format) ?: return number
        return if (compact.length == digits) prefix + compact else number
    }

    /** Numero da mostrare in chiaro. */
    fun visible(number: String, format: CodeFormat?): String {
        val compact = compactOrNull(number, format) ?: return number
        return if (compact.length == prefix.length + digits && compact.startsWith(prefix)) {
            compact.substring(prefix.length)
        } else {
            number
        }
    }

    /** Il numero senza spazi, `null` se il prefisso non lo riguarda (altro formato, non solo cifre). */
    private fun compactOrNull(number: String, format: CodeFormat?): String? =
        number.filterNot { it.isWhitespace() }.takeIf { compact ->
            format == CodeFormat.CODE_128 && compact.all { it in '0'..'9' }
        }

    companion object {
        /** `null` se nel catalogo manca o è scritto male (allora il codice è il numero e basta). */
        fun of(prefix: String?, digits: Int): CodePrefix? =
            if (prefix != null && prefix.matches(Regex("[0-9]{1,12}")) && digits in 1..30) CodePrefix(prefix, digits) else null
    }
}
