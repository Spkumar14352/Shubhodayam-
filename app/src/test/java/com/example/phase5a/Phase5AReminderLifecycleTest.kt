package com.example.phase5a

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.robolectric.Shadows
import java.util.UUID
import com.example.data.model.CityData
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import com.example.data.repository.FamilyAndEventsRepository
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.PoojaCompanionRepository
import com.example.data.repository.ReminderCenterRepository
import com.example.data.repository.UserPreferencesRepository
import com.example.services.DailyMorningReminderScheduler
import com.example.services.FestivalReminderScheduler
import com.example.services.Phase4BReminderScheduler
import com.example.services.Phase4CReminderScheduler
import com.example.services.RahuKalamReminderScheduler
import com.example.services.ReminderScheduleCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5AReminderLifecycleTest {

    private lateinit var context: Context
    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)

        context.getSharedPreferences(ReminderScheduleCoordinator.GENERATION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(Phase4CReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun dailyMorningWorkerCompletesAndChainsNextOccurrenceWithoutSelfCancelling() {
        val prefs = UserPreferencesRepository(context)
        prefs.setNotificationsEnabled(true)
        prefs.setMorningNotificationEnabled(true)
        prefs.setMorningNotificationTime("06:30")

        DailyMorningReminderScheduler.syncSchedule(context, true, true, "06:30", forceReplace = true)
        val testDriver = WorkManagerTestInitHelper.getTestDriver(context)!!

        val firstInfo = workManager.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME)
            .get().single { it.state == WorkInfo.State.ENQUEUED }
        testDriver.setInitialDelayMet(firstInfo.id)
        val firstFinal = awaitWorkerFinish(firstInfo.id)
        val afterFirst = workManager.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(
            "Worker #1 must SUCCEED rather than cancelling itself (REL-001)",
            WorkInfo.State.SUCCEEDED,
            firstFinal.state
        )

        val secondInfo = afterFirst.singleOrNull { it.state == WorkInfo.State.ENQUEUED }
        assertTrue("Expected chained next-day ENQUEUED worker after #1 succeeded", secondInfo != null)
        testDriver.setInitialDelayMet(secondInfo!!.id)
        val secondFinal = awaitWorkerFinish(secondInfo.id)

        val afterSecond = workManager.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(WorkInfo.State.SUCCEEDED, secondFinal.state)
        assertTrue(
            "Expected Worker #3 chained ENQUEUED after Worker #2 succeeded",
            afterSecond.any { it.state == WorkInfo.State.ENQUEUED && it.id != firstInfo.id && it.id != secondInfo.id }
        )
    }

    private fun awaitWorkerFinish(workId: UUID, timeoutMs: Long = 5_000L): WorkInfo {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val info = workManager.getWorkInfoById(workId).get()
            if (info != null && info.state.isFinished) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                return info
            }
            Thread.sleep(20L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return workManager.getWorkInfoById(workId).get()!!
    }

    @Test
    fun festivalAndPhase4BAndPhase4CSlotAndRahuWorkersAllChainWithoutSelfCancelling() {
        val prefs = UserPreferencesRepository(context)
        prefs.setNotificationsEnabled(true)
        prefs.setFestivalReminderEnabled(true)
        prefs.setRahuKalamReminderEnabled(true)

        val poojaRepo = PoojaCompanionRepository(context)
        poojaRepo.updateReminders(Phase4BReminderPreferences(dailyPrayerReminderEnabled = true))

        val familyRepo = FamilyAndEventsRepository(context)
        val sampleEvent = PersonalEvent(
            id = "rel001_evt",
            title = "Morning Lamp",
            category = EventCategory.PERSONAL_POOJA,
            eventDate = LocalDate.now().plusDays(5),
            recurrenceType = RecurrenceType.ONE_TIME,
            reminderEnabled = true,
            enabled = true,
            reminderTime = "07:45"
        )
        familyRepo.upsertEvent(sampleEvent)
        val centerRepo = ReminderCenterRepository(context)
        centerRepo.setPersonalEventRemindersEnabled(true)

        FestivalReminderScheduler.syncSchedule(context, true, true, forceReplace = true, cityId = "hyderabad")
        Phase4BReminderScheduler.syncSchedule(
            context, true, poojaRepo.state.value.reminders, forceReplace = true, cityId = "hyderabad"
        )
        val slotWorkName = Phase4CReminderScheduler.slotUniqueWorkName("07:45")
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
        RahuKalamReminderScheduler.syncSchedule(context, true, true, CityData.defaultCity, forceReplace = true)

        val testDriver = WorkManagerTestInitHelper.getTestDriver(context)!!
        val workNames = listOf(
            FestivalReminderScheduler.UNIQUE_WORK_NAME,
            Phase4BReminderScheduler.UNIQUE_WORK_NAME,
            slotWorkName,
            RahuKalamReminderScheduler.UNIQUE_WORK_NAME
        )

        for (name in workNames) {
            val first = workManager.getWorkInfosForUniqueWork(name).get()
                .single { it.state == WorkInfo.State.ENQUEUED }
            testDriver.setInitialDelayMet(first.id)
            val finished = awaitWorkerFinish(first.id)
            val after = workManager.getWorkInfosForUniqueWork(name).get()
            assertEquals("Worker for $name must SUCCEED", WorkInfo.State.SUCCEEDED, finished.state)
            assertTrue(
                "Worker for $name must enqueue next occurrence",
                after.any { it.state == WorkInfo.State.ENQUEUED && it.id != first.id }
            )
        }
    }

    @Test
    fun staleGenerationWorkerCannotResurrectCancelledSchedule() {
        DailyMorningReminderScheduler.syncSchedule(context, true, true, "06:30", forceReplace = true)
        val genBefore = ReminderScheduleCoordinator.currentGeneration(
            context,
            DailyMorningReminderScheduler.UNIQUE_WORK_NAME
        )
        val staleData = androidx.work.workDataOf(
            ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to genBefore
        )

        // Cancel bumps generation so any in-flight stale worker is invalidated.
        DailyMorningReminderScheduler.cancel(context)
        val genAfter = ReminderScheduleCoordinator.currentGeneration(
            context,
            DailyMorningReminderScheduler.UNIQUE_WORK_NAME
        )
        assertTrue(genAfter > genBefore)
        assertTrue(
            ReminderScheduleCoordinator.isStaleGeneration(
                context,
                DailyMorningReminderScheduler.UNIQUE_WORK_NAME,
                staleData
            )
        )

        val enqueued = DailyMorningReminderScheduler.enqueueNextOccurrence(
            context,
            "06:30",
            staleData
        )
        assertFalse("Stale worker must NOT resurrect a cancelled schedule", enqueued)
        val infos = workManager.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
        assertTrue(infos.none { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun dstFallBackAndTimezoneChangesComputeValidPositiveDelays() {
        val ny = ZoneId.of("America/New_York")
        // US fall-back day 2026-11-01 (clocks repeat 01:00-02:00 -> 25 hour local day)
        val beforeFallBack = ZonedDateTime.of(2026, 10, 31, 9, 0, 0, 0, ny)
        val delayMs = ReminderScheduleCoordinator.computeNextLocalDelayMillis(LocalTime.of(8, 0), beforeFallBack)
        assertEquals("09:00 EDT -> 08:00 EST next day spans 24 real hours", 24L * 3_600_000L, delayMs)

        // Exactly at target time schedules for next day (never zero or negative).
        val exact = ZonedDateTime.of(2026, 11, 2, 8, 0, 0, 0, ny)
        assertEquals(24L * 3_600_000L, ReminderScheduleCoordinator.computeNextLocalDelayMillis(LocalTime.of(8, 0), exact))
    }
}
