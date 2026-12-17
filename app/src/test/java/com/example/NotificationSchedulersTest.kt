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
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.repository.UserPreferencesRepository
import com.example.services.BootAndTimeChangeReceiver
import com.example.services.DailyMorningReminderScheduler
import com.example.services.DailyMorningReminderWorker
import com.example.services.FestivalReminderScheduler
import com.example.services.FestivalReminderWorker
import com.example.services.LocalNotificationScheduler
import com.example.services.RahuKalamReminderScheduler
import com.example.services.RahuKalamReminderWorker
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationSchedulersTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()

        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
    }

    @Test
    fun morningWorkerDeduplicatesSameCalendarDay() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setLanguage(Language.ENGLISH)
        repo.setNotificationsEnabled(true)
        repo.setMorningNotificationEnabled(true)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        shadowNm.setNotificationsEnabled(true)
        nm.cancelAll()

        val first = TestListenableWorkerBuilder<DailyMorningReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), first.doWork())
        assertEquals(1, shadowNm.allNotifications.size)

        // Running a second time on the same day should not post a duplicate alert.
        nm.cancelAll()
        val second = TestListenableWorkerBuilder<DailyMorningReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), second.doWork())
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun rahuKalamSchedulerEnqueuesCancelsAndRespectsCity() {
        val workManager = WorkManager.getInstance(context)
        val hyderabad = CityData.cities.first { it.id == "hyd" }
        val delhi = CityData.cities.first { it.id == "del" }
        val morning = ZonedDateTime.of(2026, 5, 11, 5, 0, 0, 0, ZoneId.of("Asia/Kolkata"))

        val hydDelay = RahuKalamReminderScheduler.computeNextDelayMillis(hyderabad, morning)
        val delDelay = RahuKalamReminderScheduler.computeNextDelayMillis(delhi, morning)
        assertNotEquals(hydDelay, delDelay)

        RahuKalamReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            rahuEnabled = true,
            city = hyderabad,
            now = morning
        )

        val enqueued = workManager.getWorkInfosForUniqueWork(RahuKalamReminderScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(1, enqueued.size)
        assertEquals(WorkInfo.State.ENQUEUED, enqueued.first().state)

        RahuKalamReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            rahuEnabled = false,
            city = hyderabad
        )
        val cancelled = workManager.getWorkInfosForUniqueWork(RahuKalamReminderScheduler.UNIQUE_WORK_NAME).get()
        assertTrue(cancelled.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun rahuKalamWorkerPostsNotificationAndSchedulesNextDay() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setLanguage(Language.TELUGU)
        repo.setNotificationsEnabled(true)
        repo.setRahuKalamReminderEnabled(true)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        shadowNm.setNotificationsEnabled(true)
        nm.cancelAll()

        val worker = TestListenableWorkerBuilder<RahuKalamReminderWorker>(context).build()
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(1, shadowNm.allNotifications.size)
        val title = shadowNm.allNotifications.first().extras.getCharSequence("android.title")?.toString().orEmpty()
        assertTrue(title.contains("రాహుకాలం"))

        val nextJobs = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(RahuKalamReminderScheduler.UNIQUE_WORK_NAME).get()
        assertTrue(nextJobs.any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun festivalNotificationPostsOnlyWhenTomorrowIsMajorFestival() {
        val repo = UserPreferencesRepository(context)
        repo.setLanguage(Language.ENGLISH)
        val city = CityData.defaultCity
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        shadowNm.setNotificationsEnabled(true)
        nm.cancelAll()

        val scheduler = LocalNotificationScheduler(context)
        val festivals = FestivalCalendar.forYear(context, 2026, city.latitude, city.longitude)
        val major = festivals.first { it.isMajor }
        val eve = major.date.minusDays(1)

        assertTrue(scheduler.showUpcomingFestivalNotification(Language.ENGLISH, city, onlyIfTomorrowMajor = true, today = eve))
        assertEquals(1, shadowNm.allNotifications.size)

        val festivalDates = festivals.filter { it.isMajor }.map { it.date }.toSet()
        val quietEve = generateSequence(LocalDate.of(2026, 2, 1)) { it.plusDays(1) }
            .first { it.plusDays(1) !in festivalDates }

        nm.cancelAll()
        assertFalse(scheduler.showUpcomingFestivalNotification(Language.ENGLISH, city, onlyIfTomorrowMajor = true, today = quietEve))
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun bootAndTimeChangeReceiverResyncsEnabledSchedules() {
        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setMorningNotificationEnabled(true)
        repo.setRahuKalamReminderEnabled(true)
        repo.setFestivalReminderEnabled(true)

        BootAndTimeChangeReceiver.resyncAll(context)

        val wm = WorkManager.getInstance(context)
        assertTrue(
            wm.getWorkInfosForUniqueWork(DailyMorningReminderScheduler.UNIQUE_WORK_NAME).get()
                .any { it.state == WorkInfo.State.ENQUEUED }
        )
        assertTrue(
            wm.getWorkInfosForUniqueWork(RahuKalamReminderScheduler.UNIQUE_WORK_NAME).get()
                .any { it.state == WorkInfo.State.ENQUEUED }
        )
        assertTrue(
            wm.getWorkInfosForUniqueWork(FestivalReminderScheduler.UNIQUE_WORK_NAME).get()
                .any { it.state == WorkInfo.State.ENQUEUED }
        )
    }

    @Test
    fun festivalWorkerSkipsGracefullyWhenDisabled() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setFestivalReminderEnabled(false)

        val worker = TestListenableWorkerBuilder<FestivalReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
    }
}
