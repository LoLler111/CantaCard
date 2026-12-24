package dev.cantacard.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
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
import dev.cantacard.data.Store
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
    miss: SearchMiss,
    onOpen: (Card) -> Unit,
    onAdd: (StoreChoice) -> Unit,
) {
    val focusManager = LocalFocusManager.current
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
                    text = stringResource(R.string.list_no_results, query.trim()),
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
            AddStoreRow(store, onAdd)
        }
        item(key = "other") {
            AddOtherRow(miss.newName, onAdd)
        }
    }
}

private fun LazyListScope.title(key: String, text: Int) = item(key = "title-$key") { SearchTitle(text) }

/**
 * Proposte per la ricerca [query] ([shown] = tessere che la lista mostra già); `null` senza ricerca o
 * finché il catalogo non è letto (un attimo). [cards]: tutte, archiviate comprese (non il cestino).
 */
@Composable
internal fun rememberSearchMiss(query: String, cards: List<Card>?, shown: List<Card>?): SearchMiss? {
    if (query.isBlank() || cards == null || shown == null) return null
    val catalog by LocalContext.current.app.catalog.catalog.collectAsState()
    val stores = catalog?.stores ?: return null
    return remember(cards, stores, query, shown) { SearchMiss.of(cards, stores, query, shown) }
}

/**
 * Sotto le tessere trovate dalla ricerca, nella stessa griglia: "Vuoi aggiungerne un'altra?" con le
 * stesse righe. [pullUp] riduce lo spazio tra le righe, più largo per le tessere.
 */
internal fun LazyGridScope.addAnother(miss: SearchMiss, pullUp: Modifier, onAdd: (StoreChoice) -> Unit) {
    item(key = "title-add", span = { GridItemSpan(maxLineSpan) }) {
        SearchTitle(R.string.search_add_another_title)
    }
    items(miss.stores, key = { "store-${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { store ->
        Box(pullUp) { AddStoreRow(store, onAdd) }
    }
    item(key = "other", span = { GridItemSpan(maxLineSpan) }) {
        Box(pullUp) { AddOtherRow(miss.newName, onAdd) }
    }
}

@Composable
private fun AddStoreRow(store: Store, onAdd: (StoreChoice) -> Unit) {
    val focusManager = LocalFocusManager.current
    StoreRow(
        store = store,
        selected = false,
        onClick = {
            focusManager.clearFocus()
            onAdd(StoreChoice(store.id, store.name))
        },
        logo = rememberStoreLogo(store, download = false),
    )
}

@Composable
private fun AddOtherRow(name: String?, onAdd: (StoreChoice) -> Unit) {
    val focusManager = LocalFocusManager.current
    OtherStoreRow(
        query = name.orEmpty(),
        selected = false,
        onClick = {
            focusManager.clearFocus()
            onAdd(StoreChoice(storeId = null, name = name))
        },
    )
}

@Composable
private fun SearchTitle(text: Int) {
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
