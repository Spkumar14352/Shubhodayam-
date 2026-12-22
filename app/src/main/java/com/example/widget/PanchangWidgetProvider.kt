package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.repository.UserPreferencesRepository
import com.example.services.LocalNotificationScheduler
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class PanchangWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.sync(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefreshScheduler.cancel(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_WIDGET_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                refreshAllWidgets(context, forceRecompute = action == ACTION_WIDGET_REFRESH)
                WidgetRefreshScheduler.sync(context)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val today = LocalDate.now()
        appWidgetIds.forEach { appWidgetId ->
            val views = buildViews(context, appWidgetId, today, forceRecompute = false)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
        WidgetRefreshScheduler.sync(context)
    }

    internal fun refreshAllWidgets(context: Context, forceRecompute: Boolean = false) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val provider = ComponentName(context, PanchangWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(provider)
        if (ids.isEmpty()) return
        val today = LocalDate.now()
        ids.forEach { id ->
            val views = buildViews(context, id, today, forceRecompute = forceRecompute)
            manager.updateAppWidget(id, views)
        }
    }

    internal fun buildViews(
        context: Context,
        appWidgetId: Int,
        today: LocalDate = LocalDate.now(),
        forceRecompute: Boolean = false
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_panchang)
        views.setOnClickPendingIntent(R.id.widget_root, openPanchangIntent(context, appWidgetId))
        views.setOnClickPendingIntent(R.id.widget_refresh_btn, manualRefreshIntent(context, appWidgetId))

        val prefs = UserPreferencesRepository(context).userPreferences.value
        val showPrivateEvent = com.example.data.repository.ReminderCenterRepository(context)
            .state.value.showUpcomingEventOnWidget
        val isTelugu = prefs.language == com.example.data.model.Language.TELUGU
        views.setTextViewText(R.id.widget_title, if (isTelugu) "నేటి పంచాంగం" else "Today's Panchang")

        val day = resolveTodayJson(
            context = context,
            today = today,
            expectedLang = prefs.language.code,
            expectedCityId = prefs.selectedCity.id,
            expectedShowPersonal = showPrivateEvent,
            forceRecompute = forceRecompute
        )

        if (day == null) {
            showFallbackMessage(views, isTelugu, today, if (isTelugu) prefs.selectedCity.nameTe else prefs.selectedCity.nameEn)
        } else {
            showDay(views, day, isTelugu, today, if (isTelugu) prefs.selectedCity.nameTe else prefs.selectedCity.nameEn, showPrivateEvent)
        }
        return views
    }

    private fun resolveTodayJson(
        context: Context,
        today: LocalDate,
        expectedLang: String,
        expectedCityId: String,
        expectedShowPersonal: Boolean,
        forceRecompute: Boolean
    ): JSONObject? {
        val todayStr = today.toString()
        if (!forceRecompute) {
            val saved = readSaved(context)
            val savedMatchesPrefs = saved != null &&
                saved.optString("lang") == expectedLang &&
                (saved.optString("cityId").isBlank() || saved.optString("cityId") == expectedCityId) &&
                saved.optBoolean("showPersonalEvent", false) == expectedShowPersonal
            if (savedMatchesPrefs) {
                val cachedDay = pickDay(saved!!, todayStr)
                if (cachedDay != null) return cachedDay
            }
        }
        // Cache is missing, stale, or prefs changed: compute directly offline using AstronomyEngine.
        return try {
            val computed = WidgetUpdater.computeAndSaveForCurrentPrefs(context, today)
            pickDay(computed, todayStr)
        } catch (e: Exception) {
            Log.w(TAG, "Offline widget Panchang computation failed: ${e.javaClass.simpleName}")
            null
        }
    }

    private fun openPanchangIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(LocalNotificationScheduler.EXTRA_NOTIFICATION_DEST, LocalNotificationScheduler.DEST_PANCHANG)
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun manualRefreshIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, PanchangWidgetProvider::class.java).apply {
            action = ACTION_WIDGET_REFRESH
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_REFRESH_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun readSaved(context: Context): JSONObject? {
        val raw = context.getSharedPreferences(WidgetUpdater.PREFS_FILE, Context.MODE_PRIVATE)
            .getString(WidgetUpdater.KEY_PANCHANG, null) ?: return null
        return try {
            JSONObject(raw)
        } catch (_: JSONException) {
            null
        }
    }

    /** Returns the block saved for [todayStr], or null when saved data is out of date. */
    private fun pickDay(saved: JSONObject, todayStr: String): JSONObject? {
        if (saved.optString("date") == todayStr) return saved
        return saved.optJSONObject("tomorrow")?.takeIf { it.optString("date") == todayStr }
    }

    private fun showFallbackMessage(views: RemoteViews, isTelugu: Boolean, today: LocalDate, cityName: String) {
        views.setViewVisibility(R.id.widget_rows, View.GONE)
        views.setViewVisibility(R.id.widget_message, View.VISIBLE)
        views.setTextViewText(R.id.widget_vaaram, "")
        views.setTextViewText(
            R.id.widget_date_city,
            "${today.format(DATE_FORMAT)} • $cityName"
        )
        views.setTextViewText(
            R.id.widget_message,
            if (isTelugu) "నేటి పంచాంగం లోడ్ చేయడానికి నొక్కండి" else "Tap to open today's Panchang"
        )
    }

    private fun showDay(
        views: RemoteViews,
        day: JSONObject,
        isTelugu: Boolean,
        today: LocalDate,
        fallbackCityName: String,
        allowPersonalEvent: Boolean
    ) {
        views.setViewVisibility(R.id.widget_rows, View.VISIBLE)
        views.setViewVisibility(R.id.widget_message, View.GONE)
        views.setTextViewText(R.id.widget_vaaram, day.optString("vaaram"))

        val dateDisplay = day.optString("dateDisplay").ifBlank { today.format(DATE_FORMAT) }
        val maasam = day.optString("maasam")
        val cityName = day.optString("cityName").ifBlank { fallbackCityName }
        val subtitle = buildString {
            append(dateDisplay)
            if (maasam.isNotBlank()) append(" • $maasam")
            append(" • $cityName")
        }
        views.setTextViewText(R.id.widget_date_city, subtitle)

        views.setTextViewText(R.id.widget_label_tithi, if (isTelugu) "తిథి" else "Tithi")
        views.setTextViewText(
            R.id.widget_value_tithi,
            nameWithEnd(day, "tithi", "tithiEnds", "tithiEndsNextDay", isTelugu)
        )

        views.setTextViewText(R.id.widget_label_nakshatra, if (isTelugu) "నక్షత్రం" else "Nakshatra")
        views.setTextViewText(
            R.id.widget_value_nakshatra,
            nameWithEnd(day, "nakshatra", "nakshatraEnds", "nakshatraEndsNextDay", isTelugu)
        )

        views.setTextViewText(R.id.widget_label_rahu, if (isTelugu) "రాహుకాలం" else "Rahu Kalam")
        views.setTextViewText(R.id.widget_value_rahu, day.optString("rahuKalam"))

        val sunrise = day.optString("sunrise")
        val sunset = day.optString("sunset")
        views.setTextViewText(R.id.widget_label_sun, if (isTelugu) "సూర్యోదయం" else "Sunrise")
        views.setTextViewText(
            R.id.widget_value_sun,
            if (isTelugu) "$sunrise • అస్తమయం $sunset" else "$sunrise • Sunset $sunset"
        )

        val festival = day.optString("festival").ifBlank { day.optString("upcomingFestival") }
        views.setTextViewText(R.id.widget_festival, festival)
        views.setViewVisibility(
            R.id.widget_festival,
            if (festival.isEmpty()) View.GONE else View.VISIBLE
        )

        val personalEvent = if (allowPersonalEvent) day.optString("personalEvent") else ""
        views.setTextViewText(R.id.widget_personal_event, personalEvent)
        views.setViewVisibility(
            R.id.widget_personal_event,
            if (personalEvent.isEmpty()) View.GONE else View.VISIBLE
        )
    }

    private fun nameWithEnd(
        day: JSONObject,
        nameKey: String,
        endKey: String,
        nextDayKey: String,
        isTelugu: Boolean
    ): String {
        val end = day.optString(endKey)
        val endsNextDay = day.optBoolean(nextDayKey)
        val until = when {
            isTelugu && endsNextDay -> "రేపు $end వరకు"
            isTelugu -> "$end వరకు"
            endsNextDay -> "till $end tomorrow"
            else -> "till $end"
        }
        return "${day.optString(nameKey)} • $until"
    }

    companion object {
        const val ACTION_WIDGET_REFRESH = "com.spk.shubhodaya.ACTION_WIDGET_REFRESH"
        private const val TAG = "PanchangWidgetProvider"
        private const val REQUEST_OPEN_BASE = 2000
        private const val REQUEST_REFRESH_BASE = 3000
        private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    }
}
