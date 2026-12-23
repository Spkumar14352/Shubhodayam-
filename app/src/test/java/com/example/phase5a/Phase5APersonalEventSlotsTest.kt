package com.example.phase5a

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import com.example.data.repository.FamilyAndEventsRepository
import com.example.services.Phase4CReminderScheduler
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
class Phase5APersonalEventSlotsTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(FamilyAndEventsRepository.EVENTS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(Phase4CReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().build()
        )
    }

    @Test
    fun multipleEventsWithDistinctReminderTimesScheduleSeparateWorkSlots() {
        val date = LocalDate.of(2027, 2, 14)
        val eMorning = PersonalEvent(
            id = "slot_a",
            title = "Morning Puja",
            category = EventCategory.PERSONAL_POOJA,
            eventDate = date,
            recurrenceType = RecurrenceType.ONE_TIME,
            reminderEnabled = true,
            enabled = true,
            reminderTime = "07:30"
        )
        val eAfternoon = PersonalEvent(
            id = "slot_b",
            title = "Afternoon Call",
            category = EventCategory.GENERAL_REMINDER,
            eventDate = date,
            recurrenceType = RecurrenceType.ONE_TIME,
            reminderEnabled = true,
            enabled = true,
            reminderTime = "14:15"
        )
        val eFallback = PersonalEvent(
            id = "slot_c",
            title = "Default Time Event",
            category = EventCategory.BIRTHDAY,
            eventDate = date,
            recurrenceType = RecurrenceType.ANNUAL,
            reminderEnabled = true,
            enabled = true,
            reminderTime = null
        )

        assertEquals("07:30", eMorning.effectiveReminderTime("08:00"))
        assertEquals("14:15", eAfternoon.effectiveReminderTime("08:00"))
        assertEquals("08:00", eFallback.effectiveReminderTime("08:00"))

        val slots = Phase4CReminderScheduler.activeReminderSlots(
            personalEventsEnabled = true,
            globalReminderTime = "08:00",
            events = listOf(eMorning, eAfternoon, eFallback),
            subscribedFestivalIds = emptySet()
        )
        assertEquals(setOf("07:30", "08:00", "14:15"), slots)

        Phase4CReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            personalEventsEnabled = true,
            reminderTime = "08:00",
            events = listOf(eMorning, eAfternoon, eFallback),
            subscribedFestivalIds = emptySet(),
            cityId = "hyderabad",
            forceReplace = true
        )

        val wm = WorkManager.getInstance(context)
        for (slot in slots) {
            val workName = Phase4CReminderScheduler.slotUniqueWorkName(slot)
            val infos = wm.getWorkInfosForUniqueWork(workName).get()
            assertEquals("Expected 1 ENQUEUED job for slot $slot", 1, infos.count { it.state == WorkInfo.State.ENQUEUED })
        }

        // Removing the 14:15 event cancels its obsolete slot automatically.
        Phase4CReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            personalEventsEnabled = true,
            reminderTime = "08:00",
            events = listOf(eMorning, eFallback),
            subscribedFestivalIds = emptySet(),
            cityId = "hyderabad",
            forceReplace = false
        )
        val removedInfos = wm.getWorkInfosForUniqueWork(Phase4CReminderScheduler.slotUniqueWorkName("14:15")).get()
        assertTrue(
            "Obsolete slot 14:15 must be cancelled",
            removedInfos.none { it.state == WorkInfo.State.ENQUEUED }
        )
    }

    @Test
    fun legacySerializedEventsWithoutReminderTimeLoadSafelyAndPersistCustomTimes() {
        // Simulate pre-Phase 5A event JSON missing reminderTime field.
        val legacyArray = JSONArray().put(
            JSONObject()
                .put("id", "legacy_1")
                .put("title", "Legacy Anniversary")
                .put("category", "ANNIVERSARY")
                .put("eventDate", "2026-06-12")
                .put("recurrenceType", "ANNUAL")
                .put("reminderEnabled", true)
                .put("advanceOffsetDays", 1)
                .put("enabled", true)
        )
        context.getSharedPreferences(FamilyAndEventsRepository.EVENTS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("personal_events_json", legacyArray.toString())
            .commit()

        val repo = FamilyAndEventsRepository(context)
        val loaded = repo.state.value.events.singleOrNull { it.id == "legacy_1" }
        assertTrue("Legacy event must deserialize cleanly", loaded != null)
        assertNull("Legacy event must default reminderTime to null", loaded!!.reminderTime)
        assertEquals("09:10", loaded.effectiveReminderTime("09:10"))

        val updated = loaded.copy(reminderTime = "06:45")
        repo.upsertEvent(updated)
        val reloaded = FamilyAndEventsRepository(context).state.value.events.single { it.id == "legacy_1" }
        assertEquals("06:45", reloaded.reminderTime)
    }
}
