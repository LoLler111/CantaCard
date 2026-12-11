package dev.cantacard.ui.card

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cantacard.R
import dev.cantacard.barcode.BarcodeEncoder
import dev.cantacard.barcode.BarcodeView
import dev.cantacard.data.CodeFormat

/** Link di "Condividi" e se la tessera contiene dati personali (avviso nel dialogo). */
class ShareLink(val url: String, val personal: Boolean)

/**
 * "Condividi": il link della tessera come QR da far inquadrare (con CantaCard o con la fotocamera)
 * e il pulsante per mandarlo con un'altra app. Nessuna rete: il link contiene già tutti i dati.
 * Per le tessere con dati personali (es. il codice fiscale della tessera sanitaria) c'è un avviso.
 */
@Composable
fun ShareCardDialog(
    cardName: String,
    /** Link della tessera (calcolato fuori dal thread principale: serve leggere l'icona). */
    link: suspend () -> ShareLink,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val share by produceState<ShareLink?>(null) { value = link() }
    val url = share?.url
    val matrix = remember(url) { url?.let { BarcodeEncoder.encode(it, CodeFormat.QR_CODE) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_card_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (share?.personal == true) {
                    Text(
                        text = stringResource(R.string.share_card_personal),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(12.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                }
                // QR sempre su bianco (anche col tema scuro), quiet zone compresa.
                Box(
                    Modifier
                        .widthIn(max = 280.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White),
                ) {
                    matrix?.let { BarcodeView(it, Modifier.fillMaxSize()) }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.share_card_hint), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(
                enabled = url != null,
                onClick = { url?.let { send(context, cardName, it) } },
            ) { Text(stringResource(R.string.share_card_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

/** Foglio di condivisione di Android con il testo e il link (WhatsApp, Telegram, SMS, email...). */
private fun send(context: Context, cardName: String, url: String) {
    val intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_card_text, cardName, url))
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_card_title)))
}
