package dev.cantacard

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import dev.cantacard.data.SharedCard

/**
 * Apre un link di una tessera condivisa (`https://loller111.github.io/CantaCard/t/...`), senza
 * interfaccia: legge i dati e apre il modulo di una nuova tessera già compilato. Arriva dal
 * pulsante "Apri in CantaCard" della pagina del sito (link `intent:` con il pacchetto dell'app)
 * o, se l'utente ha abilitato i link supportati nelle impostazioni di Android, direttamente.
 * Il salvataggio passa dal modulo, quindi dal controllo dei doppioni.
 */
class OpenLinkActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val shared = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString?.let(SharedCard::parse)
        if (shared == null) {
            Toast.makeText(this, R.string.shared_link_invalid, Toast.LENGTH_LONG).show()
        } else {
            startActivity(EditCardActivity.addShared(this, shared))
        }
        finish()
    }
}
