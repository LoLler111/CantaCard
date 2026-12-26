package dev.cantacard.ui.store

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cantacard.R
import dev.cantacard.data.CardColors
import dev.cantacard.data.Catalog
import dev.cantacard.data.CatalogRepository.UpdateResult
import dev.cantacard.data.Store
import dev.cantacard.data.StoreQuery
import dev.cantacard.image.CardImage
import dev.cantacard.image.IconColors
import dev.cantacard.image.Logo
import dev.cantacard.image.StoreSymbols
import dev.cantacard.ui.Brand
import dev.cantacard.ui.SectionLabelStyle
import dev.cantacard.ui.components.CardArt
import dev.cantacard.ui.components.LogoPanel
import dev.cantacard.ui.components.SearchField
import dev.cantacard.ui.components.bleed
import dev.cantacard.ui.contentColorOn
import dev.cantacard.ui.headerColor
import dev.cantacard.ui.lighten
import dev.cantacard.ui.rememberFestive
import dev.cantacard.ui.snowflakes
import kotlinx.coroutines.launch

/** Scelta fatta: un negozio del catalogo, oppure "Altro negozio" ([storeId] `null`). */
data class StoreChoice(val storeId: String?, val name: String?)

/**
 * Elenco dei negozi con ricerca (stile Google Wallet). "Altro negozio" è sempre in cima,
 * anche durante la ricerca: se il negozio non c'è, il testo cercato diventa il nome.
 */
