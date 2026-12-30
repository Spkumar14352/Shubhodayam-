package com.example.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.model.PanchangData
import com.example.data.model.Rasi
import com.example.data.repository.UserPreferences
import java.time.LocalDate

class LocalNotificationScheduler(private val context: Context) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_PANCHANG_ID = "shubhodaya_panchang_channel"
        const val CHANNEL_HOROSCOPE_ID = "shubhodaya_horoscope_channel"
        const val CHANNEL_RAHU_ID = "shubhodaya_rahu_channel"
        const val CHANNEL_FESTIVALS_ID = "shubhodaya_festivals_channel"
        const val CHANNEL_NEWS_ID = "shubhodaya_news_channel"
        const val CHANNEL_CRICKET_ID = "shubhodaya_cricket_channel"

        const val NOTIFICATION_MORNING_ID = 1001
        const val NOTIFICATION_RAHU_ID = 1002
        const val NOTIFICATION_FESTIVAL_ID = 1003
        const val NOTIFICATION_DAILY_PRAYER_ID = 1004
        const val NOTIFICATION_FESTIVAL_PREP_ID = 1005
        const val NOTIFICATION_FESTIVAL_DAY_ID = 1006
        const val NOTIFICATION_OBSERVANCE_ID = 1007
        const val NOTIFICATION_HOROSCOPE_ID = 1008
        const val NOTIFICATION_NEWS_DIGEST_ID = 1009

        const val EXTRA_NOTIFICATION_DEST = "extra_notification_destination"
        const val DEST_PANCHANG = "panchang"
        const val DEST_HOROSCOPE = "horoscope"
        const val DEST_NEWS = "news"
        const val DEST_CRICKET = "cricket"
        const val DEST_FESTIVALS = "festivals"
        const val DEST_GRAHANAM = "grahanam"
        const val DEST_POOJA = "pooja"
        const val DEST_VRATHAMS = "vrathams"
        const val DEST_CALENDAR = "calendar"
        const val DEST_REMINDERS = "reminders"
        const val DEST_FAMILY = "family"
        const val EXTRA_EVENT_ID = "extra_notification_event_id"
        const val EXTRA_EVENT_DATE = "extra_notification_event_date"
        const val NOTIFICATION_PERSONAL_EVENT_BASE_ID = 1100
        const val NOTIFICATION_CRICKET_BASE_ID = 1200
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val panchangChannel = NotificationChannel(
                CHANNEL_PANCHANG_ID,
                "Daily Panchangam (రోజువారీ పంచాంగం)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily morning reminders to check today's Panchangam"
            }

            val horoscopeChannel = NotificationChannel(
                CHANNEL_HOROSCOPE_ID,
                "Daily Horoscope (రోజువారీ రాశి ఫలాలు)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily horoscope reminder for your selected Rasi"
            }

            val rahuChannel = NotificationChannel(
                CHANNEL_RAHU_ID,
                "Rahu Kalam Reminders (రాహుకాల హెచ్చరికలు)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Timely notification 15 minutes before Rahu Kalam starts"
            }

            val festivalChannel = NotificationChannel(
                CHANNEL_FESTIVALS_ID,
                "Festival Reminders (పండుగల సమాచారం)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Evening reminders before major Telugu and Hindu festivals"
            }

            val newsChannel = NotificationChannel(
                CHANNEL_NEWS_ID,
                "Daily News Digest (రోజువారీ వార్తలు)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Morning digest of verified recent Telugu and India headlines"
            }

            val cricketChannel = NotificationChannel(
                CHANNEL_CRICKET_ID,
                "India Cricket Alerts (భారత క్రికెట్ అలర్ట్‌లు)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Match-day, pre-match, and optional live updates for India international matches"
            }

            notificationManager.createNotificationChannel(panchangChannel)
            notificationManager.createNotificationChannel(horoscopeChannel)
            notificationManager.createNotificationChannel(rahuChannel)
            notificationManager.createNotificationChannel(festivalChannel)
            notificationManager.createNotificationChannel(newsChannel)
            notificationManager.createNotificationChannel(cricketChannel)
        }
    }

    private fun openDestinationPendingIntent(
        destination: String,
        requestCode: Int,
        eventId: String? = null,
        eventDate: String? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_DEST, destination)
            if (!eventId.isNullOrBlank()) putExtra(EXTRA_EVENT_ID, eventId)
            if (!eventDate.isNullOrBlank()) putExtra(EXTRA_EVENT_DATE, eventDate)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun areNotificationsAllowed(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * Posts [notification] only when OS permissions allow it.
     * Returns true iff notify() completed without permission denial or SecurityException.
     */
    private fun safeNotify(notificationId: Int, notification: android.app.Notification): Boolean {
        if (!areNotificationsAllowed()) return false
        return try {
            notificationManager.notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showMorningPanchangNotification(
        panchang: PanchangData,
        language: Language,
        rasi: Rasi? = null,
        includeHoroscopeSummary: Boolean = true
    ): Boolean {
        val isTelugu = language == Language.TELUGU
        val showRasi = includeHoroscopeSummary && rasi != null
        val title = when {
            isTelugu && showRasi -> "శుభోదయం! నేటి పంచాంగం & రాశి ఫలాలు"
            isTelugu -> "శుభోదయం! నేటి పంచాంగం"
            showRasi -> "Shubhodaya! Daily Panchangam & Horoscope"
            else -> "Shubhodaya! Daily Panchangam"
        }

        val summary = if (isTelugu) {
            "తిథి: ${panchang.tithiTe} • నక్షత్రం: ${panchang.nakshatramTe}"
        } else {
            "Tithi: ${panchang.tithiEn} • Nakshatra: ${panchang.nakshatramEn}"
        }

        val expandedText = buildString {
            if (isTelugu) {
                append("తిథి: ${panchang.tithiTe} | నక్షత్రం: ${panchang.nakshatramTe}\n")
                append("రాహుకాలం: ${panchang.rahuKalam}")
                if (showRasi && rasi != null) {
                    append("\n${rasi.symbol} ${rasi.nameTe} రాశి: ${rasi.todayPredictionTe}")
                    append("\nఅదృష్ట సంఖ్య: ${rasi.luckyNumber} • రంగు: ${rasi.luckyColorTe}")
                }
            } else {
                append("Tithi: ${panchang.tithiEn} | Nakshatra: ${panchang.nakshatramEn}\n")
                append("Rahu Kalam: ${panchang.rahuKalam}")
                if (showRasi && rasi != null) {
                    append("\n${rasi.symbol} ${rasi.nameEn}: ${rasi.todayPredictionEn}")
                    append("\nLucky No: ${rasi.luckyNumber} • Color: ${rasi.luckyColorEn}")
                }
            }
        }

        val panchangIntent = openDestinationPendingIntent(DEST_PANCHANG, requestCode = 100)
        val horoscopeIntent = openDestinationPendingIntent(DEST_HOROSCOPE, requestCode = 101)

        val publicPlaceholder = NotificationCompat.Builder(context, CHANNEL_PANCHANG_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (isTelugu) "శుభోదయం" else "Shubhodaya")
            .setContentText(if (isTelugu) "రోజువారీ పంచాంగం సిద్ధంగా ఉంది" else "Daily Panchangam is ready")
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_PANCHANG_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicPlaceholder)
            .setContentIntent(panchangIntent)
            .addAction(
                0,
                if (isTelugu) "పంచాంగం" else "Panchangam",
                panchangIntent
            )
            .setAutoCancel(true)

        if (showRasi) {
            builder.addAction(
                0,
                if (isTelugu) "రాశి ఫలాలు" else "Horoscope",
                horoscopeIntent
            )
        }

        return safeNotify(NOTIFICATION_MORNING_ID, builder.build())
    }

    fun showDailyHoroscopeNotification(
        rasi: Rasi,
        language: Language
    ): Boolean {
        val isTelugu = language == Language.TELUGU
        val title = if (isTelugu) {
            "${rasi.symbol} నేటి రాశి ఫలాలు: ${rasi.nameTe}"
        } else {
            "${rasi.symbol} Daily Horoscope: ${rasi.nameEn}"
        }
        val summary = if (isTelugu) rasi.todayPredictionTe else rasi.todayPredictionEn
        val expanded = if (isTelugu) {
            "${rasi.todayPredictionTe}\nఅదృష్ట సంఖ్య: ${rasi.luckyNumber} • రంగు: ${rasi.luckyColorTe}"
        } else {
            "${rasi.todayPredictionEn}\nLucky No: ${rasi.luckyNumber} • Color: ${rasi.luckyColorEn}"
        }

        val pendingIntent = openDestinationPendingIntent(DEST_HOROSCOPE, requestCode = 108)
        val publicPlaceholder = NotificationCompat.Builder(context, CHANNEL_HOROSCOPE_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (isTelugu) "శుభోదయం రాశి ఫలాలు" else "Shubhodaya Horoscope")
            .setContentText(if (isTelugu) "మీ నేటి రాశి ఫలాలు సిద్ధంగా ఉన్నాయి" else "Your daily horoscope is ready")
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_HOROSCOPE_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicPlaceholder)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return safeNotify(NOTIFICATION_HOROSCOPE_ID, notification)
    }

    fun showDailyNewsDigestNotification(
        articles: List<com.example.data.model.RssArticle>,
        language: Language,
        isTest: Boolean = false
    ): Boolean {
        val headlines = articles
            .map { it.title.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
        if (headlines.isEmpty()) return false

        val isTelugu = language == Language.TELUGU
        val title = when {
            isTest && isTelugu -> "టెస్ట్: నేటి ముఖ్య వార్తలు"
            isTest -> "Test: Daily News Digest"
            isTelugu -> "నేటి ముఖ్య వార్తలు"
            else -> "Daily News Digest"
        }
        val summary = headlines.first()
        val expanded = headlines.joinToString("\n") { "• $it" }

        val pendingIntent = openDestinationPendingIntent(DEST_NEWS, requestCode = 109)
        val notification = NotificationCompat.Builder(context, CHANNEL_NEWS_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return safeNotify(NOTIFICATION_NEWS_DIGEST_ID, notification)
    }

    fun showIndiaCricketNotification(
        match: com.example.data.model.LiveCricketMatch,
        eventType: String,
        title: String,
        body: String,
        notificationId: Int? = null
    ): Boolean {
        if (title.isBlank() || body.isBlank()) return false
        val id = notificationId ?: stableCricketNotificationId(match.id, eventType)
        val pendingIntent = openDestinationPendingIntent(
            destination = DEST_CRICKET,
            requestCode = id,
            eventId = match.id
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_CRICKET_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return safeNotify(id, notification)
    }

    internal fun stableCricketNotificationId(matchId: String, eventType: String): Int {
        val raw = "${matchId.trim()}|${eventType.trim()}".hashCode()
        val positive = raw and 0x7fffffff
        return NOTIFICATION_CRICKET_BASE_ID + (positive % 400)
    }

    fun showRahuKalamReminder(panchang: PanchangData, language: Language): Boolean {
        val isTelugu = language == Language.TELUGU
        val title = if (isTelugu) "రాహుకాలం ప్రారంభ హెచ్చరిక" else "Rahu Kalam Starts Soon"
        val text = if (isTelugu) {
            "మరో 15 నిమిషాల్లో రాహుకాలం (${panchang.rahuKalam}) ప్రారంభం కానుంది. ముఖ్యమైన పనులను వాయిదా వేసుకోండి."
        } else {
            "Rahu Kalam starts in 15 minutes (${panchang.rahuKalam}). Consider avoiding new ventures."
        }

        val pendingIntent = openDestinationPendingIntent(DEST_PANCHANG, requestCode = 102)

        val notification = NotificationCompat.Builder(context, CHANNEL_RAHU_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return safeNotify(NOTIFICATION_RAHU_ID, notification)
    }

    fun showUpcomingFestivalNotification(
        language: Language,
        city: City,
        onlyIfTomorrowMajor: Boolean = false,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val nextFestival = if (onlyIfTomorrowMajor) {
            FestivalCalendar.on(context, today.plusDays(1), city.latitude, city.longitude)
                .firstOrNull { it.isMajor }
        } else {
            FestivalCalendar.nextMajor(context, today, city.latitude, city.longitude)
        } ?: return false

        val isTelugu = language == Language.TELUGU
        val title = if (isTelugu) "రేపు విశేష పర్వదినం: ${nextFestival.nameTe}" else "Tomorrow's Festival: ${nextFestival.nameEn}"
        val text = if (isTelugu) {
            "${nextFestival.tithiTe} • ${nextFestival.descriptionTe.take(120)}..."
        } else {
            "${nextFestival.tithiEn} • ${nextFestival.descriptionEn.take(120)}..."
        }

        val pendingIntent = openDestinationPendingIntent(DEST_FESTIVALS, requestCode = 103)

        val notification = NotificationCompat.Builder(context, CHANNEL_FESTIVALS_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return safeNotify(NOTIFICATION_FESTIVAL_ID, notification)
    }

    fun showPhase4BSpiritualReminder(
        notificationId: Int,
        title: String,
        body: String,
        destination: String,
        eventId: String? = null,
        eventDate: String? = null
    ): Boolean {
        val pendingIntent = openDestinationPendingIntent(
            destination = destination,
            requestCode = notificationId,
            eventId = eventId,
            eventDate = eventDate
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_FESTIVALS_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        return safeNotify(notificationId, notification)
    }

    fun showPersonalEventReminder(
        stableNotificationId: Int,
        title: String,
        body: String,
        eventId: String,
        eventDate: String,
        language: Language = Language.ENGLISH
    ): Boolean {
        val isTelugu = language == Language.TELUGU
        val pendingIntent = openDestinationPendingIntent(
            destination = DEST_CALENDAR,
            requestCode = stableNotificationId,
            eventId = eventId,
            eventDate = eventDate
        )
        // Protect family names, occasions, and personal event details on locked screens.
        val publicPlaceholder = NotificationCompat.Builder(context, CHANNEL_FESTIVALS_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (isTelugu) "శుభోదయం స్మరణ" else "Shubhodaya Reminder")
            .setContentText(if (isTelugu) "మీ క్యాలెండర్‌లో వ్యక్తిగత స్మరణ ఉంది" else "You have a personal calendar reminder")
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL_FESTIVALS_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicPlaceholder)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        return safeNotify(stableNotificationId, notification)
    }

    fun triggerTestNotification(
        type: String,
        prefs: UserPreferences,
        panchang: PanchangData,
        recentArticles: List<com.example.data.model.RssArticle> = emptyList(),
        verifiedMatch: com.example.data.model.LiveCricketMatch? = null
    ): Boolean = when (type) {
        "MORNING" -> showMorningPanchangNotification(
            panchang = panchang,
            language = prefs.language,
            rasi = prefs.selectedRasi,
            includeHoroscopeSummary = false
        )
        "HOROSCOPE" -> showDailyHoroscopeNotification(prefs.selectedRasi, prefs.language)
        "NEWS" -> {
            val isTelugu = prefs.language == Language.TELUGU
            val headlines = recentArticles.ifEmpty {
                listOf(
                    com.example.data.model.RssArticle(
                        id = "debug_test_news",
                        title = if (isTelugu) "ఇది వార్తా నోటిఫికేషన్ పరీక్ష మాత్రమే" else "Debug test: tap to open News screen",
                        link = "https://shubhodayam.prodxstore.com"
                    )
                )
            }
            showDailyNewsDigestNotification(headlines, prefs.language, isTest = true)
        }
        "CRICKET" -> {
            val isTelugu = prefs.language == Language.TELUGU
            val targetMatch = verifiedMatch ?: com.example.data.model.LiveCricketMatch(
                id = "debug_test_cricket",
                name = if (isTelugu) "భారత్ క్రికెట్ అలర్ట్ పరీక్ష" else "India Cricket Alert Test"
            )
            val title = if (isTelugu) "టెస్ట్: భారత క్రికెట్ అలర్ట్" else "Test: India Cricket Alert"
            val body = if (verifiedMatch != null) {
                if (isTelugu) "${verifiedMatch.name} • ${verifiedMatch.status}"
                else "${verifiedMatch.name} • ${verifiedMatch.status}"
            } else {
                if (isTelugu) "ఇది డీబగ్ టెస్ట్ మాత్రమే. నిజమైన మ్యాచ్ డేటా అందుబాటులో ఉన్నప్పుడే లైవ్ అలర్ట్‌లు పంపబడతాయి."
                else "Debug test only. Live alerts are sent only for verified India international matches."
            }
            showIndiaCricketNotification(
                match = targetMatch,
                eventType = "TEST",
                title = title,
                body = body,
                notificationId = NOTIFICATION_CRICKET_BASE_ID + 399
            )
        }
        "RAHU" -> showRahuKalamReminder(panchang, prefs.language)
        "FESTIVAL" -> showUpcomingFestivalNotification(prefs.language, prefs.selectedCity, onlyIfTomorrowMajor = false)
        else -> false
    }
}
