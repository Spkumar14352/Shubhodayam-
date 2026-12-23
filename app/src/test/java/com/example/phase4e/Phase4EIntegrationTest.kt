package com.example.phase4e

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.devotional.DevotionalCatalog
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.phase4c.EventCategory
import com.example.data.pooja.PoojaCatalog
import com.example.data.repository.FamilyAndEventsRepository
import com.example.data.repository.PilgrimagePlannerRepository
import com.example.data.temple.TempleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4EIntegrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PilgrimagePlannerRepository.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(FamilyAndEventsRepository.PROFILES_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(FamilyAndEventsRepository.EVENTS_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun allTempleCrossLinksResolveToRealDevotionalAndPoojaEntries() {
        for (temple in TempleCatalog.entries) {
            for (devId in temple.linkedDevotionalIds) {
                assertNotNull(
                    "Temple ${temple.id} references missing devotional ID: $devId",
                    DevotionalCatalog.getById(devId)
                )
            }
            temple.linkedPoojaId?.let { poojaId ->
                assertNotNull(
                    "Temple ${temple.id} references missing pooja ID: $poojaId",
                    PoojaCatalog.getById(poojaId)
                )
            }
        }
    }

    @Test
    fun pilgrimagePlanCreatesDeterministicCalendarReminderWithoutPrivateNotes() {
        val plannerRepo = PilgrimagePlannerRepository(context)
        val familyRepo = FamilyAndEventsRepository(context)

        val undated = plannerRepo.createPlan("Undated Yatra", null, "Secret note")!!
        assertNull(plannerRepo.buildReminderEvent(undated))

        val dated = plannerRepo.createPlan("Srisailam Trip", "2027-02-15", "PRIVATE_FAMILY_NOTE_XYZ")!!
        plannerRepo.addStop(dated.id, "ap_srisailam_mallikarjuna")
        val reloadedPlan = plannerRepo.state.value.plans.first { it.id == dated.id }

        val event1 = plannerRepo.buildReminderEvent(reloadedPlan, advanceOffsetDays = 1)
        val event2 = plannerRepo.buildReminderEvent(reloadedPlan, advanceOffsetDays = 1)
        assertNotNull(event1)
        assertEquals(event1!!.id, event2!!.id)
        assertEquals(LocalDate.of(2027, 2, 15), event1.eventDate)
        assertEquals(EventCategory.PERSONAL_POOJA, event1.category)
        assertTrue("Reminder notes must not leak private plan notes", !event1.notes.contains("PRIVATE_FAMILY_NOTE_XYZ"))

        familyRepo.upsertEvent(event1)
        familyRepo.upsertEvent(event2)
        assertEquals(1, familyRepo.state.value.events.count { it.id == event1.id })
    }

    @Test
    fun bilingualShareTextExcludesPrivateNotesByDefaultAndIncludesOnlyWhenOptedIn() {
        val plannerRepo = PilgrimagePlannerRepository(context)
        val hyd = CityData.defaultCity
        val plan = plannerRepo.createPlan("Telangana Heritage", "2027-03-01", "SECRET_PIN_4321")!!
        plannerRepo.addStop(plan.id, "ts_warangal_ramappa")
        val current = plannerRepo.state.value.plans.first { it.id == plan.id }

        val defaultShare = plannerRepo.formatShareItinerary(current, Language.ENGLISH, hyd.nameEn, hyd.latitude, hyd.longitude)
        assertTrue("Default share must exclude private notes", !defaultShare.contains("SECRET_PIN_4321"))
        assertTrue(defaultShare.contains("greedy straight-line"))

        val optedInShare = plannerRepo.formatShareItinerary(current, Language.ENGLISH, hyd.nameEn, hyd.latitude, hyd.longitude, includeNotes = true)
        assertTrue("Opt-in share should include notes", optedInShare.contains("SECRET_PIN_4321"))
    }
}