@Composable
fun StorePickerScreen(
    catalog: Catalog?,
    /** Negozio attuale, evidenziato solo se [showSelection] (cambio negozio di una tessera). */
    selectedId: String?,
    showSelection: Boolean,
    onPick: (StoreChoice) -> Unit,
    onBack: () -> Unit,
    onUpdate: suspend () -> UpdateResult,
    /** «Più tessere da una foto»: solo nell'aggiunta, `null` nel cambio negozio. */
    onMulti: (() -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val stores = remember(catalog, query) { catalog?.let { StoreQuery.search(it.stores, query) } }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val resources = LocalContext.current.resources
    val trimmed = query.trim()

    fun update() {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(resources.getString(R.string.catalog_updating)) }
            val result = onUpdate()
            snackbar.currentSnackbarData?.dismiss()
            val message = when (result) {
                UpdateResult.UPDATED -> resources.getString(R.string.catalog_updated)
                UpdateResult.UP_TO_DATE -> resources.getString(R.string.catalog_up_to_date)
                UpdateResult.FAILED -> resources.getString(R.string.catalog_update_failed)
            }
            snackbar.showSnackbar(message)
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            Header(
                query = query,
                onQueryChange = { query = it },
                onBack = onBack,
                onUpdate = ::update,
            )
            LazyColumn(
                contentPadding = PaddingValues(start = SIDE_PADDING, end = SIDE_PADDING, top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                item(key = "other") {
                    val other = {
                        focusManager.clearFocus()
                        onPick(StoreChoice(storeId = null, name = trimmed.ifEmpty { null }))
                    }
                    if (onMulti != null && trimmed.isEmpty()) {
                        QuickActions(
                            onOther = other,
                            onMulti = {
                                focusManager.clearFocus()
                                onMulti()
                            },
                        )
                    } else {
                        OtherStoreRow(query = trimmed, selected = showSelection && selectedId == null, onClick = other)
                    }
                }
                if (stores != null) {
                    if (stores.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                text = stringResource(R.string.store_no_results, trimmed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                            )
                        }
                    } else {
                        // Prima le poche tessere che non sono di un negozio (tessera sanitaria,
                        // biblioteca...), su una riga che scorre di lato: così si vedono anche senza
                        // cercarle e i negozi cominciano subito sotto.
                        // Nell'ordine del catalogo (prima la tessera sanitaria), non per nome: della
                        // riga si vedono solo le prime.
                        val shops = stores.filterNot { it.generic }
                        val generic = stores.filter { it.generic }.sortedBy { catalog?.stores?.indexOf(it) }
                        val pick = { store: Store ->
                            focusManager.clearFocus()
                            onPick(StoreChoice(storeId = store.id, name = store.name))
                        }
                        val current = selectedId.takeIf { showSelection }
                        if (generic.isNotEmpty()) {
                            item(key = "section-generic") { SectionTitle(R.string.store_section_generic) }
                            item(key = "generic") { GenericRow(generic, current, pick) }
                        }
                        if (shops.isNotEmpty()) {
                            item(key = "section") { SectionTitle(R.string.store_section) }
                            items(shops, key = { it.id }) { store ->
                                StoreRow(store = store, selected = store.id == current, onClick = { pick(store) })
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding(),
        )
    }
}

@Composable
private fun SectionTitle(title: Int) {
    Text(
        text = stringResource(title).uppercase(),
        style = SectionLabelStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun Header(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onUpdate: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(headerColor)
            .snowflakes(rememberFestive()),
    ) {
        Column(
            Modifier
                .statusBarsPadding()
                .padding(start = 8.dp, end = 8.dp, top = 0.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back), tint = Color.White)
                }
                Text(
                    text = stringResource(R.string.store_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                )
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(
                            painterResource(R.drawable.ic_more_vert),
                            stringResource(R.string.more_options),
                            tint = Color.White,
                            // Più grande del solito (24 dp), come nella lista.
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.catalog_update)) },
                            onClick = {
                                menu = false
                                onUpdate()
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = R.string.store_search_hint,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
internal fun OtherStoreRow(query: String, selected: Boolean, onClick: () -> Unit) {
    PickerRow(onClick = onClick, selected = selected) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brand.Coral),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.store_other), style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (query.isEmpty()) stringResource(R.string.store_other_hint)
                else stringResource(R.string.store_other_named, query),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** «Altro negozio» e «Più tessere da una foto» affiancate; una sotto l'altra con il testo ingrandito. */
@Composable
private fun QuickActions(onOther: () -> Unit, onMulti: () -> Unit) {
    if (LocalDensity.current.fontScale > 1.15f) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OtherStoreRow(query = "", selected = false, onClick = onOther)
            QuickAction(R.string.multi_row_title, R.drawable.ic_image, MaterialTheme.colorScheme.primary, onMulti, Modifier.fillMaxWidth())
        }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.height(IntrinsicSize.Max),
    ) {
        val half = Modifier.weight(1f).fillMaxHeight()
        QuickAction(R.string.store_other, R.drawable.ic_add, Brand.Coral, onOther, half)
        QuickAction(R.string.multi_row_title, R.drawable.ic_image, MaterialTheme.colorScheme.primary, onMulti, half)
    }
}

@Composable
private fun QuickAction(title: Int, icon: Int, color: Color, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 60.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color),
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Tessere che non sono di un negozio, a cornice come nella lista delle tessere, in una riga che scorre di lato. */
@Composable
private fun GenericRow(stores: List<Store>, selectedId: String?, onPick: (Store) -> Unit) {
    // Cambio negozio: la riga si apre sulla voce attuale.
    val state = rememberLazyListState(stores.indexOfFirst { it.id == selectedId }.coerceAtLeast(0))
    // Le tessere seguono in parte il testo di Android, altrimenti i nomi non ci stanno.
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val tile = Modifier.size(136.dp * scale.coerceAtMost(1.6f), 100.dp * scale)
    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = SIDE_PADDING),
        modifier = Modifier
            .bleed(SIDE_PADDING)
            .fillMaxWidth(),
    ) {
        items(stores, key = { it.id }) { store ->
            GenericTile(store, store.id == selectedId, { onPick(store) }, tile)
        }
    }
}

@Composable
private fun GenericTile(store: Store, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val description = if (selected) "${store.name}, ${stringResource(R.string.store_selected)}" else store.name
    Box(
        modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        CardArt(
            name = store.name,
            initial = store.initial,
            color = Color(storeRowColor(store, null)),
            favorite = false,
            image = rememberSymbol(store),
            nameAsLogo = true,
            modifier = Modifier.fillMaxSize(),
        )
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = Color(0xFF14201E),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
            Box(Modifier.fillMaxSize().border(3.dp, MaterialTheme.colorScheme.onSurface, shape))
        }
    }
}

