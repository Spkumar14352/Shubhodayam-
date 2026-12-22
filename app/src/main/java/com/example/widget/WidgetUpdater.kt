package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.data.AstronomyEngine
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.repository.UserPreferencesRepository
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Saves the Panchang shown by the home-screen widget and asks placed widgets to redraw. */
object WidgetUpdater {
    const val PREFS_FILE = "CapacitorStorage"
    const val KEY_PANCHANG = "widget_panchang"
    private const val PROVIDER_CLASS = "com.example.widget.PanchangWidgetProvider"

    private val hourMinute = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val displayDateFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

    fun saveAndRefresh(context: Context, language: Language, city: City, today: LocalDate = LocalDate.now()) {
        val json = buildJson(context, today, language, city)
        context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PANCHANG, json.toString())
            .apply()
        refresh(context)
    }

    /** Computes today's and tomorrow's Panchang directly from persisted user preferences without opening the app. */
    fun computeAndSaveForCurrentPrefs(
        context: Context,
        today: LocalDate = LocalDate.now()
    ): JSONObject {
        val prefs = UserPreferencesRepository(context).userPreferences.value
        val json = buildJson(context, today, prefs.language, prefs.selectedCity)
        context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PANCHANG, json.toString())
            .apply()
        return json
    }

    /** Redraws every placed widget. Does nothing if the user hasn't added one. */
    fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val provider = ComponentName(context, PROVIDER_CLASS)
        val widgetIds = manager.getAppWidgetIds(provider)
        if (widgetIds.isEmpty()) return

        context.sendBroadcast(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, widgetIds)
        )
    }

    fun hasPlacedWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        val provider = ComponentName(context, PROVIDER_CLASS)
        return manager.getAppWidgetIds(provider).isNotEmpty()
    }

    internal fun buildJson(context: Context, today: LocalDate, language: Language, city: City): JSONObject =
        dayJson(context, today, language, city)
            .put("tomorrow", dayJson(context, today.plusDays(1), language, city))

    private fun dayJson(context: Context, date: LocalDate, language: Language, city: City): JSONObject {
        val isTelugu = language == Language.TELUGU
        val panchang = AstronomyEngine.calculatePanchang(date, city.latitude, city.longitude)
        val lunar = com.example.data.LunarCalendar.getLunarMonth(date, city.latitude, city.longitude)
        val festival = FestivalCalendar.on(context, date, city.latitude, city.longitude).firstOrNull()
        val upcomingFest = festival ?: FestivalCalendar.nextMajor(context, date, city.latitude, city.longitude)
        val rahu = panchang.rahuKalam

        // Privacy-safe default: only include private personal event title on home-screen widget if explicitly opted in.
        val showPrivateEvent = com.example.data.repository.ReminderCenterRepository(context)
            .state.value.showUpcomingEventOnWidget
        val personalEventText = if (showPrivateEvent) {
            val events = com.example.data.repository.FamilyAndEventsRepository(context).state.value.events
            val next = com.example.data.phase4c.EventRecurrencePolicy.upcomingInRange(events, date, 30).firstOrNull()
            next?.let { (d, ev) ->
                if (d == date) {
                    if (isTelugu) "ఈరోజు: ${ev.title}" else "Today: ${ev.title}"
                } else {
                    "${d.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))}: ${ev.title}"
                }
            }.orEmpty()
        } else {
            ""
        }

        return JSONObject()
            .put("date", date.toString())
            .put("dateDisplay", date.format(displayDateFormat))
            .put("lang", language.code)
            .put("cityId", city.id)
            .put("cityName", if (isTelugu) city.nameTe else city.nameEn)
            .put("maasam", if (isTelugu) "${lunar.month.nameTe} మాసం" else "${lunar.month.nameEn} Maasam")
            .put("vaaram", if (isTelugu) panchang.vaaramTe else panchang.vaaramEn)
            .put("tithi", if (isTelugu) panchang.tithiTe else panchang.tithiEn)
            .put("tithiEnds", panchang.tithiEndDateTime.format(hourMinute))
            .put("tithiEndsNextDay", panchang.tithiEndDateTime.toLocalDate().isAfter(date))
            .put("nakshatra", if (isTelugu) panchang.nakshatraTe else panchang.nakshatraEn)
            .put("nakshatraEnds", panchang.nakshatraEndDateTime.format(hourMinute))
            .put("nakshatraEndsNextDay", panchang.nakshatraEndDateTime.toLocalDate().isAfter(date))
            .put("sunrise", panchang.sunMoonTimes.sunrise.format(hourMinute))
            .put("sunset", panchang.sunMoonTimes.sunset.format(hourMinute))
            .put("rahuKalam", "${rahu.startTime.format(hourMinute)} - ${rahu.endTime.format(hourMinute)}")
            .put("festival", festival?.let { if (isTelugu) it.nameTe else it.nameEn }.orEmpty())
            .put("upcomingFestival", upcomingFest?.let {
                val label = if (isTelugu) it.nameTe else it.nameEn
                if (it.date == date) label else "${it.date.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))}: $label"
            }.orEmpty())
            .put("showPersonalEvent", showPrivateEvent)
            .put("personalEvent", personalEventText)
    }
}
