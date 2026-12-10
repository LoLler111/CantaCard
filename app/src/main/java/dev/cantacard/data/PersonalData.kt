package dev.cantacard.data

import java.util.Locale

/**
 * Tessere con dati personali nel codice (tessera sanitaria, ricetta...): "Condividi" mostra un
 * avviso prima di mandare il link. Funzioni pure, testate in JVM.
 */
object PersonalData {

    /**
     * Codice fiscale di una persona: 6 lettere, anno, mese, giorno, comune e carattere di controllo;
     * nelle posizioni numeriche anche le lettere dei codici di omocodia (`LMNPQRSTUV`).
     */
    private val TAX_CODE = Regex(
        "[A-Z]{6}[0-9LMNPQRSTUV]{2}[ABCDEHLMPRST][0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{3}[A-Z]",
    )

    /**
     * La tessera contiene dati personali? Sì per le voci del catalogo segnate `personal` e per
     * ogni codice che contiene un codice fiscale (es. la tessera sanitaria aggiunta come "Altro negozio").
     */
    fun isPersonal(number: String, store: Store?): Boolean = store?.personal == true || hasTaxCode(number)

    fun hasTaxCode(text: String): Boolean {
        val compact = text.uppercase(Locale.ROOT).filterNot { it.isWhitespace() }
        return TAX_CODE.containsMatchIn(compact)
    }
}
