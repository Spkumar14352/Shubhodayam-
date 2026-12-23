package com.example.phase4e

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.devotional.DevotionalCatalog
import com.example.data.pooja.FestivalCompanionCatalog
import com.example.data.pooja.PoojaCatalog
import com.example.data.pooja.VrathamCatalog
import com.example.data.repository.TempleUserRepository
import com.example.data.temple.TempleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4EOfflineResilienceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TempleUserRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun allOfflineCatalogsLoadCleanlyWithExpectedBaselineCounts() {
        assertEquals(23, DevotionalCatalog.entries.size)
        assertEquals(14, PoojaCatalog.entries.size)
        assertEquals(19, FestivalCompanionCatalog.entries.size)
        assertEquals(10, VrathamCatalog.entries.size)
        assertEquals(24, TempleCatalog.entries.size)
        assertTrue(TempleCatalog.validateCatalog().isEmpty())
    }

    @Test
    fun recentlyViewedHistoryIsBoundedMruAndClearable() {
        val repo = TempleUserRepository(context)
        assertFalse(repo.recordTempleViewed("non_existent_id"))

        val ids = TempleCatalog.entries.map { it.id }
        ids.forEach { assertTrue(repo.recordTempleViewed(it)) }

        assertEquals(TempleUserRepository.MAX_RECENT_HISTORY, repo.state.value.recentlyViewedIds.size)
        assertEquals(ids.last(), repo.state.value.recentlyViewedIds.first())

        // Re-viewing an existing temple moves it to front without duplicating.
        val firstId = ids[10]
        repo.recordTempleViewed(firstId)
        assertEquals(firstId, repo.state.value.recentlyViewedIds.first())
        assertEquals(1, repo.state.value.recentlyViewedIds.count { it == firstId })

        val reloaded = TempleUserRepository(context)
        assertEquals(firstId, reloaded.state.value.recentlyViewedIds.first())

        reloaded.clearTempleHistory()
        assertTrue(reloaded.state.value.recentlyViewedIds.isEmpty())
    }
}
