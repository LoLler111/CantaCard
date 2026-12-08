package dev.cantacard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnedPlacesTest {

    private val conadLat = 45.46421
    private val conadLon = 9.18951

    @Test
    fun firstOpeningAddsSnappedPlace() {
        val places = LearnedPlaces.record(emptyList(), conadLat, conadLon, today = 100)!!
        val place = places.single()
        assertEquals(1, place.visits)
        assertEquals(100L, place.lastDay)
        // Sulla griglia di ~50 m: al massimo 4 decimali e vicino al punto vero.
        assertEquals(place.lat, Math.round(place.lat * 10_000) / 10_000.0, 0.0)
        assertTrue(LearnedPlaces.distance(place.lat, place.lon, conadLat, conadLon) < 40)
    }

    @Test
    fun oneVisitPerDayAtTheSamePlace() {
        val first = LearnedPlaces.record(emptyList(), conadLat, conadLon, today = 100)!!
        // Stesso giorno, pochi metri più in là: niente da salvare.
        assertNull(LearnedPlaces.record(first, conadLat + 0.0002, conadLon, today = 100))
        val next = LearnedPlaces.record(first, conadLat + 0.0002, conadLon, today = 101)!!
        assertEquals(2, next.single().visits)
        assertEquals(101L, next.single().lastDay)
    }

    @Test
    fun farAwayIsANewPlace() {
        val first = LearnedPlaces.record(emptyList(), conadLat, conadLon, today = 100)!!
        val two = LearnedPlaces.record(first, conadLat + 0.01, conadLon, today = 100)!! // ~1,1 km
        assertEquals(2, two.size)
    }

    @Test
    fun keepsMostVisitedPlacesAndForgetsOldOnes() {
        var places = emptyList<CardPlace>()
        for (i in 0 until LearnedPlaces.MAX_PLACES) places = LearnedPlaces.record(places, conadLat + i * 0.01, conadLon, today = 100)!!
        // Il primo luogo diventa il più frequentato.
        places = LearnedPlaces.record(places, conadLat, conadLon, today = 101)!!
        places = LearnedPlaces.record(places, conadLat + 0.5, conadLon, today = 102)!!
        assertEquals(LearnedPlaces.MAX_PLACES, places.size)
        assertTrue(places.any { it.visits == 2 })
        // Dopo più di MAX_AGE_DAYS senza visite si dimentica tutto il resto.
        val later = LearnedPlaces.record(places, 40.0, 14.0, today = 102 + LearnedPlaces.MAX_AGE_DAYS + 1)!!
        assertEquals(1, later.size)
    }

    @Test
    fun mergeUnitesPlacesAndKeepsHighestCounts() {
        val a = listOf(CardPlace(45.4645, 9.1895, visits = 3, lastDay = 100))
        val b = listOf(CardPlace(45.4645, 9.1895, visits = 1, lastDay = 120), CardPlace(41.9, 12.5, visits = 1, lastDay = 110))
        val merged = LearnedPlaces.merge(a, 0, b, 0)
        assertEquals(2, merged.size)
        val milano = merged.first { it.lat == 45.4645 }
        assertEquals(3, milano.visits)
        assertEquals(120L, milano.lastDay)
        // L'ordine non dipende da chi è "a" e chi "b".
        assertEquals(merged, LearnedPlaces.merge(b, 0, a, 0))
    }

    @Test
    fun forgetWinsOverOlderPlacesFromTheOtherCopy() {
        val other = listOf(CardPlace(45.4645, 9.1895, visits = 5, lastDay = 100))
        // Dimenticati il giorno 150 su questo telefono: i luoghi visti prima non tornano...
        assertEquals(emptyList<CardPlace>(), LearnedPlaces.merge(emptyList(), 150, other, 0))
        // ...quelli visti dopo sì.
        val after = listOf(CardPlace(41.9, 12.5, visits = 1, lastDay = 160))
        assertEquals(after, LearnedPlaces.merge(emptyList(), 150, after, 0))
    }

    @Test
    fun nearestIgnoresExpiredPlaces() {
        val places = listOf(CardPlace(45.4645, 9.1895, visits = 2, lastDay = 0))
        assertNull(LearnedPlaces.nearest(places, 45.4645, 9.1895, today = LearnedPlaces.MAX_AGE_DAYS + 1))
        assertNotNull(LearnedPlaces.nearest(places, 45.4645, 9.1895, today = 10))
    }

    @Test
    fun aPlaceCountsFromTheSecondDay() {
        val first = LearnedPlaces.record(emptyList(), conadLat, conadLon, today = 100)!!
        // Aperta una volta sola (es. a casa per leggere il numero): non conta ancora.
        assertNull(LearnedPlaces.nearest(first, conadLat, conadLon, today = 100))
        val second = LearnedPlaces.record(first, conadLat, conadLon, today = 101)!!
        assertNotNull(LearnedPlaces.nearest(second, conadLat, conadLon, today = 101))
    }

    @Test
    fun hiddenPlaceIsNotShownNorLearnedAgain() {
        var places = LearnedPlaces.record(emptyList(), conadLat, conadLon, today = 100)!!
        places = LearnedPlaces.record(places, conadLat, conadLon, today = 101)!!
        val far = LearnedPlaces.record(places, conadLat + 0.01, conadLon, today = 101)!! // ~1,1 km, altro luogo
        val hidden = LearnedPlaces.hide(far, conadLat, conadLon, radius = 150.0, today = 102)!!
        assertEquals(1, hidden.count { it.hidden })
        assertNull(LearnedPlaces.nearest(hidden, conadLat, conadLon, today = 102))
        // Riaperta qui nei giorni dopo: non torna, il promemoria resta vivo.
        var again = hidden
        for (day in 103L..106L) again = LearnedPlaces.record(again, conadLat, conadLon, today = day)!!
        val spot = again.single { it.hidden }
        assertEquals(106L, spot.lastDay)
        assertEquals(2, spot.visits)
        assertNull(LearnedPlaces.nearest(again, conadLat, conadLon, today = 106))
        // Niente da nascondere lontano dai luoghi imparati.
        assertNull(LearnedPlaces.hide(again, 40.0, 14.0, radius = 300.0, today = 106))
    }

    @Test
    fun hiddenWinsInMergeAndSurvivesTheLimit() {
        val phone = listOf(CardPlace(45.4645, 9.1895, visits = 3, lastDay = 100, hidden = true))
        val file = listOf(CardPlace(45.4645, 9.1895, visits = 4, lastDay = 120))
        val merged = LearnedPlaces.merge(phone, 0, file, 0).single()
        assertTrue(merged.hidden)
        assertEquals(4, merged.visits)
        assertEquals(merged, LearnedPlaces.merge(file, 0, phone, 0).single())
        // Troppi luoghi, tutti più frequentati del nascosto: il nascosto resta, se no si reimparerebbe.
        val rarelyHidden = listOf(CardPlace(45.4645, 9.1895, visits = 1, lastDay = 100, hidden = true))
        val busy = (1..LearnedPlaces.MAX_PLACES).map { CardPlace(40.0 + it * 0.01, 14.0, visits = 5, lastDay = 200) }
        val kept = LearnedPlaces.merge(rarelyHidden, 0, busy, 0)
        assertEquals(LearnedPlaces.MAX_PLACES, kept.size)
        assertTrue(kept.any { it.hidden })
    }

    @Test
    fun placesSurviveJsonAndSyncDoesNotNeedAnEdit() {
        val card = Card(
            id = "a", name = "Conad", number = "1", formatName = "EAN_13", color = 0xFF112233.toInt(), updatedAt = 50,
            places = listOf(CardPlace(45.4645, 9.1895, visits = 2, lastDay = 100), CardPlace(41.9, 12.5, visits = 1, lastDay = 95, hidden = true)),
            placesReset = 90,
        )
        val back = CardJson.decode(CardJson.encode(listOf(card))).cards.single()
        assertEquals(card, back)
        // Sul file una copia senza luoghi ma modificata dopo: vince la modifica, i luoghi restano.
        val remote = card.copy(name = "Conad City", updatedAt = 60, places = emptyList(), placesReset = 0)
        val merged = SyncMerge.merge(CardSnapshot(listOf(card)), CardSnapshot(listOf(remote)), now = 1).snapshot.cards.single()
        assertEquals("Conad City", merged.name)
        assertEquals(card.places, merged.places)
        assertEquals(90L, merged.placesReset)
    }

    @Test
    fun backupRestoreKeepsPlacesOfBothCopies() {
        val phone = Card(
            id = "a", name = "Conad", number = "1", formatName = "EAN_13", color = 0xFF112233.toInt(), updatedAt = 50,
            places = listOf(CardPlace(45.4645, 9.1895, lastDay = 100)),
        )
        val backup = phone.copy(places = listOf(CardPlace(41.9, 12.5, lastDay = 90)))
        val result = BackupMerge.merge(listOf(phone), listOf(backup), RestoreMode.ADD)
        assertEquals(2, result.cards.single().places.size)
        assertEquals(1, result.duplicates)
    }

    @Test
    fun malformedPlacesAreSkipped() {
        val json = """{"version":1,"cards":[{"id":"a","number":"1","format":"EAN_13","places":[
            {"lat":45.1,"lon":9.1,"n":2,"day":5},{"lat":"x","lon":9},{"lat":95,"lon":9},"nonsense",{"lat":41.9,"lon":12.5}
        ]}]}"""
        val places = CardJson.decode(json).cards.single().places
        assertEquals(listOf(CardPlace(45.1, 9.1, 2, 5), CardPlace(41.9, 12.5, 1, 0)), places)
    }
}
