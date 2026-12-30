package com.example

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.model.Language
import com.example.data.repository.UserPreferencesRepository
import com.example.services.DailyMorningReminderScheduler
import com.example.services.DailyMorningReminderWorker
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DailyMorningReminderTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
    }

    @Test
    fun parseMorningTime_validAndFallback() {
        assertEquals(LocalTime.of(6, 30), DailyMorningReminderScheduler.parseMorningTime("06:30"))
        assertEquals(LocalTime.of(7, 5), DailyMorningReminderScheduler.parseMorningTime("7:05"))
        assertEquals(LocalTime.of(18, 45), DailyMorningReminderScheduler.parseMorningTime("18:45"))
        assertEquals(LocalTime.of(6, 30), DailyMorningReminderScheduler.parseMorningTime(""))
        assertEquals(LocalTime.of(6, 30), DailyMorningReminderScheduler.parseMorningTime("25:99"))
        assertEquals(LocalTime.of(6, 30), DailyMorningReminderScheduler.parseMorningTime("invalid"))
    }

    @Test
    fun formatDisplayTime_andStorageTime() {
        assertEquals("6:30 AM", DailyMorningReminderScheduler.formatDisplayTime("06:30"))
        assertEquals("12:15 AM", DailyMorningReminderScheduler.formatDisplayTime("00:15"))
        assertEquals("2:05 PM", DailyMorningReminderScheduler.formatDisplayTime("14:05"))
        assertEquals("06:05", DailyMorningReminderScheduler.toStorageTime(6, 5))
        assertEquals("19:45", DailyMorningReminderScheduler.toStorageTime(19, 45))
    }

    @Test
    fun computeInitialDelay_beforeTargetTimeSchedulesToday() {
        val zone = ZoneId.of("Asia/Kolkata")
        val now = ZonedDateTime.of(2026, 5, 10, 5, 0, 0, 0, zone)
        val delayMillis = DailyMorningReminderScheduler.computeInitialDelayMillis(LocalTime.of(6, 30), now)
        assertEquals(90L * 60L * 1000L, delayMillis)
    }

    @Test
    fun computeInitialDelay_atOrAfterTargetTimeSchedulesTomorrow() {
        val zone = ZoneId.of("Asia/Kolkata")
        val exactNow = ZonedDateTime.of(2026, 5, 10, 6, 30, 0, 0, zone)
        assertEquals(
            24L * 60L * 60L * 1000L,
            DailyMorningReminderScheduler.computeInitialDelayMillis(LocalTime.of(6, 30), exactNow)
        )

        val laterNow = ZonedDateTime.of(2026, 5, 10, 8, 0, 0, 0, zone)
        assertEquals(
            (22L * 60L + 30L) * 60L * 1000L,
            DailyMorningReminderScheduler.computeInitialDelayMillis(LocalTime.of(6, 30), laterNow)
        )
    }

    @Test
    fun syncSchedule_enqueuesAndCancelsUniquePeriodicWork() {
        val workManager = WorkManager.getInstance(context)

        DailyMorningReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            morningEnabled = true,
            timeStr = "07:00"
        )

        val enqueued = workManager.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(1, enqueued.size)
        assertEquals(WorkInfo.State.ENQUEUED, enqueued.first().state)
        assertTrue(enqueued.first().tags.contains(DailyMorningReminderScheduler.WORK_TAG))

        DailyMorningReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            morningEnabled = false,
            timeStr = "07:00"
        )

        val cancelled = workManager.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
        assertTrue(cancelled.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun workerPostsDailyPanchangNotificationWithoutDuplicateHoroscopeWhenEnabled() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setLanguage(Language.ENGLISH)
        repo.setNotificationsEnabled(true)
        repo.setMorningNotificationEnabled(true)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(notificationManager)
        shadowNm.setNotificationsEnabled(true)
        notificationManager.cancelAll()

        val worker = TestListenableWorkerBuilder<DailyMorningReminderWorker>(context).build()
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(1, shadowNm.allNotifications.size)
        val posted = shadowNm.allNotifications.first()
        val title = posted.extras.getCharSequence("android.title")?.toString().orEmpty()
        assertTrue(title.contains("Panchangam"))
        assertTrue("Morning Panchangam notification must not duplicate daily Horoscope alert", !title.contains("Horoscope"))
        assertEquals(1, posted.actions.size)
    }

    @Test
    fun workerSkipsNotificationWhenDisabled() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setMorningNotificationEnabled(false)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(notificationManager)
        shadowNm.setNotificationsEnabled(true)
        notificationManager.cancelAll()

        val worker = TestListenableWorkerBuilder<DailyMorningReminderWorker>(context).build()
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(0, shadowNm.allNotifications.size)
    }
}
