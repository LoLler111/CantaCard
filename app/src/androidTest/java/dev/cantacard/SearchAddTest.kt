package dev.cantacard

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Ricerca nella lista: propone sempre di aggiungere la tessera, sotto quelle trovate; se non ne trova,
 * mostra prima quella che c'è già e non si vedeva. Voci del catalogo senza sito ("Musei"), quindi nessuna icona scaricata.
 */
@RunWith(AndroidJUnit4::class)
class SearchAddTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val cards = TestCards()
    private val app = cards.app

    @Before
    fun setUp() {
        cards.firstInList()
        cards.add("Prova Visibile", "SEARCH-1", "CODE_128", favorite = true, lastUsed = TestCards.usedIn(1))
    }

    @After
    fun tearDown() = cards.clear()

    @Test
    fun unknownStoreOpensTheFormWithTheTypedName() {
        ActivityScenario.launch(MainActivity::class.java).use {
            search("Zqx panificio")
            waitFor(app.getString(R.string.list_no_results, "Zqx panificio"))
            waitFor(app.getString(R.string.search_add_title).uppercase())
            compose.onNodeWithText(app.getString(R.string.store_other)).performClick()
            waitFor(app.getString(R.string.add_card_title))
            compose.onNode(nameField("Zqx panificio")).assertExists()
        }
    }

    @Test
    fun ownedCardIsShownAndTheSameStoreCanBeAdded() {
        // Archiviata, con un nome suo: "abbonamento mus" è un altro nome della voce "Musei".
        cards.add("Zqx mostre", "SEARCH-2", "CODE_128", storeId = "musei", archived = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            search("abbonamento mus")
            waitFor("Zqx mostre")
            compose.onNodeWithText(app.getString(R.string.search_owned_archived)).assertExists()
            waitFor(app.getString(R.string.search_add_another_title).uppercase())
            compose.onNodeWithText("Musei").assertExists()
            compose.onNodeWithText("Zqx mostre").performClick()
            waitFor("SEARCH-2")
        }
    }

    @Test
    fun foundCardAlsoOffersToAddAnother() {
        // Trovata dalla ricerca normale, per un nome dato dall'utente: sotto si ripropone il suo negozio.
        cards.add("Zqx mostre", "SEARCH-3", "CODE_128", favorite = true, storeId = "musei")
        ActivityScenario.launch(MainActivity::class.java).use {
            search("zqx")
            waitFor(app.getString(R.string.search_add_another_title).uppercase())
            compose.onNodeWithText("Zqx mostre").assertExists()
            compose.onNodeWithText(app.getString(R.string.store_other)).assertExists()
            compose.onNodeWithText("Musei").performClick()
            waitFor(app.getString(R.string.add_card_title))
            compose.onNode(nameField("Musei")).assertExists()
        }
    }

    @Test
    fun catalogStoreOpensTheFormWithTheStoreChosen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            search("abbonamento mus")
            waitFor("Musei")
            compose.onNodeWithText("Musei").performClick()
            waitFor(app.getString(R.string.add_card_title))
            compose.onNode(nameField("Musei")).assertExists()
        }
    }

    /** Il campo "Nome" del modulo, non quello di ricerca della lista (che contiene lo stesso testo). */
    private fun nameField(text: String) =
        hasSetTextAction() and hasText(app.getString(R.string.field_name)) and hasText(text)

    private fun search(text: String) {
        waitFor("Prova Visibile")
        compose.onNode(hasSetTextAction()).performTextInput(text)
    }

    private fun waitFor(text: String) = compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTextExists(text) }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
