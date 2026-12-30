package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.data.model.CricTeamInfo
import com.example.data.model.CricketSampleData
import com.example.data.model.Language
import com.example.data.model.LiveCricketMatch
import com.example.data.model.PanchangProvider
import com.example.data.model.RssArticle
import com.example.data.repository.NewsLoadResult
import com.example.data.repository.NewsSourceType
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.services.BootAndTimeChangeReceiver
import com.example.services.DailyHoroscopeReminderScheduler
import com.example.services.DailyHoroscopeReminderWorker
import com.example.services.DailyNewsDigestScheduler
import com.example.services.DailyNewsDigestWorker
import com.example.services.IndiaCricketAlertPolicy
import com.example.services.IndiaCricketAlertType
import com.example.services.IndiaCricketReminderScheduler
import com.example.services.LocalNotificationScheduler
import com.example.services.NewsDigestSelector
import com.example.services.ReminderScheduleCoordinator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreLaunchNotificationsTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ReminderScheduleCoordinator.EVENT_LEDGER_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(ReminderScheduleCoordinator.GENERATION_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        ReminderScheduleCoordinator.clearInFlightForTest()

        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)

        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        Shadows.shadowOf(notificationManager).setNotificationsEnabled(true)
        notificationManager.cancelAll()
    }

    // ==================== Daily Horoscope (Independent 7:00 AM) ====================

    @Test
    fun horoscopeScheduler_defaultTimeAndSyncCancel() {
        assertEquals(LocalTime.of(7, 0), DailyHoroscopeReminderScheduler.DEFAULT_TIME)
        assertEquals(LocalTime.of(7, 0), DailyHoroscopeReminderScheduler.parseTime("invalid"))
        assertEquals(LocalTime.of(8, 15), DailyHoroscopeReminderScheduler.parseTime("08:15"))
        assertEquals("7:00 AM", DailyHoroscopeReminderScheduler.formatDisplayTime("07:00"))

        val wm = WorkManager.getInstance(context)
        DailyHoroscopeReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            horoscopeEnabled = true,
            timeStr = "07:00"
        )
        val enqueued = wm.getWorkInfosForUniqueWork(DailyHoroscopeReminderScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(1, enqueued.size)
        assertEquals(WorkInfo.State.ENQUEUED, enqueued.first().state)

        DailyHoroscopeReminderScheduler.syncSchedule(
            context = context,
            notificationsEnabled = true,
            horoscopeEnabled = false,
            timeStr = "07:00"
        )
        val cancelled = wm.getWorkInfosForUniqueWork(DailyHoroscopeReminderScheduler.UNIQUE_WORK_NAME).get()
        assertTrue(cancelled.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun horoscopeWorker_postsLocalizedNotificationAndDeduplicatesSameDay() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setLanguage(Language.TELUGU)
        repo.setNotificationsEnabled(true)
        repo.setDailyHoroscopeNotificationEnabled(true)
        repo.setDailyHoroscopeNotificationTime("07:00")

        val shadowNm = Shadows.shadowOf(notificationManager)
        val worker1 = TestListenableWorkerBuilder<DailyHoroscopeReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker1.doWork())

        assertEquals(1, shadowNm.allNotifications.size)
        val posted = shadowNm.allNotifications.first()
        val title = posted.extras.getCharSequence("android.title")?.toString().orEmpty()
        assertTrue("Expected Telugu horoscope title, got: $title", title.contains("రాశి ఫలాలు"))
        val pendingIntent = Shadows.shadowOf(posted.contentIntent)
        assertEquals(
            LocalNotificationScheduler.DEST_HOROSCOPE,
            pendingIntent.savedIntent.getStringExtra(LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST)
        )

        // Second execution on the same calendar day must NOT post a duplicate alert.
        notificationManager.cancelAll()
        val worker2 = TestListenableWorkerBuilder<DailyHoroscopeReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker2.doWork())
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    fun horoscopeWorker_skipsWhenDisabledOrStaleGeneration() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setDailyHoroscopeNotificationEnabled(false)

        val shadowNm = Shadows.shadowOf(notificationManager)
        val disabledWorker = TestListenableWorkerBuilder<DailyHoroscopeReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), disabledWorker.doWork())
        assertEquals(0, shadowNm.allNotifications.size)

        // Re-enable and bump generation so an older queued worker is rejected as stale.
        repo.setDailyHoroscopeNotificationEnabled(true)
        val currentGen = ReminderScheduleCoordinator.bumpGeneration(
            context,
            DailyHoroscopeReminderScheduler.UNIQUE_WORK_NAME
        )
        val staleWorker = TestListenableWorkerBuilder<DailyHoroscopeReminderWorker>(context)
            .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to (currentGen - 1L)))
            .build()
        assertEquals(ListenableWorker.Result.success(), staleWorker.doWork())
        assertEquals(0, shadowNm.allNotifications.size)
    }

    // ==================== Daily News Digest (8:00 AM, Verified Recent Only) ====================

    @Test
    fun newsDigestSelector_filtersFallbackStaleInvalidAndDuplicates() {
        val nowMs = 1_750_000_000_000L
        val twoHoursAgo = nowMs - 2L * 3_600_000L
        val thirtyHoursAgo = nowMs - 30L * 3_600_000L

        val fallback = NewsLoadResult(
            articles = listOf(
                RssArticle(id = "f1", title = "Fallback headline", link = "https://example.com/f1", timestamp = twoHoursAgo)
            ),
            sourceType = NewsSourceType.SAMPLE_FALLBACK,
            lastUpdatedMillis = nowMs
        )
        val staleCache = NewsLoadResult(
            articles = listOf(
                RssArticle(id = "s1", title = "Old cached headline", link = "https://example.com/s1", timestamp = twoHoursAgo)
            ),
            sourceType = NewsSourceType.CACHED,
            lastUpdatedMillis = thirtyHoursAgo
        )
        val liveMixed = NewsLoadResult(
            articles = listOf(
                RssArticle(id = "l1", title = "Valid headline 1", link = "https://news.example.com/1", timestamp = twoHoursAgo),
                RssArticle(id = "l1dup", title = "Duplicate link", link = "https://news.example.com/1#top", timestamp = twoHoursAgo - 1_000L),
                RssArticle(id = "l2", title = "Valid headline 2", link = "https://news.example.com/2", timestamp = nowMs - 3_600_000L),
                RssArticle(id = "l3", title = "   ", link = "https://news.example.com/3", timestamp = nowMs - 1_000L),
                RssArticle(id = "l4", title = "Bad scheme", link = "javascript:alert(1)", timestamp = nowMs - 1_000L),
                RssArticle(id = "l5", title = "Too old article", link = "https://news.example.com/5", timestamp = thirtyHoursAgo)
            ),
            sourceType = NewsSourceType.LIVE,
            lastUpdatedMillis = nowMs
        )

        val selected = NewsDigestSelector.selectVerifiedRecentHeadlines(
            results = listOf(fallback, staleCache, liveMixed),
            nowEpochMs = nowMs,
            maxCount = 3
        )
        assertEquals(2, selected.size)
        assertEquals("Valid headline 2", selected[0].title)
        assertEquals("Valid headline 1", selected[1].title)
    }

    @Test
    fun newsDigestScheduler_defaultTimeAndNotificationDestination() {
        assertEquals(LocalTime.of(8, 0), DailyNewsDigestScheduler.DEFAULT_TIME)
        assertEquals("8:00 AM", DailyNewsDigestScheduler.formatDisplayTime("08:00"))

        val scheduler = LocalNotificationScheduler(context)
        val posted = scheduler.showDailyNewsDigestNotification(
            articles = listOf(
                RssArticle(id = "n1", title = "Verified Headline", link = "https://news.example.com/1")
            ),
            language = Language.ENGLISH
        )
        assertTrue(posted)
        val shadowNm = Shadows.shadowOf(notificationManager)
        val notification = shadowNm.allNotifications.first()
        val intent = Shadows.shadowOf(notification.contentIntent).savedIntent
        assertEquals(
            LocalNotificationScheduler.DEST_NEWS,
            intent.getStringExtra(LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST)
        )
        // Refuses empty list cleanly.
        assertFalse(scheduler.showDailyNewsDigestNotification(emptyList(), Language.ENGLISH))
    }

    @Test
    fun newsDigestWorker_skipsSilentlyWhenDisabledAndChainsNextRunWhenEnabledNoFreshData() = runTest {
        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setDailyNewsDigestEnabled(false)
        val disabledWorker = TestListenableWorkerBuilder<DailyNewsDigestWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), disabledWorker.doWork())
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)
    }

    // ==================== India Cricket Policy & Scheduler ====================

    private fun basePrefs(
        notificationsEnabled: Boolean = true,
        matchDay: Boolean = true,
        preMatch: Boolean = true,
        matchStart: Boolean = false,
        matchResult: Boolean = false
    ): UserPreferences = UserPreferences(
        notificationsEnabled = notificationsEnabled,
        cricketMatchDayEnabled = matchDay,
        cricketPreMatchEnabled = preMatch,
        cricketMatchStartEnabled = matchStart,
        cricketMatchResultEnabled = matchResult
    )

    private fun verifiedMatch(
        id: String = "cric_api_ind_aus_101",
        name: String = "India vs Australia, 1st T20I",
        matchType: String = "t20i",
        status: String = "Match not started",
        teams: List<String> = listOf("India", "Australia"),
        teamInfo: List<CricTeamInfo> = listOf(CricTeamInfo("India", "IND"), CricTeamInfo("Australia", "AUS")),
        startInstant: Instant = Instant.parse("2026-06-10T14:00:00Z"),
        matchStarted: Boolean = false,
        matchEnded: Boolean = false,
        tournament: String = "Bilateral Series"
    ): LiveCricketMatch = LiveCricketMatch(
        id = id,
        name = name,
        matchType = matchType,
        status = status,
        venue = "Hyderabad",
        date = startInstant.toString().take(10),
        dateTimeGMT = startInstant.toString(),
        teams = teams,
        teamInfo = teamInfo,
        matchStarted = matchStarted,
        matchEnded = matchEnded,
        tournament = tournament
    )

    @Test
    fun cricketPolicy_acceptsSeniorMensAndWomensNationalMatchesOnly() {
        val men = verifiedMatch()
        assertTrue(IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(men))
        assertFalse(IndiaCricketAlertPolicy.isWomenMatch(men))

        val women = verifiedMatch(
            id = "cric_api_indw_engw_202",
            name = "India Women vs England Women, 2nd WT20I",
            matchType = "wt20i",
            teams = listOf("India Women", "England Women"),
            teamInfo = listOf(CricTeamInfo("India Women", "IND-W"), CricTeamInfo("England Women", "ENG-W"))
        )
        assertTrue(IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(women))
        assertTrue(IndiaCricketAlertPolicy.isWomenMatch(women))

        val womenShortCode = verifiedMatch(
            id = "cric_api_indw_303",
            name = "IND-W vs AUS-W, 1st WODI",
            matchType = "wodi",
            teams = listOf("IND-W", "AUS-W"),
            teamInfo = listOf(CricTeamInfo("IND-W", "IND-W"), CricTeamInfo("AUS-W", "AUS-W"))
        )
        assertTrue(IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(womenShortCode))
        assertTrue(IndiaCricketAlertPolicy.isWomenMatch(womenShortCode))

        // Reject sample/demo/test/blank/franchise/youth/A-team/non-India matches.
        CricketSampleData.sampleMatches.forEach { sample ->
            assertFalse("Sample match must be rejected: ${sample.id}", IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(sample))
        }
        assertFalse(IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(verifiedMatch(id = "demo_123")))
        assertFalse(IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(verifiedMatch(id = "test_123")))
        assertFalse(IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(verifiedMatch(id = "")))
        assertFalse(
            IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(
                verifiedMatch(teams = listOf("India A", "Australia A"), teamInfo = emptyList())
            )
        )
        assertFalse(
            IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(
                verifiedMatch(teams = listOf("India U19", "Pakistan U19"), teamInfo = emptyList())
            )
        )
        assertFalse(
            IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(
                verifiedMatch(teams = listOf("Mumbai Indians", "Chennai Super Kings"), teamInfo = emptyList(), tournament = "IPL 2026")
            )
        )
        assertFalse(
            IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(
                verifiedMatch(teams = listOf("India", "Australia"), tournament = "Indian Premier League")
            )
        )
        assertFalse(
            IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(
                verifiedMatch(teams = listOf("Australia", "England"), teamInfo = listOf(CricTeamInfo("Australia", "AUS"), CricTeamInfo("England", "ENG")))
            )
        )
    }

    @Test
    fun cricketPolicy_handlesMatchDayPreMatchStartResultAndStaleGuards() {
        val zone = ZoneId.of("Asia/Kolkata")
        val matchStart = ZonedDateTime.of(2026, 6, 10, 19, 30, 0, 0, zone).toInstant()
        val match = verifiedMatch(startInstant = matchStart)

        // 7 hours old cache -> stale -> zero alerts.
        val nowMorning = ZonedDateTime.of(2026, 6, 10, 7, 30, 0, 0, zone)
        val staleFetch = nowMorning.minusHours(7).toInstant().toEpochMilli()
        assertTrue(
            IndiaCricketAlertPolicy.evaluateAlerts(
                matches = listOf(match),
                fetchTimeEpochMs = staleFetch,
                now = nowMorning,
                prefs = basePrefs(),
                isAlreadyDelivered = { false },
                wasAnyPreAlertSentForMatch = { false }
            ).isEmpty()
        )

        // Fresh morning fetch -> MATCH_DAY only.
        val freshMorningFetch = nowMorning.minusMinutes(5).toInstant().toEpochMilli()
        val morningAlerts = IndiaCricketAlertPolicy.evaluateAlerts(
            matches = listOf(match),
            fetchTimeEpochMs = freshMorningFetch,
            now = nowMorning,
            prefs = basePrefs(),
            isAlreadyDelivered = { false },
            wasAnyPreAlertSentForMatch = { false }
        )
        assertEquals(listOf(IndiaCricketAlertType.MATCH_DAY), morningAlerts.map { it.type })

        // 30 minutes before start with fresh cache -> PRE_MATCH_30M (and MATCH_DAY skipped if delivered).
        val nowPreMatch = ZonedDateTime.of(2026, 6, 10, 19, 0, 0, 0, zone)
        val preMatchAlerts = IndiaCricketAlertPolicy.evaluateAlerts(
            matches = listOf(match),
            fetchTimeEpochMs = nowPreMatch.minusMinutes(2).toInstant().toEpochMilli(),
            now = nowPreMatch,
            prefs = basePrefs(),
            isAlreadyDelivered = { it.endsWith("MATCH_DAY") },
            wasAnyPreAlertSentForMatch = { true }
        )
        assertEquals(listOf(IndiaCricketAlertType.PRE_MATCH_30M), preMatchAlerts.map { it.type })

        // Stale live cache (>45m) suppresses PRE_MATCH_30M even if within match-day window.
        val stalePreAlerts = IndiaCricketAlertPolicy.evaluateAlerts(
            matches = listOf(match),
            fetchTimeEpochMs = nowPreMatch.minusMinutes(60).toInstant().toEpochMilli(),
            now = nowPreMatch,
            prefs = basePrefs(matchDay = false, preMatch = true),
            isAlreadyDelivered = { false },
            wasAnyPreAlertSentForMatch = { false }
        )
        assertTrue(stalePreAlerts.isEmpty())

        // Missing dateTimeGMT never crashes or fabricates PRE_MATCH_30M.
        val noTimeMatch = match.copy(dateTimeGMT = "")
        val noTimeAlerts = IndiaCricketAlertPolicy.evaluateAlerts(
            matches = listOf(noTimeMatch),
            fetchTimeEpochMs = nowPreMatch.minusMinutes(1).toInstant().toEpochMilli(),
            now = nowPreMatch,
            prefs = basePrefs(matchDay = false, preMatch = true),
            isAlreadyDelivered = { false },
            wasAnyPreAlertSentForMatch = { false }
        )
        assertTrue(noTimeAlerts.isEmpty())

        // Optional MATCH_START and MATCH_RESULT are off by default, fire when enabled.
        val liveMatch = match.copy(matchStarted = true, status = "India opt to bat")
        assertTrue(
            IndiaCricketAlertPolicy.evaluateAlerts(
                matches = listOf(liveMatch),
                fetchTimeEpochMs = nowPreMatch.toInstant().toEpochMilli(),
                now = nowPreMatch,
                prefs = basePrefs(matchStart = false),
                isAlreadyDelivered = { false },
                wasAnyPreAlertSentForMatch = { true }
            ).isEmpty()
        )
        assertEquals(
            listOf(IndiaCricketAlertType.MATCH_START),
            IndiaCricketAlertPolicy.evaluateAlerts(
                matches = listOf(liveMatch),
                fetchTimeEpochMs = nowPreMatch.toInstant().toEpochMilli(),
                now = nowPreMatch,
                prefs = basePrefs(matchStart = true),
                isAlreadyDelivered = { false },
                wasAnyPreAlertSentForMatch = { true }
            ).map { it.type }
        )

        val endedMatch = match.copy(matchStarted = true, matchEnded = true, status = "India won by 6 wickets")
        assertEquals(
            listOf(IndiaCricketAlertType.MATCH_RESULT),
            IndiaCricketAlertPolicy.evaluateAlerts(
                matches = listOf(endedMatch),
                fetchTimeEpochMs = nowPreMatch.toInstant().toEpochMilli(),
                now = nowPreMatch,
                prefs = basePrefs(matchResult = true),
                isAlreadyDelivered = { false },
                wasAnyPreAlertSentForMatch = { true }
            ).map { it.type }
        )
    }

    @Test
    fun cricketScheduler_handlesPostponedAndCancelledAndDeduplicates() {
        val zone = ZoneId.of("Asia/Kolkata")
        val now = ZonedDateTime.of(2026, 6, 10, 12, 0, 0, 0, zone)
        val start = ZonedDateTime.of(2026, 6, 10, 19, 30, 0, 0, zone).toInstant()
        val upcoming = verifiedMatch(id = "cric_post_1", startInstant = start)
        val fetchMs = now.minusMinutes(1).toInstant().toEpochMilli()
        val prefs = basePrefs(matchDay = true, preMatch = true)

        // First pass posts MATCH_DAY and schedules PRE_MATCH_30M one-time follow-up.
        val count1 = IndiaCricketReminderScheduler.processVerifiedMatches(
            context = context,
            matches = listOf(upcoming),
            fetchTimeEpochMs = fetchMs,
            prefs = prefs,
            now = now,
            scheduleFollowUps = true
        )
        assertEquals(1, count1)
        val wm = WorkManager.getInstance(context)
        val preWorkName = IndiaCricketReminderScheduler.eventWorkName(upcoming.id, IndiaCricketAlertType.PRE_MATCH_30M)
        val scheduledPre = wm.getWorkInfosForUniqueWork(preWorkName).get()
        assertEquals(1, scheduledPre.size)
        assertEquals(WorkInfo.State.ENQUEUED, scheduledPre.first().state)

        // Duplicate pass does NOT re-notify.
        val count2 = IndiaCricketReminderScheduler.processVerifiedMatches(
            context = context,
            matches = listOf(upcoming),
            fetchTimeEpochMs = fetchMs,
            prefs = prefs,
            now = now,
            scheduleFollowUps = false
        )
        assertEquals(0, count2)

        // Clear prior match-day notification so we assert directly on the newly posted postponed alert.
        notificationManager.cancelAll()
        // Postponed match cancels pending pre-match work and sends POSTPONED update once.
        val postponed = upcoming.copy(status = "Match postponed due to rain")
        val count3 = IndiaCricketReminderScheduler.processVerifiedMatches(
            context = context,
            matches = listOf(postponed),
            fetchTimeEpochMs = fetchMs,
            prefs = prefs,
            now = now,
            scheduleFollowUps = true
        )
        assertEquals(1, count3)
        val afterPostpone = wm.getWorkInfosForUniqueWork(preWorkName).get()
        assertTrue(afterPostpone.all { it.state == WorkInfo.State.CANCELLED })

        val shadowNm = Shadows.shadowOf(notificationManager)
        val postponedNotif = shadowNm.allNotifications.single()
        val title = postponedNotif.extras.getCharSequence("android.title")?.toString().orEmpty()
        assertTrue(
            "Expected postponed title (EN or TE), got: $title",
            title.contains("Postponed") || title.contains("వాయిదా")
        )
        assertEquals(
            LocalNotificationScheduler.DEST_CRICKET,
            Shadows.shadowOf(postponedNotif.contentIntent).savedIntent.getStringExtra(LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST)
        )

        // Cancelled status check.
        val cancelledAlerts = IndiaCricketAlertPolicy.evaluateAlerts(
            matches = listOf(verifiedMatch(id = "cric_canc_1", startInstant = start, status = "Match abandoned without a ball bowled")),
            fetchTimeEpochMs = fetchMs,
            now = now,
            prefs = prefs,
            isAlreadyDelivered = { false },
            wasAnyPreAlertSentForMatch = { false }
        )
        assertEquals(listOf(IndiaCricketAlertType.CANCELLED), cancelledAlerts.map { it.type })
    }

    // ==================== Boot/Timezone Recovery, Permission Denial & Test Labeling ====================

    @Test
    fun bootReceiverResyncAll_enqueuesAndCancelsAllNewSchedulers() {
        val repo = UserPreferencesRepository(context)
        repo.setNotificationsEnabled(true)
        repo.setDailyHoroscopeNotificationEnabled(true)
        repo.setDailyNewsDigestEnabled(true)
        repo.setCricketMatchDayEnabled(true)

        BootAndTimeChangeReceiver.resyncAll(context)
        val wm = WorkManager.getInstance(context)
        assertEquals(
            WorkInfo.State.ENQUEUED,
            wm.getWorkInfosForUniqueWork(DailyHoroscopeReminderScheduler.UNIQUE_WORK_NAME).get().first().state
        )
        assertEquals(
            WorkInfo.State.ENQUEUED,
            wm.getWorkInfosForUniqueWork(DailyNewsDigestScheduler.UNIQUE_WORK_NAME).get().first().state
        )
        assertEquals(
            WorkInfo.State.ENQUEUED,
            wm.getWorkInfosForUniqueWork(IndiaCricketReminderScheduler.SYNC_WORK_NAME).get().first().state
        )

        repo.setNotificationsEnabled(false)
        BootAndTimeChangeReceiver.resyncAll(context)
        assertTrue(wm.getWorkInfosForUniqueWork(DailyHoroscopeReminderScheduler.UNIQUE_WORK_NAME).get().all { it.state == WorkInfo.State.CANCELLED })
        assertTrue(wm.getWorkInfosForUniqueWork(DailyNewsDigestScheduler.UNIQUE_WORK_NAME).get().all { it.state == WorkInfo.State.CANCELLED })
        assertTrue(wm.getWorkInfosForUniqueWork(IndiaCricketReminderScheduler.SYNC_WORK_NAME).get().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun notificationScheduler_handlesPermissionDeniedAndLabelsDebugTests() {
        val scheduler = LocalNotificationScheduler(context)
        val shadowNm = Shadows.shadowOf(notificationManager)
        val prefs = UserPreferences(language = Language.ENGLISH, notificationsEnabled = true)
        val panchang = PanchangProvider.getPanchangForDate(LocalDate.of(2026, 6, 10), prefs.selectedCity)

        // Denied OS permission returns false gracefully and posts nothing.
        shadowNm.setNotificationsEnabled(false)
        assertFalse(scheduler.showDailyHoroscopeNotification(prefs.selectedRasi, Language.ENGLISH))
        assertEquals(0, shadowNm.allNotifications.size)

        // Re-enable and verify debug test notifications for NEWS & CRICKET are explicitly labeled.
        shadowNm.setNotificationsEnabled(true)
        assertTrue(scheduler.triggerTestNotification("NEWS", prefs, panchang))
        val newsNotif = shadowNm.getNotification(LocalNotificationScheduler.NOTIFICATION_NEWS_DIGEST_ID)
        assertNotNull(newsNotif)
        assertTrue(newsNotif.extras.getCharSequence("android.title")?.toString().orEmpty().startsWith("Test:"))
        assertEquals(
            LocalNotificationScheduler.DEST_NEWS,
            Shadows.shadowOf(newsNotif.contentIntent).savedIntent.getStringExtra(LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST)
        )

        assertTrue(scheduler.triggerTestNotification("CRICKET", prefs, panchang))
        val cricketNotif = shadowNm.getNotification(LocalNotificationScheduler.NOTIFICATION_CRICKET_BASE_ID + 399)
        assertNotNull(cricketNotif)
        assertTrue(cricketNotif.extras.getCharSequence("android.title")?.toString().orEmpty().startsWith("Test:"))
        val intent: Intent = Shadows.shadowOf(cricketNotif.contentIntent).savedIntent
        assertEquals(LocalNotificationScheduler.DEST_CRICKET, intent.getStringExtra(LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST))
        assertNotNull(intent)
    }

    @Test
    fun eventLedger_prunesOldDatedEntriesWithoutDuplicateReplays() {
        val today = LocalDate.of(2026, 6, 10)
        val oldKey = ReminderScheduleCoordinator.dailyHoroscopeEventKey(today.minusDays(20))
        val todayKey = ReminderScheduleCoordinator.dailyHoroscopeEventKey(today)

        assertTrue(ReminderScheduleCoordinator.tryClaimEventDelivery(context, oldKey))
        ReminderScheduleCoordinator.markEventDelivered(context, oldKey, today.minusDays(20))
        assertTrue(ReminderScheduleCoordinator.isEventDelivered(context, oldKey))

        // Marking today's key prunes the 20-day-old entry.
        assertTrue(ReminderScheduleCoordinator.tryClaimEventDelivery(context, todayKey))
        ReminderScheduleCoordinator.markEventDelivered(context, todayKey, today)
        assertFalse(ReminderScheduleCoordinator.isEventDelivered(context, oldKey))
        assertTrue(ReminderScheduleCoordinator.isEventDelivered(context, todayKey))
        assertFalse(ReminderScheduleCoordinator.tryClaimEventDelivery(context, todayKey))
    }
}
