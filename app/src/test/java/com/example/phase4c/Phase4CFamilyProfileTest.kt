package com.example.phase4c

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Language
import com.example.data.model.NumerologyProfile
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.EventRecurrencePolicy
import com.example.data.phase4c.FamilyProfile
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import com.example.data.repository.FamilyAndEventsRepository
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
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4CFamilyProfileTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(FamilyAndEventsRepository.PROFILES_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(FamilyAndEventsRepository.EVENTS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun repositoryCrudValidationAndUnlinkOnProfileDelete() {
        val repo = FamilyAndEventsRepository(context)

        // Invalid inputs rejected
        assertFalse(repo.upsertProfile(FamilyProfile(displayName = "   ")))
        assertFalse(repo.upsertEvent(PersonalEvent(title = "", eventDate = LocalDate.of(2026, 5, 10))))
        assertFalse(
            repo.upsertEvent(
                PersonalEvent(title = "Too Far", eventDate = LocalDate.of(2026, 5, 10), advanceOffsetDays = 45)
            )
        )

        // Minimal profile with optional birth fields omitted
        val self = FamilyProfile(
            id = "p_self",
            displayName = "Srinivas",
            relationship = "Self",
            preferredLanguage = Language.TELUGU,
            rasiId = "mesha",
            nakshatraId = "ashwini",
            isManualRasi = true,
            isManualNakshatra = true
        )
        assertTrue(repo.upsertProfile(self))
        assertEquals("p_self", repo.state.value.activeProfileId)

        val linkedEvent = PersonalEvent(
            id = "e_bday",
            title = "Birthday",
            category = EventCategory.BIRTHDAY,
            linkedProfileId = "p_self",
            eventDate = LocalDate.of(2026, 6, 15),
            recurrenceType = RecurrenceType.ANNUAL
        )
        assertTrue(repo.upsertEvent(linkedEvent))

        // Reload persists
        val reloaded = FamilyAndEventsRepository(context)
        assertEquals(1, reloaded.state.value.profiles.size)
        assertEquals(1, reloaded.state.value.events.size)
        assertEquals("p_self", reloaded.state.value.events.first().linkedProfileId)

        // Deleting profile unlinks events without deleting them
        reloaded.deleteProfile("p_self")
        assertTrue(reloaded.state.value.profiles.isEmpty())
        assertEquals(1, reloaded.state.value.events.size)
        assertNull(reloaded.state.value.events.first().linkedProfileId)

        // Toggle & clear all
        reloaded.toggleEventEnabled("e_bday")
        assertFalse(reloaded.state.value.events.first().enabled)
        reloaded.clearAllLocalData()
        assertTrue(reloaded.state.value.profiles.isEmpty())
        assertTrue(reloaded.state.value.events.isEmpty())
    }

    @Test
    fun importFromNumerologyIsNonDestructiveAndIdempotent() {
        val repo = FamilyAndEventsRepository(context)
        val nums = listOf(
            NumerologyProfile(
                id = "num_1",
                label = "Spouse",
                fullName = "Lakshmi",
                birthDate = LocalDate.of(1992, 4, 12)
            ),
            NumerologyProfile(
                id = "num_2",
                label = "Son",
                fullName = "Arjun",
                birthDate = LocalDate.of(2018, 9, 3)
            )
        )
        assertEquals(2, repo.importFromNumerology(nums))
        assertEquals(0, repo.importFromNumerology(nums))
        assertEquals(2, repo.state.value.profiles.size)
    }

    @Test
    fun repositoryRecoversFromCorruptJsonAndDuplicateIds() {
        context.getSharedPreferences(FamilyAndEventsRepository.PROFILES_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(
                "family_profiles_json",
                """[{"id":"dup","displayName":"First"},{"id":"dup","displayName":"Second"},{"id":"bad","displayName":""}]"""
            )
            .commit()
        context.getSharedPreferences(FamilyAndEventsRepository.EVENTS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("personal_events_json", "{corrupt-json")
            .commit()

        val repo = FamilyAndEventsRepository(context)
        assertEquals(1, repo.state.value.profiles.size)
        assertEquals("First", repo.state.value.profiles.first().displayName)
        assertTrue(repo.state.value.events.isEmpty())
    }

    @Test
    fun recurrencePolicyHandlesOneTimeAnnualLeapDayAndMonthlyShortMonthClamping() {
        val oneTime = PersonalEvent(
            id = "ot",
            title = "Housewarming",
            eventDate = LocalDate.of(2026, 8, 12),
            recurrenceType = RecurrenceType.ONE_TIME
        )
        assertTrue(EventRecurrencePolicy.occursOn(oneTime, LocalDate.of(2026, 8, 12)))
        assertFalse(EventRecurrencePolicy.occursOn(oneTime, LocalDate.of(2027, 8, 12)))
        assertNull(EventRecurrencePolicy.nextOccurrence(oneTime, LocalDate.of(2026, 8, 13)))

        // Leap-day annual event preserves original eventDate (Feb 29)
        val leapAnnual = PersonalEvent(
            id = "la",
            title = "Leap Birthday",
            eventDate = LocalDate.of(2024, 2, 29),
            recurrenceType = RecurrenceType.ANNUAL
        )
        assertTrue(EventRecurrencePolicy.occursOn(leapAnnual, LocalDate.of(2024, 2, 29)))
        assertTrue(EventRecurrencePolicy.occursOn(leapAnnual, LocalDate.of(2027, 2, 28)))
        assertFalse(EventRecurrencePolicy.occursOn(leapAnnual, LocalDate.of(2027, 3, 1)))
        assertTrue(EventRecurrencePolicy.occursOn(leapAnnual, LocalDate.of(2028, 2, 29)))
        assertFalse(EventRecurrencePolicy.occursOn(leapAnnual, LocalDate.of(2028, 2, 28)))
        assertEquals(LocalDate.of(2024, 2, 29), leapAnnual.eventDate)

        // Monthly day-31 clamps cleanly in Feb (non-leap & leap) and restores 31 in Mar
        val monthly31 = PersonalEvent(
            id = "m31",
            title = "Monthly Sankalpam",
            eventDate = LocalDate.of(2027, 1, 31),
            recurrenceType = RecurrenceType.MONTHLY
        )
        assertTrue(EventRecurrencePolicy.occursOn(monthly31, LocalDate.of(2027, 2, 28)))
        assertTrue(EventRecurrencePolicy.occursOn(monthly31, LocalDate.of(2027, 3, 31)))
        assertTrue(EventRecurrencePolicy.occursOn(monthly31, LocalDate.of(2028, 2, 29)))
        assertEquals(LocalDate.of(2027, 1, 31), monthly31.eventDate)

        val feb2028Events = EventRecurrencePolicy.eventsInMonth(
            listOf(leapAnnual, monthly31),
            YearMonth.of(2028, 2)
        )
        assertEquals(2, feb2028Events[LocalDate.of(2028, 2, 29)]?.size)

        val upcoming = EventRecurrencePolicy.upcomingInRange(
            listOf(leapAnnual, monthly31),
            from = LocalDate.of(2027, 1, 1),
            daysAhead = 65
        )
        assertNotNull(upcoming.firstOrNull { it.first == LocalDate.of(2027, 1, 31) })
        assertNotNull(upcoming.firstOrNull { it.first == LocalDate.of(2027, 2, 28) })
    }
}
