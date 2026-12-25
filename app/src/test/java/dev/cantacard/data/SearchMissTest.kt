package dev.cantacard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchMissTest {

    private val stores = listOf(
        Store("brico", "Tecno Prova", aliases = listOf("Brico Prova")),
        Store("moda", "Moda Prova"),
    )

    private fun card(id: String, name: String, storeId: String? = null, number: String = "123", archived: Boolean = false) =
        Card(id = id, name = name, number = number, formatName = "CODE_128", color = 0, storeId = storeId, archived = archived)

    private fun miss(query: String, vararg cards: Card) = SearchMiss.of(cards.toList(), stores, query)

    @Test
    fun proposesTheCatalogStoreAndTheTypedName() {
        val miss = miss(" moda ", card("1", "Altra"))
        assertEquals(emptyList<Card>(), miss.owned)
        assertEquals(listOf("moda"), miss.stores.map { it.id })
        assertEquals("moda", miss.newName)
    }

    @Test
    fun unknownStoreKeepsOnlyTheTypedName() {
        val miss = miss("Panificio inventato")
        assertEquals(emptyList<Store>(), miss.stores)
        assertEquals("Panificio inventato", miss.newName)
    }

    @Test
    fun ownedCardsComeFirstButTheSameStoreCanBeAddedAgain() {
        // Nome cercato = alias del negozio: la ricerca per nome non trova la tessera.
        val byAlias = miss("brico prova", card("1", "Tecno Prova", storeId = "brico"))
        assertEquals(listOf("1"), byAlias.owned.map { it.id })
        assertEquals(listOf("brico"), byAlias.stores.map { it.id })
        // Archiviata: trovata per nome e per negozio, ma una volta sola.
        val archived = miss("moda", card("2", "Moda Prova", storeId = "moda", archived = true))
        assertEquals(listOf("2"), archived.owned.map { it.id })
        assertEquals(listOf("moda"), archived.stores.map { it.id })
    }

    @Test
    fun cardsFoundByLabelOrNumberProposeTheirStore() {
        val mine = card("1", "Spesa mamma", storeId = "moda", number = "987654321")
        fun stores(query: String) = SearchMiss.of(listOf(mine), stores, query, shown = listOf(mine)).stores.map { it.id }
        assertEquals(listOf("moda"), stores("spesa"))
        assertEquals(listOf("moda"), stores("987654321"))
        // Se il testo è il nome di un negozio vale quello.
        assertEquals(listOf("brico"), stores("tecno"))
    }

    @Test
    fun hiddenStoresFindTheirCardsButAreNotProposed() {
        val withHidden = stores + Store("vecchia", "Voce ritirata", aliases = listOf("Vecchio nome"), hidden = true)
        val mine = card("1", "Mia", storeId = "vecchia")
        val byAlias = SearchMiss.of(listOf(mine), withHidden, "vecchio nome")
        assertEquals(listOf("1"), byAlias.owned.map { it.id })
        assertEquals(emptyList<Store>(), byAlias.stores)
        assertEquals(emptyList<Store>(), SearchMiss.of(listOf(mine), withHidden, "mia", shown = listOf(mine)).stores)
    }

    @Test
    fun aCardNumberIsNotAName() {
        assertNull(miss("8001234 567890").newName)
        // Poche cifre possono essere il nome di un negozio.
        assertEquals("99", miss("99").newName)
    }

    @Test
    fun punctuationDoesNotListTheWholeCatalog() {
        assertEquals(emptyList<Store>(), miss("?!").stores)
    }
}
