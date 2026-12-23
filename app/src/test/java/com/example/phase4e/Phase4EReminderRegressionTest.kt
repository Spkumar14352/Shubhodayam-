package com.example.phase4e

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.services.BootAndTimeChangeReceiver
import com.example.services.DailyMorningReminderScheduler
import com.example.services.FestivalReminderScheduler
import com.example.services.Phase4BReminderScheduler
import com.example.services.Phase4CReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class Phase4EReminderRegressionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder().build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
    }

    @Test
    fun allDailySchedulersUseSelfReschedulingOneTimeWorkInsteadOfDriftingPeriodicWork() {
        val wm = WorkManager.getInstance(context)
        val sampleEvent = PersonalEvent(
            id = "e1",
            title = "Pooja",
            category = EventCategory.PERSONAL_POOJA,
            eventDate = LocalDate.of(2027, 1, 10),
            recurrenceType = RecurrenceType.ONE_TIME,
            reminderEnabled = true,
            enabled = true
        )

        DailyMorningReminderScheduler.syncSchedule(context, true, true, "06:30", forceReplace = true)
        FestivalReminderScheduler.syncSchedule(context, true, true, forceReplace = true, cityId = "hyderabad")
        Phase4BReminderScheduler.syncSchedule(
            context,
            true,
            Phase4BReminderPreferences(dailyPrayerReminderEnabled = true),
            forceReplace = true,
            cityId = "hyderabad"
        )
        Phase4CReminderScheduler.syncSchedule(
            context,
            true,
            true,
            "08:00",
            listOf(sampleEvent),
            emptySet(),
            cityId = "hyderabad",
            forceReplace = true
        )

        val uniqueNames = listOf(
            DailyMorningReminderScheduler.UNIQUE_WORK_NAME,
            FestivalReminderScheduler.UNIQUE_WORK_NAME,
            Phase4BReminderScheduler.UNIQUE_WORK_NAME,
            Phase4CReminderScheduler.slotUniqueWorkName("08:00")
        )
        for (name in uniqueNames) {
            val infos = wm.getWorkInfosForUniqueWork(name).get()
            val enqueued = infos.filter { it.state == WorkInfo.State.ENQUEUED }
            assertEquals("Expected 1 ENQUEUED self-rescheduling job for $name", 1, enqueued.size)
            assertEquals(
                "Expected non-periodic WorkInfo (periodicityInfo == null) for $name",
                null,
                enqueued.first().periodicityInfo
            )
        }
    }

    @Test
    fun advanceDayReminderDedupKeyDoesNotSuppressSameDayReminder() {
        val date = LocalDate.of(2027, 1, 15)
        val advanceKey = Phase4CReminderScheduler.buildEventDedupKey("evt_1", date, advanceOffsetDays = 1)
        val sameDayKey = Phase4CReminderScheduler.buildEventDedupKey("evt_1", date, advanceOffsetDays = 0)

        assertNotEquals(advanceKey, sameDayKey)
        assertEquals("2027-01-15", Phase4CReminderScheduler.extractDateFromDedupKey(advanceKey))
        assertEquals("2027-01-15", Phase4CReminderScheduler.extractDateFromDedupKey(sameDayKey))
        assertNull(Phase4CReminderScheduler.extractDateFromDedupKey("corrupt_entry_without_date"))
    }

    @Test
    fun dstSpringForwardDelayComputationHandlesShortDayAndReceiverResyncsCleanly() {
        val nyZone = ZoneId.of("America/New_York")
        // US spring-forward day: 2026-03-08 01:00 EST -> 08:00 EDT is 6 real hours (clocks skip 02:00->03:00).
        val beforeSpringForward = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, nyZone)
        val delayMs = Phase4CReminderScheduler.computeInitialDelayMillis("08:00", beforeSpringForward)
        assertEquals(6L * 3_600_000L, delayMs)

        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setMorningNotificationEnabled(true)
        repo.setFestivalReminderEnabled(true)
        BootAndTimeChangeReceiver.resyncAll(context)
        val morning = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
        assertTrue(morning.any { it.state == WorkInfo.State.ENQUEUED })
    }
}
