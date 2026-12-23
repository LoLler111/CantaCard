package dev.cantacard.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cantacard.R
import dev.cantacard.app
import dev.cantacard.data.Card
import dev.cantacard.data.SearchMiss
import dev.cantacard.image.rememberCardImage
import dev.cantacard.ui.SectionLabelStyle
import dev.cantacard.ui.components.CardArt
import dev.cantacard.ui.store.OtherStoreRow
import dev.cantacard.ui.store.PickerRow
import dev.cantacard.ui.store.StoreChoice
import dev.cantacard.ui.store.StoreRow
import dev.cantacard.ui.store.rememberStoreLogo

/**
 * Ricerca senza risultati nella lista: propone di aggiungere la tessera (negozi del catalogo e
 * "Altro negozio" con il testo cercato come nome), prima però mostra quelle che l'utente ha già ma
 * che qui non si vedevano ([SearchMiss]). Nessuna rete: solo loghi già in cache e catalogo locale,
 * letto la prima volta che serve (mai all'avvio per questo).
 */
@Composable
internal fun SearchMissList(
    query: String,
    /** Tutte le tessere, archiviate comprese (non il cestino). */
    cards: List<Card>,
    onOpen: (Card) -> Unit,
    onAdd: (StoreChoice) -> Unit,
) {
    val app = LocalContext.current.app
    val focusManager = LocalFocusManager.current
    val catalog by app.catalog.catalog.collectAsState()
    // Niente righe finché il catalogo non è letto (un attimo): altrimenti si sposterebbero sotto il dito.
    val stores = catalog?.stores ?: return
    val text = query.trim()
    val miss = remember(cards, stores, text) { SearchMiss.of(cards, stores, text) }

    fun add(choice: StoreChoice) {
        focusManager.clearFocus()
        onAdd(choice)
    }

    LazyColumn(
        // In basso lo spazio del pulsante "Aggiungi", come nella griglia.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        if (miss.owned.isEmpty()) {
            item(key = "title") {
                Text(
                    text = stringResource(R.string.list_no_results, text),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        } else {
            title("owned", R.string.section_all)
            items(miss.owned, key = { "card-${it.id}" }) { card ->
                OwnedCardRow(card) {
                    focusManager.clearFocus()
                    onOpen(card)
                }
            }
        }
        title("add", if (miss.owned.isEmpty()) R.string.search_add_title else R.string.search_add_another_title)
        items(miss.stores, key = { "store-${it.id}" }) { store ->
            StoreRow(
                store = store,
                selected = false,
                onClick = { add(StoreChoice(store.id, store.name)) },
                logo = rememberStoreLogo(store, download = false),
            )
        }
        item(key = "other") {
            OtherStoreRow(
                query = miss.newName.orEmpty(),
                selected = false,
                onClick = { add(StoreChoice(storeId = null, name = miss.newName)) },
            )
        }
    }
}

private fun LazyListScope.title(key: String, text: Int) = item(key = "title-$key") {
    Text(
        text = stringResource(text).uppercase(),
        style = SectionLabelStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
    )
}

/** Tessera già salvata: miniatura come in "Riordina", per non confonderla con i negozi da aggiungere. */
@Composable
private fun OwnedCardRow(card: Card, onClick: () -> Unit) {
    val images = LocalContext.current.app.images
    val image = rememberCardImage(card.image?.let(images::file))
    PickerRow(onClick = onClick, selected = false) {
        CardArt(
            name = "",
            initial = card.initial,
            color = Color(card.color),
            favorite = false,
            image = image,
            compact = true,
            corner = 8.dp,
            markSize = 22.dp,
            modifier = Modifier.width(72.dp).height(45.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                card.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(if (card.archived) R.string.search_owned_archived else R.string.search_owned_open),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
