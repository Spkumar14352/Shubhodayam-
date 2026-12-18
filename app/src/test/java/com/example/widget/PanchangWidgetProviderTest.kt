package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.repository.UserPreferencesRepository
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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PanchangWidgetProviderTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(WidgetUpdater.PREFS_FILE, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun buildViewsComputesOfflineFallbackWhenCacheIsMissingOrStale() {
        val prefs = UserPreferencesRepository(context)
        prefs.setLanguage(Language.ENGLISH)
        val city = CityData.cities.first { it.id == "tpt" }
        prefs.setCity(city)

        // Write a stale cache for a past date and wrong city
        context.getSharedPreferences(WidgetUpdater.PREFS_FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(WidgetUpdater.KEY_PANCHANG, """{"date":"2020-01-01","lang":"te","cityId":"hyderabad"}""")
            .commit()

        val targetDate = LocalDate.of(2026, 8, 15)
        val provider = PanchangWidgetProvider()
        val remoteViews = provider.buildViews(context, appWidgetId = 11, today = targetDate, forceRecompute = false)

        val container = FrameLayout(context)
        val view = remoteViews.apply(context, container)

        val title = view.findViewById<TextView>(R.id.widget_title).text.toString()
        val dateCity = view.findViewById<TextView>(R.id.widget_date_city).text.toString()
        val tithiLabel = view.findViewById<TextView>(R.id.widget_label_tithi).text.toString()
        val tithiValue = view.findViewById<TextView>(R.id.widget_value_tithi).text.toString()
        val rahuValue = view.findViewById<TextView>(R.id.widget_value_rahu).text.toString()
        val sunValue = view.findViewById<TextView>(R.id.widget_value_sun).text.toString()

        assertEquals("Today's Panchang", title)
        assertTrue(dateCity.contains("15 Aug 2026"))
        assertTrue(dateCity.contains(city.nameEn))
        assertEquals("Tithi", tithiLabel)
        assertTrue(tithiValue.contains("till"))
        assertTrue(rahuValue.contains(" - "))
        assertTrue(sunValue.contains("Sunset"))
    }

    @Test
    fun buildViewsRendersTeluguLabelsWhenLanguageIsTelugu() {
        val prefs = UserPreferencesRepository(context)
        prefs.setLanguage(Language.TELUGU)
        prefs.setCity(CityData.defaultCity)

        val targetDate = LocalDate.of(2026, 8, 15)
        val remoteViews = PanchangWidgetProvider().buildViews(context, appWidgetId = 22, today = targetDate)
        val view = remoteViews.apply(context, FrameLayout(context))

        val title = view.findViewById<TextView>(R.id.widget_title).text.toString()
        val tithiLabel = view.findViewById<TextView>(R.id.widget_label_tithi).text.toString()
        val sunValue = view.findViewById<TextView>(R.id.widget_value_sun).text.toString()

        assertEquals("నేటి పంచాంగం", title)
        assertEquals("తిథి", tithiLabel)
        assertTrue(sunValue.contains("అస్తమయం"))
    }

    @Test
    fun manualRefreshBroadcastUpdatesAllPlacedWidgetInstances() {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val shadowWidgetManager = Shadows.shadowOf(appWidgetManager)
        val component = ComponentName(context, PanchangWidgetProvider::class.java)
        val id1 = shadowWidgetManager.createWidget(PanchangWidgetProvider::class.java, R.layout.widget_panchang)
        val id2 = shadowWidgetManager.createWidget(PanchangWidgetProvider::class.java, R.layout.widget_panchang)

        assertTrue(WidgetUpdater.hasPlacedWidgets(context))

        val provider = PanchangWidgetProvider()
        provider.onReceive(context, Intent(PanchangWidgetProvider.ACTION_WIDGET_REFRESH))

        assertNotNull(shadowWidgetManager.getViewFor(id1))
        assertNotNull(shadowWidgetManager.getViewFor(id2))
        assertEquals(2, appWidgetManager.getAppWidgetIds(component).size)
    }

    @Test
    fun hasPlacedWidgetsReturnsFalseWhenNoneExist() {
        assertFalse(WidgetUpdater.hasPlacedWidgets(context))
    }

    @Test
    fun dateRolloverUsesCachedTomorrowBlockAndRecomputesAfterExpiry() {
        val prefs = UserPreferencesRepository(context)
        prefs.setLanguage(Language.ENGLISH)
        prefs.setCity(CityData.defaultCity)

        val day1 = LocalDate.of(2026, 8, 15)
        val day2 = day1.plusDays(1)
        val day3 = day1.plusDays(2)

        // Save day1 + tomorrow (day2) JSON snapshot
        WidgetUpdater.saveAndRefresh(context, Language.ENGLISH, CityData.defaultCity, today = day1)

        val provider = PanchangWidgetProvider()
        // Rolling over to day2 should resolve cleanly from the embedded tomorrow block
        val day2Views = provider.buildViews(context, appWidgetId = 33, today = day2, forceRecompute = false)
            .apply(context, FrameLayout(context))
        val day2DateCity = day2Views.findViewById<TextView>(R.id.widget_date_city).text.toString()
        assertTrue(day2DateCity.contains("16 Aug 2026"))

        // Rolling past day2 (to day3) falls back to offline AstronomyEngine recomputation
        val day3Views = provider.buildViews(context, appWidgetId = 33, today = day3, forceRecompute = false)
            .apply(context, FrameLayout(context))
        val day3DateCity = day3Views.findViewById<TextView>(R.id.widget_date_city).text.toString()
        assertTrue(day3DateCity.contains("17 Aug 2026"))

        // Placed widget handles ACTION_DATE_CHANGED broadcast cleanly
        val shadowWidgetManager = Shadows.shadowOf(AppWidgetManager.getInstance(context))
        val id = shadowWidgetManager.createWidget(PanchangWidgetProvider::class.java, R.layout.widget_panchang)
        provider.onReceive(context, Intent(Intent.ACTION_DATE_CHANGED))
        assertNotNull(shadowWidgetManager.getViewFor(id))
    }
}
