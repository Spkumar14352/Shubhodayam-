package com.example.phase4b

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.festivals.FestivalCalendar
import com.example.data.pooja.FestivalCompanionCatalog
import com.example.data.pooja.PoojaCatalog
import com.example.data.pooja.PoojaCategory
import com.example.data.pooja.VrathamCatalog
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.PoojaCompanionRepository
import com.example.data.repository.PoojaCompanionState
import com.example.services.Phase4BReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4BPoojaFestivalTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PoojaCompanionRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(Phase4BReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun poojaCatalogPassesValidationAndCoversAllCategories() {
        val errors = PoojaCatalog.validateCatalog()
        assertTrue("Expected zero PoojaCatalog errors, got: $errors", errors.isEmpty())
        assertEquals(14, PoojaCatalog.entries.size)
        assertEquals(PoojaCategory.entries.toSet(), PoojaCatalog.entries.map { it.category }.toSet())
        assertEquals(5, PoojaCategory.entries.size)
        assertEquals(
            PoojaCatalog.entries.size,
            PoojaCatalog.entries.map { it.id }.toSet().size
        )

        // Check weekday deterministic suggestion
        val monday1 = LocalDate.of(2026, 12, 21) // Monday
        val monday2 = LocalDate.of(2026, 12, 28) // Monday
        assertEquals(PoojaCatalog.suggestedForDate(monday1).id, PoojaCatalog.suggestedForDate(monday2).id)
    }

    @Test
    fun vrathamCatalogPassesValidationWithWellnessDisclaimers() {
        val errors = VrathamCatalog.validateCatalog()
        assertTrue("Expected zero VrathamCatalog errors, got: $errors", errors.isEmpty())
        assertEquals(10, VrathamCatalog.entries.size)
        for (entry in VrathamCatalog.entries) {
            assertTrue("Missing Telugu wellness note on ${entry.id}", entry.wellnessNoteTe.isNotBlank())
            assertTrue("Missing English wellness note on ${entry.id}", entry.wellnessNoteEn.isNotBlank())
        }
    }

    @Test
    fun festivalCompanionCatalogValidatesAndHonestlyFlagsUnruledFestivals() {
        val errors = FestivalCompanionCatalog.validateCatalog()
        assertTrue("Expected zero FestivalCompanionCatalog errors, got: $errors", errors.isEmpty())
        assertEquals(19, FestivalCompanionCatalog.entries.size)

        val unruled = FestivalCompanionCatalog.entries.filter { !it.isRuleBacked }.map { it.baseId }.toSet()
        assertEquals(setOf("guru_purnima", "navaratri", "ratha_saptami"), unruled)
        FestivalCompanionCatalog.entries.filter { !it.isRuleBacked }.forEach {
            assertFalse("Unruled festival ${it.baseId} must include Telugu note", it.unavailableNoteTe.isNullOrBlank())
            assertFalse("Unruled festival ${it.baseId} must include English note", it.unavailableNoteEn.isNullOrBlank())
        }
    }

    @Test
    fun shareableChecklistFormatsBilingualOutput() {
        val nitya = PoojaCatalog.getById("pooja_nitya")!!
        val checked = setOf(nitya.materials.first().id)
        val enText = PoojaCatalog.formatShareableChecklist(
            poojaTitle = nitya.titleEn,
            materials = nitya.materials,
            checkedIds = checked,
            isTelugu = false
        )
        assertTrue(enText.contains(nitya.titleEn))
        assertTrue(enText.contains("[x]"))
        assertTrue(enText.contains("[ ]"))

        val teText = PoojaCatalog.formatShareableChecklist(
            poojaTitle = nitya.titleTe,
            materials = nitya.materials,
            checkedIds = checked,
            isTelugu = true
        )
        assertTrue(teText.contains(nitya.titleTe))
        assertTrue(teText.contains(nitya.materials.first().nameTe))
    }

    @Test
    fun repositoryPersistsFavoritesRecentSamagriAndGuidedSession() {
        val repo = PoojaCompanionRepository(context)
        assertFalse(repo.state.value.reminders.dailyPrayerReminderEnabled)
        assertFalse(repo.state.value.reminders.festivalPrepReminderEnabled)
        assertFalse(repo.state.value.reminders.festivalDayReminderEnabled)
        assertFalse(repo.state.value.reminders.observanceReminderEnabled)

        // Favorites & MRU cap
        val first = PoojaCatalog.entries.first()
        repo.togglePoojaFavorite(first.id)
        assertTrue(first.id in repo.state.value.favoritePoojaIds)
        repo.togglePoojaFavorite("non_existent_pooja")
        assertFalse("non_existent_pooja" in repo.state.value.favoritePoojaIds)

        PoojaCatalog.entries.forEach { repo.recordPoojaViewed(it.id) }
        repo.recordPoojaViewed(first.id)
        assertEquals(first.id, repo.state.value.recentPoojaIds.first())
        assertTrue(repo.state.value.recentPoojaIds.size <= PoojaCompanionRepository.MAX_RECENT)

        // Custom samagri duplicate prevention + removal
        val key = "pooja_${first.id}"
        assertFalse("Duplicate built-in item must be rejected", repo.addCustomSamagri(key, first.materials.first().nameEn, first.materials))
        assertTrue(repo.addCustomSamagri(key, "Silver Kalash", first.materials))
        assertFalse("Duplicate custom item must be rejected", repo.addCustomSamagri(key, "silver kalash", first.materials))
        val customId = repo.state.value.customFor(key).first().id

        // Toggle, mark all, reset
        repo.toggleSamagriItem(key, customId)
        assertTrue(customId in repo.state.value.checkedFor(key))
        repo.setAllSamagriChecked(key, first.materials.map { it.id } + customId, true)
        assertEquals(first.materials.size + 1, repo.state.value.checkedFor(key).size)
        repo.resetChecklist(key)
        assertTrue(repo.state.value.checkedFor(key).isEmpty())
        repo.removeCustomSamagri(key, customId)
        assertTrue(repo.state.value.customFor(key).isEmpty())

        // Guided session bounds clamping + clear
        repo.startOrUpdateSession(first.id, 999, setOf(1, 2, 999), keepScreenAwake = true)
        val session = repo.state.value.activeSession
        assertNotNull(session)
        assertEquals(first.steps.lastIndex, session!!.currentStepIndex)
        assertTrue(session.completedStepNumbers.all { it in 1..first.steps.size })
        assertTrue(session.keepScreenAwake)

        // Text size bounds
        repo.setTextSizeSp(5f)
        assertEquals(PoojaCompanionState.MIN_TEXT_SIZE_SP, repo.state.value.readerTextSizeSp)
        repo.setTextSizeSp(50f)
        assertEquals(PoojaCompanionState.MAX_TEXT_SIZE_SP, repo.state.value.readerTextSizeSp)

        // Reload check
        val reloaded = PoojaCompanionRepository(context)
        assertTrue(first.id in reloaded.state.value.favoritePoojaIds)
        assertNotNull(reloaded.state.value.activeSession)

        reloaded.clearSession()
        assertNull(reloaded.state.value.activeSession)
    }

    @Test
    fun repositoryRecoversGracefullyFromCorruptJsonAndStaleIds() {
        val prefs = context.getSharedPreferences(PoojaCompanionRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet("fav_pooja_ids", setOf("stale_deleted_id", "pooja_nitya"))
            .putString("recent_pooja_ids", "stale_a,pooja_ganesh,stale_b")
            .putString("checked_samagri_json", "{not-valid-json")
            .putString("custom_samagri_json", "[[broken")
            .putString("active_guided_session_json", "{\"poojaId\":\"removed_id\",\"currentStepIndex\":2}")
            .commit()

        val repo = PoojaCompanionRepository(context)
        assertEquals(setOf("pooja_nitya"), repo.state.value.favoritePoojaIds)
        assertEquals(listOf("pooja_ganesh"), repo.state.value.recentPoojaIds)
        assertTrue(repo.state.value.checkedSamagriByKey.isEmpty())
        assertTrue(repo.state.value.customSamagriByKey.isEmpty())
        assertNull(repo.state.value.activeSession)
    }

    @Test
    fun festivalCalendarReusesExistingEngineAcrossCitiesAndLeapYears() {
        val hyd2024 = FestivalCalendar.forYear(context, 2024, 17.3850, 78.4867)
        val hyd2028 = FestivalCalendar.forYear(context, 2028, 17.3850, 78.4867)
        val usa2026 = FestivalCalendar.forYear(context, 2026, 37.7749, -122.4194)

        assertTrue("2024 leap year festivals must compute", hyd2024.isNotEmpty())
        assertTrue("2028 leap year festivals must compute", hyd2028.isNotEmpty())
        assertTrue("US city festivals must compute", usa2026.isNotEmpty())

        val rolling = FestivalCalendar.forRolling14Months(
            context,
            LocalDate.of(2026, 12, 15),
            17.3850,
            78.4867
        )
        assertTrue("Rolling 14m must cross year boundary into 2027/2028", rolling.any { it.date.year == 2027 })
    }

    @Test
    fun phase4BReminderSchedulerRespectsOptInAndComputesTimezoneDelay() {
        val allOff = Phase4BReminderPreferences()
        assertFalse(Phase4BReminderScheduler.anyEnabled(allOff))

        val dailyOn = Phase4BReminderPreferences(dailyPrayerReminderEnabled = true, dailyPrayerTime = "07:30")
        assertTrue(Phase4BReminderScheduler.anyEnabled(dailyOn))

        val ist = ZoneId.of("Asia/Kolkata")
        val beforeTarget = ZonedDateTime.of(2026, 12, 22, 6, 30, 0, 0, ist)
        val delay1h = Phase4BReminderScheduler.computeInitialDelayMillis("07:30", beforeTarget)
        assertEquals(60L * 60L * 1_000L, delay1h)

        val afterTarget = ZonedDateTime.of(2026, 12, 22, 8, 30, 0, 0, ist)
        val delay23h = Phase4BReminderScheduler.computeInitialDelayMillis("07:30", afterTarget)
        assertEquals(23L * 60L * 60L * 1_000L, delay23h)
    }
}