/** Simbolo disegnato da noi delle voci senza sito (tessera sanitaria); `null` per i negozi. */
@Composable
private fun rememberSymbol(store: Store): CardImage? {
    val context = LocalContext.current
    return remember(store.symbol) {
        StoreSymbols.render(context, store.symbol)?.let { CardImage(it.asImageBitmap(), isPhoto = false, Logo.of(it)) }
    }
}

/**
 * Riga di un negozio, a cornice come le tessere della lista ma su una riga sola, per non confondere
 * le due schermate: logo in un riquadro bianco a sinistra, nome a destra. Il colore è quello che avrà
 * la tessera (quello del logo scaricato, come nel modulo, altrimenti quello del catalogo o del nome).
 */
@Composable
internal fun StoreRow(
    store: Store,
    selected: Boolean,
    onClick: () -> Unit,
    image: CardImage? = rememberStoreLogo(store),
) {
    val background = remember(store, image) { Color(storeRowColor(store, image?.bitmap)) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = background,
        contentColor = contentColorOn(background),
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(5.dp)) {
            LogoPanel(
                initial = store.initial,
                color = background,
                // Un'icona larga conta come foto e non ha il logo già rifilato: qui resta un logo.
                logo = rememberSymbol(store)?.logo
                    ?: remember(image) { image?.run { logo ?: Logo.of(bitmap.asAndroidBitmap()) } },
                // Lato dell'icona nel tondo bianco usato prima della cornice.
                formerSide = 30.dp,
                padding = 6.dp,
                modifier = Modifier
                    .size(104.dp, 54.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .clearAndSetSemantics {},
            )
            Text(
                text = store.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            )
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = stringResource(R.string.store_selected),
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
    }
}

private fun storeRowColor(store: Store, logo: ImageBitmap?): Int =
    logo?.let { IconColors.dominant(it.asAndroidBitmap(), store.color) }
        ?: store.color
        ?: CardColors.forName(store.name)

/** Riquadro bianco di una riga che non è un negozio ("Altro negozio", tessere già salvate). */
@Composable
internal fun PickerRow(
    onClick: () -> Unit,
    selected: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLowest,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) { content() }
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = stringResource(R.string.store_selected),
                    tint = colors.primary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

private val SIDE_PADDING = 16.dp

/**
 * Tondo pieno col colore del negozio e la sua iniziale (nessun logo incluso nell'APK); con il logo
 * scaricato dal sito del negozio ([rememberStoreLogo]), il logo su un tondo bianco. Per le voci con
 * un simbolo disegnato da noi ([StoreSymbols], es. la tessera sanitaria), il simbolo su un tondo
 * chiaro del loro colore (su bianco sparirebbe nelle righe bianche). Usato nel modulo della tessera.
 */
@Composable
fun StoreBadge(
    store: Store,
    size: Dp,
    modifier: Modifier = Modifier,
    logo: ImageBitmap? = rememberStoreLogo(store)?.bitmap,
) {
    if (logo != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        ) {
            Image(
                bitmap = logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.padding(size * 0.16f).fillMaxSize(),
            )
        }
        return
    }
    val symbol = StoreSymbols.drawable(store.symbol)
    if (symbol != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(store.color ?: CardColors.forName(store.name)).lighten(0.85f)),
        ) {
            Image(
                painter = painterResource(symbol),
                contentDescription = null,
                modifier = Modifier.padding(size * 0.14f).fillMaxSize(),
            )
        }
        return
    }
    val background = Color(store.color ?: CardColors.forName(store.name))
    val onBackground = contentColorOn(background)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
    ) {
        Text(
            text = store.initial,
            color = onBackground,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}
