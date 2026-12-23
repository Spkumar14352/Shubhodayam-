package com.example.phase4d

import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleDeity
import com.example.data.temple.TempleRadiusFilter
import com.example.data.temple.TempleSortMode
import com.example.data.temple.TempleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4DTempleCatalogTest {

    private val hyderabad = CityData.defaultCity

    @Test
    fun catalogPassesFullValidationWithBalancedApAndTsCoverage() {
        val errors = TempleCatalog.validateCatalog()
        assertTrue("Expected zero TempleCatalog validation errors, got: $errors", errors.isEmpty())
        assertEquals(24, TempleCatalog.entries.size)
        assertEquals(12, TempleCatalog.entries.count { it.state == TempleState.ANDHRA_PRADESH })
        assertEquals(12, TempleCatalog.entries.count { it.state == TempleState.TELANGANA })
        assertEquals(TempleCatalog.entries.size, TempleCatalog.validIds().size)
        assertTrue(TempleCatalog.entries.all { it.officialSourceUrl.startsWith("https://") })
        assertTrue(TempleCatalog.entries.all { it.latitude in 12.0..20.0 && it.longitude in 76.0..85.0 })
    }

    @Test
    fun searchAndFiltersWorkBilinguallyAcrossStateDeityRadiusFavoritesAndVisited() {
        val teluguSearch = TempleCatalog.filterAndSort(
            query = "తిరుమల",
            originLat = hyderabad.latitude,
            originLon = hyderabad.longitude
        )
        assertEquals(1, teluguSearch.size)
        assertEquals("ap_tirumala_venkateswara", teluguSearch.first().temple.id)

        val apOnly = TempleCatalog.filterAndSort(
            stateFilter = TempleState.ANDHRA_PRADESH,
            originLat = hyderabad.latitude,
            originLon = hyderabad.longitude
        )
        assertEquals(12, apOnly.size)
        assertTrue(apOnly.all { it.temple.state == TempleState.ANDHRA_PRADESH })

        val shivaTs = TempleCatalog.filterAndSort(
            stateFilter = TempleState.TELANGANA,
            deityFilter = TempleDeity.SHIVA,
            originLat = hyderabad.latitude,
            originLon = hyderabad.longitude
        )
        assertTrue(shivaTs.isNotEmpty())
        assertTrue(shivaTs.all { it.temple.state == TempleState.TELANGANA && it.temple.deity == TempleDeity.SHIVA })

        val nearHyd = TempleCatalog.filterAndSort(
            radiusFilter = TempleRadiusFilter.KM_50,
            originLat = hyderabad.latitude,
            originLon = hyderabad.longitude
        )
        assertTrue(nearHyd.any { it.temple.id == "ts_hyderabad_birla_mandir" })
        assertFalse(nearHyd.any { it.temple.id == "ap_tirumala_venkateswara" })

        val favsOnly = TempleCatalog.filterAndSort(
            favoritesOnly = true,
            favoriteIds = setOf("ts_yadadri_narasimha"),
            originLat = hyderabad.latitude,
            originLon = hyderabad.longitude
        )
        assertEquals(listOf("ts_yadadri_narasimha"), favsOnly.map { it.temple.id })

        val byName = TempleCatalog.filterAndSort(
            sortMode = TempleSortMode.NAME,
            originLat = hyderabad.latitude,
            originLon = hyderabad.longitude
        )
        assertEquals(byName.map { it.temple.nameEn.lowercase() }.sorted(), byName.map { it.temple.nameEn.lowercase() })
    }

    @Test
    fun nearbyTemplesAndBilingualShareTextExcludeSelfAndIncludeOfficialSource() {
        val birla = TempleCatalog.getById("ts_hyderabad_birla_mandir")!!
        val nearby = TempleCatalog.nearbyTemples(birla, limit = 4)
        assertEquals(4, nearby.size)
        assertFalse(nearby.any { it.temple.id == birla.id })
        assertTrue(nearby.first().distanceKm <= nearby.last().distanceKm)

        val enShare = TempleCatalog.formatShareText(birla, Language.ENGLISH, 2.5)
        assertTrue(enShare.contains(birla.nameEn))
        assertTrue(enShare.contains(birla.officialSourceUrl))
        assertTrue(enShare.contains("Straight-line distance"))

        val teShare = TempleCatalog.formatShareText(birla, Language.TELUGU, 2.5)
        assertTrue(teShare.contains(birla.nameTe))
        assertTrue(teShare.contains("సరళ రేఖ దూరం"))
    }
}
