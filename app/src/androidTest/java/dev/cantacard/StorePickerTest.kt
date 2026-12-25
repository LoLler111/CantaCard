package dev.cantacard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.cantacard.data.Catalog
import dev.cantacard.data.CatalogRepository
import dev.cantacard.data.Store
import dev.cantacard.ui.CantaCardTheme
import dev.cantacard.ui.store.StoreChoice
import dev.cantacard.ui.store.StorePickerScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Scelta del negozio con un catalogo inventato (nessun sito, quindi nessun logo scaricato). */
@RunWith(AndroidJUnit4::class)
class StorePickerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val picked = mutableListOf<StoreChoice>()
    private var photos = 0

    private val catalog = Catalog(
        1,
        listOf(
            Store("zqx-salute", "Zqx salute", generic = true, symbol = "health"),
            Store("zqx-pane", "Zqx pane", color = 0xFFB91C1C.toInt()),
            Store("zqx-fiori", "Zqx fiori", color = 0xFFF7CE02.toInt()),
        ),
    )

    @Test
    fun everyEntryCanBeChosen() {
        show()
        compose.onNodeWithText(text(R.string.store_other)).performClick()
        compose.onNodeWithText(text(R.string.multi_row_title)).performClick()
        compose.onNodeWithContentDescription("Zqx salute").performClick()
        compose.onNodeWithText("Zqx pane").performClick()
        compose.runOnIdle {
            assertEquals(1, photos)
            assertEquals(
                listOf(StoreChoice(null, null), StoreChoice("zqx-salute", "Zqx salute"), StoreChoice("zqx-pane", "Zqx pane")),
                picked,
            )
        }
    }

    @Test
    fun searchOffersTheTypedName() {
        show()
        compose.onNode(hasSetTextAction()).performTextInput("zqx fio")
        compose.onNodeWithText("Zqx fiori").assertIsDisplayed()
        compose.onNodeWithText("Zqx pane").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.multi_row_title)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.store_other)).performClick()
        compose.runOnIdle { assertEquals(listOf(StoreChoice(null, "zqx fio")), picked) }
    }

    private fun show() = compose.setContent {
        CantaCardTheme {
            StorePickerScreen(
                catalog = catalog,
                selectedId = null,
                showSelection = false,
                onPick = { picked += it },
                onBack = {},
                onUpdate = { CatalogRepository.UpdateResult.UP_TO_DATE },
                onMulti = { photos++ },
            )
        }
    }

    private fun text(id: Int) = compose.activity.getString(id)
}
