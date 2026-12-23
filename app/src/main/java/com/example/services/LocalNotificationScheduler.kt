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
        const val CHANNEL_RAHU_ID = "shubhodaya_rahu_channel"
        const val CHANNEL_FESTIVALS_ID = "shubhodaya_festivals_channel"

        const val NOTIFICATION_MORNING_ID = 1001
        const val NOTIFICATION_RAHU_ID = 1002
        const val NOTIFICATION_FESTIVAL_ID = 1003
        const val NOTIFICATION_DAILY_PRAYER_ID = 1004
        const val NOTIFICATION_FESTIVAL_PREP_ID = 1005
        const val NOTIFICATION_FESTIVAL_DAY_ID = 1006
        const val NOTIFICATION_OBSERVANCE_ID = 1007

        const val EXTRA_NOTIFICATION_DEST = "extra_notification_destination"
        const val DEST_PANCHANG = "panchang"
        const val DEST_HOROSCOPE = "horoscope"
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
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val panchangChannel = NotificationChannel(
                CHANNEL_PANCHANG_ID,
                "Daily Panchangam & Horoscope (పంచాంగం & రాశి ఫలాలు)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily morning reminders to check today's Panchangam and Rasi Phalalu"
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

            notificationManager.createNotificationChannel(panchangChannel)
            notificationManager.createNotificationChannel(rahuChannel)
            notificationManager.createNotificationChannel(festivalChannel)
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
        rasi: Rasi? = null
    ): Boolean {
        val isTelugu = language == Language.TELUGU
        val title = if (isTelugu) {
            "శుభోదయం! నేటి పంచాంగం & రాశి ఫలాలు"
        } else {
            "Shubhodaya! Daily Panchangam & Horoscope"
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
                if (rasi != null) {
                    append("\n${rasi.symbol} ${rasi.nameTe} రాశి: ${rasi.todayPredictionTe}")
                    append("\nఅదృష్ట సంఖ్య: ${rasi.luckyNumber} • రంగు: ${rasi.luckyColorTe}")
                }
            } else {
                append("Tithi: ${panchang.tithiEn} | Nakshatra: ${panchang.nakshatramEn}\n")
                append("Rahu Kalam: ${panchang.rahuKalam}")
                if (rasi != null) {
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

        val notification = NotificationCompat.Builder(context, CHANNEL_PANCHANG_ID)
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
            .addAction(
                0,
                if (isTelugu) "రాశి ఫలాలు" else "Horoscope",
                horoscopeIntent
            )
            .setAutoCancel(true)
            .build()

        return safeNotify(NOTIFICATION_MORNING_ID, notification)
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

    fun triggerTestNotification(type: String, prefs: UserPreferences, panchang: PanchangData): Boolean = when (type) {
        "MORNING" -> showMorningPanchangNotification(panchang, prefs.language, prefs.selectedRasi)
        "RAHU" -> showRahuKalamReminder(panchang, prefs.language)
        "FESTIVAL" -> showUpcomingFestivalNotification(prefs.language, prefs.selectedCity, onlyIfTomorrowMajor = false)
        else -> false
    }
}
