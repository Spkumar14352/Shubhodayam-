package com.example.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.festivals.FestivalCalendar
import com.example.data.pooja.PoojaCatalog
import com.example.data.repository.Phase4BReminderPreferences
import com.example.data.repository.PoojaCompanionRepository
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Opt-in self-rescheduling daily WorkManager job evaluating Phase 4B spiritual reminders:
 * - Daily prayer reminder (localized, links into Pooja Vidhanam)
 * - Upcoming festival preparation (2 days ahead, uses existing FestivalCalendar)
 * - Festival day reminder (on day of major festival)
 * - Cultural observance reminder (Ekadashi, Purnima, Amavasya, Sankashti)
 *
 * Uses zero exact-alarm permissions, recalculates next local run after every execution to prevent
 * 24-hour periodic drift across DST transitions, and deduplicates per local date & reminder type.
 */
class Phase4BReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.Default) {
        try {
            val userPrefs = UserPreferencesRepository(applicationContext).userPreferences.value
            val rem = PoojaCompanionRepository(applicationContext).state.value.reminders
            if (!userPrefs.notificationsEnabled || !Phase4BReminderScheduler.anyEnabled(rem)) {
                Phase4BReminderScheduler.cancel(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val today = LocalDate.now()
            val todayKey = today.toString()
            val schedulerPrefs = applicationContext.getSharedPreferences(
                Phase4BReminderScheduler.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val notifier = LocalNotificationScheduler(applicationContext)
            val centerRepo = com.example.data.repository.ReminderCenterRepository(applicationContext)
            val isTelugu = userPrefs.language == com.example.data.model.Language.TELUGU

            if (!notifier.areNotificationsAllowed()) {
                centerRepo.recordExecution(
                    com.example.data.phase4c.ReminderExecutionRecord(
                        type = "PHASE4B",
                        targetDate = todayKey,
                        status = com.example.data.phase4c.NotificationDeliveryStatus.SKIPPED_PERMISSION,
                        summary = "OS notifications disabled"
                    )
                )
            } else {
                // 1. Daily Prayer Reminder
                if (rem.dailyPrayerReminderEnabled &&
                    schedulerPrefs.getString(KEY_LAST_PRAYER_DATE, null) != todayKey
                ) {
                    val suggested = PoojaCatalog.suggestedForDate(today)
                    val posted = notifier.showPhase4BSpiritualReminder(
                        notificationId = LocalNotificationScheduler.NOTIFICATION_DAILY_PRAYER_ID,
                        title = if (isTelugu) "నేటి పూజా స్మరణ: ${suggested.titleTe}" else "Daily Prayer: ${suggested.titleEn}",
                        body = if (isTelugu) "కొద్ది నిమిషాలు ప్రశాంతంగా దీపారాధన మరియు ప్రార్థన చేయండి." else "Take a quiet moment for today's simple household prayer.",
                        destination = LocalNotificationScheduler.DEST_POOJA
                    )
                    if (posted) {
                        schedulerPrefs.edit { putString(KEY_LAST_PRAYER_DATE, todayKey) }
                        centerRepo.recordExecution(
                            com.example.data.phase4c.ReminderExecutionRecord(
                                type = "DAILY_PRAYER",
                                targetDate = todayKey,
                                status = com.example.data.phase4c.NotificationDeliveryStatus.POSTED,
                                summary = suggested.titleEn
                            )
                        )
                    }
                }

                // 2. Festival Preparation Reminder (2 days ahead)
                if (rem.festivalPrepReminderEnabled &&
                    schedulerPrefs.getString(KEY_LAST_PREP_DATE, null) != todayKey
                ) {
                    val prepFests = FestivalCalendar.on(
                        applicationContext,
                        today.plusDays(2),
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { it.isMajor }
                    if (prepFests.isNotEmpty()) {
                        val names = prepFests.joinToString(", ") { if (isTelugu) it.nameTe else it.nameEn }
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = LocalNotificationScheduler.NOTIFICATION_FESTIVAL_PREP_ID,
                            title = if (isTelugu) "పండుగ సన్నాహం: $names" else "Prepare for $names",
                            body = if (isTelugu) "మరో 2 రోజుల్లో పండుగ. పూజా సామగ్రి జాబితాను చూసుకోండి." else "Coming up in 2 days. Review your Samagri preparation checklist.",
                            destination = LocalNotificationScheduler.DEST_FESTIVALS
                        )
                        if (posted) {
                            schedulerPrefs.edit { putString(KEY_LAST_PREP_DATE, todayKey) }
                            centerRepo.recordExecution(
                                com.example.data.phase4c.ReminderExecutionRecord(
                                    type = "FEST_PREP",
                                    targetDate = today.plusDays(2).toString(),
                                    status = com.example.data.phase4c.NotificationDeliveryStatus.POSTED,
                                    summary = prepFests.joinToString(", ") { it.nameEn }
                                )
                            )
                        }
                    }
                }

                // 3. Festival Day Reminder
                if (rem.festivalDayReminderEnabled &&
                    schedulerPrefs.getString(KEY_LAST_FEST_DAY_DATE, null) != todayKey
                ) {
                    val todayFests = FestivalCalendar.on(
                        applicationContext,
                        today,
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { it.isMajor }
                    if (todayFests.isNotEmpty()) {
                        val names = todayFests.joinToString(", ") { if (isTelugu) it.nameTe else it.nameEn }
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = LocalNotificationScheduler.NOTIFICATION_FESTIVAL_DAY_ID,
                            title = if (isTelugu) "శుభాకాంక్షలు: $names" else "Today: $names",
                            body = if (isTelugu) "నేటి పండుగ పూజా విధానం మరియు సంబంధిత శ్లోకాలు చూడండి." else "Explore today's festival guide, checklist, and prayers.",
                            destination = LocalNotificationScheduler.DEST_FESTIVALS
                        )
                        if (posted) {
                            schedulerPrefs.edit { putString(KEY_LAST_FEST_DAY_DATE, todayKey) }
                            centerRepo.recordExecution(
                                com.example.data.phase4c.ReminderExecutionRecord(
                                    type = "FESTIVAL_DAY",
                                    targetDate = todayKey,
                                    status = com.example.data.phase4c.NotificationDeliveryStatus.POSTED,
                                    summary = todayFests.joinToString(", ") { it.nameEn }
                                )
                            )
                        }
                    }
                }

                // 4. Cultural Observance Reminder
                if (rem.observanceReminderEnabled &&
                    schedulerPrefs.getString(KEY_LAST_OBSERVANCE_DATE, null) != todayKey
                ) {
                    val obsList = FestivalCalendar.on(
                        applicationContext,
                        today,
                        userPrefs.selectedCity.latitude,
                        userPrefs.selectedCity.longitude
                    ).filter { !it.isMajor && it.baseId in OBSERVANCE_BASE_IDS }
                    if (obsList.isNotEmpty()) {
                        val names = obsList.joinToString(", ") { if (isTelugu) it.nameTe else it.nameEn }
                        val posted = notifier.showPhase4BSpiritualReminder(
                            notificationId = LocalNotificationScheduler.NOTIFICATION_OBSERVANCE_ID,
                            title = if (isTelugu) "నేటి ఆచరణ: $names" else "Today's Observance: $names",
                            body = if (isTelugu) "సాంస్కృతిక సమాచారం మరియు సంబంధిత శ్లోకాల కోసం తెరవండి." else "Open to read cultural background and related prayers.",
                            destination = LocalNotificationScheduler.DEST_VRATHAMS
                        )
                        if (posted) {
                            schedulerPrefs.edit { putString(KEY_LAST_OBSERVANCE_DATE, todayKey) }
                            centerRepo.recordExecution(
                                com.example.data.phase4c.ReminderExecutionRecord(
                                    type = "OBSERVANCE",
                                    targetDate = todayKey,
                                    status = com.example.data.phase4c.NotificationDeliveryStatus.POSTED,
                                    summary = obsList.joinToString(", ") { it.nameEn }
                                )
                            )
                        }
                    }
                }
            }

            // Reschedule for next local prayer reminder time to prevent 24h drift.
            Phase4BReminderScheduler.syncSchedule(
                context = applicationContext,
                notificationsEnabled = true,
                reminders = rem,
                forceReplace = true,
                now = ZonedDateTime.now().plusMinutes(1),
                cityId = userPrefs.selectedCity.id
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Phase 4B reminder worker error", e)
            if (runAttemptCount < 2) ListenableWorker.Result.retry() else ListenableWorker.Result.failure()
        }
    }

    companion object {
        private const val TAG = "Phase4BReminderWorker"
        private const val KEY_LAST_PRAYER_DATE = "p4b_last_prayer_date"
        private const val KEY_LAST_PREP_DATE = "p4b_last_prep_date"
        const val KEY_LAST_FEST_DAY_DATE = "p4b_last_fest_day_date"
        private const val KEY_LAST_OBSERVANCE_DATE = "p4b_last_observance_date"
        private val OBSERVANCE_BASE_IDS = setOf("ekadashi", "purnima", "amavasya", "sankashti_chaturthi")
    }
}

object Phase4BReminderScheduler {
    const val UNIQUE_WORK_NAME = "shubhodaya_phase4b_spiritual_reminders"
    const val WORK_TAG = "phase4b_spiritual_reminder"
    internal const val PREFS_NAME = "shubhodaya_phase4b_scheduler"
    private const val KEY_LAST_SIGNATURE = "last_schedule_signature"

    fun anyEnabled(rem: Phase4BReminderPreferences): Boolean =
        rem.dailyPrayerReminderEnabled ||
            rem.festivalPrepReminderEnabled ||
            rem.festivalDayReminderEnabled ||
            rem.observanceReminderEnabled

    fun computeInitialDelayMillis(
        timeStr: String,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val targetTime = DailyMorningReminderScheduler.parseMorningTime(timeStr)
        var nextRun = now.toLocalDate().atTime(targetTime).atZone(now.zone)
        if (!nextRun.isAfter(now)) {
            nextRun = now.toLocalDate().plusDays(1).atTime(targetTime).atZone(now.zone)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1_000L)
    }

    fun syncSchedule(
        context: Context,
        notificationsEnabled: Boolean,
        reminders: Phase4BReminderPreferences,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now(),
        cityId: String? = null
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!notificationsEnabled || !anyEnabled(reminders)) {
            cancel(appContext)
            return
        }

        val signature = "${reminders.dailyPrayerTime}_${now.zone.id}_${cityId ?: "default"}_${anyEnabled(reminders)}"
        val lastSig = prefs.getString(KEY_LAST_SIGNATURE, null)
        val shouldReplace = forceReplace || lastSig != signature
        val delayMs = computeInitialDelayMillis(reminders.dailyPrayerTime, now)

        val request = OneTimeWorkRequestBuilder<Phase4BReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(WORK_TAG)
            .build()

        val policy = if (shouldReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP

        try {
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
            prefs.edit { putString(KEY_LAST_SIGNATURE, signature) }
        } catch (e: IllegalStateException) {
            Log.w("Phase4BScheduler", "WorkManager unavailable", e)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SIGNATURE) }
        try {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        } catch (e: IllegalStateException) {
            Log.w("Phase4BScheduler", "WorkManager unavailable", e)
        }
    }
}
