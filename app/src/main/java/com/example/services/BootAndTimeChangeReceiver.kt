package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.eclipses.EclipseCalculator
import com.example.data.repository.UserPreferencesRepository
import com.example.widget.WidgetRefreshScheduler
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Restores WorkManager schedules, AlarmManager eclipse reminders, and home-screen widget
 * state after device reboot, timezone/clock updates, date rollover, or app updates.
 */
class BootAndTimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                resyncAll(appContext)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to resync schedules on $action: ${e.javaClass.simpleName}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootTimeReceiver"
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )

        internal fun resyncAll(appContext: Context) {
            val prefs = UserPreferencesRepository(appContext).userPreferences.value
            DailyMorningReminderScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                morningEnabled = prefs.morningNotificationEnabled,
                timeStr = prefs.morningNotificationTime,
                forceReplace = true
            )
            DailyHoroscopeReminderScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                horoscopeEnabled = prefs.dailyHoroscopeNotificationEnabled,
                timeStr = prefs.dailyHoroscopeNotificationTime,
                forceReplace = true
            )
            DailyNewsDigestScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                newsDigestEnabled = prefs.dailyNewsDigestEnabled,
                timeStr = prefs.dailyNewsDigestTime,
                forceReplace = true
            )
            IndiaCricketReminderScheduler.syncSchedule(
                context = appContext,
                prefs = prefs,
                forceReplace = true
            )
            RahuKalamReminderScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                rahuEnabled = prefs.rahuKalamReminderEnabled,
                city = prefs.selectedCity,
                forceReplace = true
            )
            FestivalReminderScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                festivalEnabled = prefs.festivalReminderEnabled,
                forceReplace = true,
                cityId = prefs.selectedCity.id
            )
            val p4bReminders = com.example.data.repository.PoojaCompanionRepository(appContext).state.value.reminders
            Phase4BReminderScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                reminders = p4bReminders,
                forceReplace = true,
                cityId = prefs.selectedCity.id
            )
            val p4cCenter = com.example.data.repository.ReminderCenterRepository(appContext).state.value
            val p4cEvents = com.example.data.repository.FamilyAndEventsRepository(appContext).state.value.events
            Phase4CReminderScheduler.syncSchedule(
                context = appContext,
                notificationsEnabled = prefs.notificationsEnabled,
                personalEventsEnabled = p4cCenter.personalEventRemindersEnabled,
                reminderTime = p4cCenter.personalEventReminderTime,
                events = p4cEvents,
                subscribedFestivalIds = p4cCenter.subscribedFestivalBaseIds,
                cityId = prefs.selectedCity.id,
                forceReplace = true
            )
            val eclipses = EclipseCalculator.upcoming(
                Instant.now(),
                prefs.selectedCity.latitude,
                prefs.selectedCity.longitude
            )
            EclipseReminders.schedule(
                context = appContext,
                eclipses = eclipses,
                language = prefs.language,
                enabled = prefs.notificationsEnabled
            )
            if (WidgetUpdater.hasPlacedWidgets(appContext)) {
                WidgetUpdater.computeAndSaveForCurrentPrefs(appContext)
                WidgetUpdater.refresh(appContext)
                WidgetRefreshScheduler.sync(appContext)
            }
        }
    }
}
