package dev.cantacard

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.cantacard.data.Card
import dev.cantacard.data.CodePrefix
import dev.cantacard.ui.card.ShowCardScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Negozi col prefisso nel codice (es. OVS): in chiaro si vede il numero senza, dallo schermo si legge
 * il codice completo. Solo la schermata, con una tessera inventata: nessuna icona scaricata.
 */
@RunWith(AndroidJUnit4::class)
class CodePrefixScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun typedNumberHasThePrefixInTheBarcode() = assertShown("123456789")

    @Test
    fun scannedNumberIsShownWithoutThePrefix() = assertShown("99999123456789")

    private fun assertShown(number: String) {
        val card = Card(id = "prova", name = "Prova", number = number, formatName = "CODE_128", color = 0xFF0F766E.toInt())
        compose.setContent {
            ShowCardScreen(
                card = card,
                codePrefix = CodePrefix("99999", 9),
                onBack = {},
                onToggleFavorite = {},
                onEdit = {},
                onDelete = {},
                onArchive = {},
            )
        }
        assertTrue(compose.onAllNodesWithTextExists("123456789"))
        assertFalse(compose.onAllNodesWithTextExists("99999123456789"))
        assertEquals("99999123456789", compose.readCodeOnScreen()?.text)
    }
}
