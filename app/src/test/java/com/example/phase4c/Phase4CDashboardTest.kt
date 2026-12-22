package com.example.phase4c

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.phase4c.HomeDashboardConfig
import com.example.data.phase4c.HomeSectionId
import com.example.data.repository.HomeDashboardRepository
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
class Phase4CDashboardTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(HomeDashboardRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun configReorderBoundariesHideShowAndResetWork() {
        val defaultCfg = HomeDashboardConfig.default()
        val first = defaultCfg.orderedSections.first()
        val second = defaultCfg.orderedSections[1]
        val last = defaultCfg.orderedSections.last()

        // Boundary no-ops
        assertEquals(defaultCfg.orderedSections, defaultCfg.moveUp(first).orderedSections)
        assertEquals(defaultCfg.orderedSections, defaultCfg.moveDown(last).orderedSections)

        // Swap first & second
        val moved = defaultCfg.moveDown(first)
        assertEquals(second, moved.orderedSections[0])
        assertEquals(first, moved.orderedSections[1])

        // Hide / show
        val hidden = moved.toggleVisibility(HomeSectionId.NEWS)
        assertFalse(HomeSectionId.NEWS in hidden.visibleSections())
        val restored = hidden.toggleVisibility(HomeSectionId.NEWS)
        assertTrue(HomeSectionId.NEWS in restored.visibleSections())

        // Normalize strips duplicates & appends missing sections
        val messy = HomeDashboardConfig(
            orderedSections = listOf(HomeSectionId.NEWS, HomeSectionId.NEWS, HomeSectionId.LIVE_TV)
        ).normalized()
        assertEquals(HomeSectionId.entries.size, messy.orderedSections.size)
        assertEquals(HomeSectionId.NEWS, messy.orderedSections[0])
        assertEquals(HomeSectionId.LIVE_TV, messy.orderedSections[1])
    }

    @Test
    fun repositoryPersistsMigratesMissingSectionsAndRecoversFromCorruptPrefs() {
        val repo = HomeDashboardRepository(context)
        repo.moveUp(HomeSectionId.PERSONAL_EVENTS)
        repo.toggleVisibility(HomeSectionId.BABY_NAMES)

        val reloaded = HomeDashboardRepository(context)
        assertFalse(HomeSectionId.BABY_NAMES in reloaded.config.value.visibleSections())
        assertEquals(
            HomeSectionId.entries.indexOf(HomeSectionId.PERSONAL_EVENTS) - 1,
            reloaded.config.value.orderedSections.indexOf(HomeSectionId.PERSONAL_EVENTS)
        )

        reloaded.resetToDefault()
        assertEquals(HomeDashboardConfig.default(), reloaded.config.value)

        // Simulate older schema missing new section IDs + unknown removed enum name
        context.getSharedPreferences(HomeDashboardRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("home_section_order", "NEWS,REMOVED_LEGACY_SECTION,NEWS,LIVE_TV")
            .putStringSet("home_hidden_sections", setOf("REMOVED_LEGACY_SECTION", "QUICK_TOOLS"))
            .commit()

        val migrated = HomeDashboardRepository(context)
        assertEquals(HomeSectionId.entries.size, migrated.config.value.orderedSections.size)
        assertEquals(HomeSectionId.NEWS, migrated.config.value.orderedSections.first())
        assertEquals(setOf(HomeSectionId.QUICK_TOOLS), migrated.config.value.hiddenSections)
    }
}
