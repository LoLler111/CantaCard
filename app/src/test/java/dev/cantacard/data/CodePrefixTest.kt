package dev.cantacard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Numeri inventati, con la forma di quelli di OVS: 9 cifre stampate, `99999` davanti nel codice. */
class CodePrefixTest {

    private val prefix = CodePrefix("99999", 9)

    @Test
    fun typedAndScannedNumbersGiveTheSameCodeAndTheSameText() {
        for (number in listOf("123456789", "123 456 789", "99999123456789")) {
            assertEquals("99999123456789", prefix.content(number, CodeFormat.CODE_128).filterNot { it == ' ' })
        }
        assertEquals("123456789", prefix.visible("99999123456789", CodeFormat.CODE_128))
        assertEquals("123 456 789", prefix.visible("123 456 789", CodeFormat.CODE_128))
        // Un numero di 9 cifre che comincia con 99999 resta intero in chiaro.
        assertEquals("999991234", prefix.visible("999991234", CodeFormat.CODE_128))
        assertEquals("99999999991234", prefix.content("999991234", CodeFormat.CODE_128))
    }

    @Test
    fun otherNumbersStayAsTheyAre() {
        for (number in listOf("", "12345678", "1234567890", "ABC456789", "12345123456789")) {
            assertEquals(number, prefix.content(number, CodeFormat.CODE_128))
            assertEquals(number, prefix.visible(number, CodeFormat.CODE_128))
        }
        assertEquals("123456789", prefix.content("123456789", CodeFormat.QR_CODE))
        assertEquals("123456789", prefix.content("123456789", null))
    }

    @Test
    fun wrongCatalogValuesAreIgnored() {
        assertEquals(prefix, CodePrefix.of("99999", 9))
        assertNull(CodePrefix.of(null, 9))
        assertNull(CodePrefix.of("99a", 9))
        assertNull(CodePrefix.of("99999", 0))
    }

    @Test
    fun duplicatesIgnoreThePrefix() {
        val typed = Card(id = "1", name = "OVS", number = "123456789", formatName = "CODE_128", color = 0, storeId = "ovs")
        assertNotNull(
            CardQuery.findDuplicate(listOf(typed), "99999123456789", CodeFormat.CODE_128, "ovs", "OVS", codePrefix = prefix),
        )
        assertNull(CardQuery.findDuplicate(listOf(typed), "99999123456789", CodeFormat.CODE_128, "ovs", "OVS"))
    }
}
