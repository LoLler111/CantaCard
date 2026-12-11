package dev.cantacard.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalDataTest {

    @Test
    fun recognizesTaxCodes() {
        assertTrue(PersonalData.hasTaxCode("RSSMRA85T10A562S"))
        assertTrue(PersonalData.hasTaxCode("rssmra85t10a562s"))
        assertTrue(PersonalData.hasTaxCode("RSS MRA 85T10 A562S"))
        // Omocodia: cifre sostituite da lettere.
        assertTrue(PersonalData.hasTaxCode("RSSMRA85T10A56NS"))
        assertTrue(PersonalData.hasTaxCode("CF:RSSMRA85T10A562S;"))
    }

    @Test
    fun ordinaryCardNumbersAreNotTaxCodes() {
        assertFalse(PersonalData.hasTaxCode("8001234567890"))
        assertFalse(PersonalData.hasTaxCode("ABCDEF"))
        assertFalse(PersonalData.hasTaxCode("FIDATY1234567890"))
        // Mese non valido (Z).
        assertFalse(PersonalData.hasTaxCode("RSSMRA85Z10A562S"))
    }

    @Test
    fun personalFromCatalogOrFromTheCode() {
        val health = Store("tesserasanitaria", "Tessera sanitaria", generic = true, personal = true)
        val shop = Store("conad", "Conad")
        assertTrue(PersonalData.isPersonal("80380001234567890123", health))
        assertTrue(PersonalData.isPersonal("RSSMRA85T10A562S", null))
        assertFalse(PersonalData.isPersonal("8001234567890", shop))
        assertFalse(PersonalData.isPersonal("8001234567890", null))
    }
}
