package com.example.data.phase4c

import com.example.data.model.City
import com.example.data.model.Language
import com.example.data.model.PanchangData
import com.example.data.model.PanchangProvider
import java.time.LocalDate
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

/**
 * Local-only Family Profile record.
 * Privacy constraints:
 * - Zero Aadhaar, phone numbers, contact permissions, or precise GPS coordinates.
 * - Gender and birth details are strictly optional.
 * - Rasi and Nakshatra are clearly marked as user-provided manual selections unless
 *   computed by a verified engine with complete birth details, time zone, and coordinates.
 */
data class FamilyProfile(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val relationship: String = "Self",
    val birthDate: LocalDate? = null,
    val birthTime: String? = null, // Optional HH:mm
    val birthCity: String? = null,
    val rasiId: String? = null,
    val nakshatraId: String? = null,
    val isManualRasi: Boolean = true,
    val isManualNakshatra: Boolean = true,
    val preferredLanguage: Language? = null,
    val remindersEnabled: Boolean = true,
    val linkedNumerologyProfileId: String? = null,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun isValid(): Boolean = id.isNotBlank() && displayName.trim().isNotEmpty()
}

enum class RelationshipPreset(val key: String, val labelTe: String, val labelEn: String) {
    SELF("Self", "నేను", "Self"),
    SPOUSE("Spouse", "జీవిత భాగస్వామి", "Spouse"),
    SON("Son", "కుమారుడు", "Son"),
    DAUGHTER("Daughter", "కుమార్తె", "Daughter"),
    FATHER("Father", "తండ్రి", "Father"),
    MOTHER("Mother", "తల్లి", "Mother"),
    GRANDPARENT("Grandparent", "తాత/అమ్మమ్మ/నానమ్మ", "Grandparent"),
    SIBLING("Sibling", "తోబుట్టువు", "Sibling"),
    CUSTOM("Custom", "ఇతరులు", "Custom");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class EventCategory(val labelTe: String, val labelEn: String) {
    BIRTHDAY("పుట్టినరోజు", "Birthday"),
    ANNIVERSARY("వివాహ వార్షికోత్సవం", "Wedding Anniversary"),
    FAMILY_OCCASION("కుటుంబ వేడుక", "Family Occasion"),
    PERSONAL_POOJA("వ్యక్తిగత పూజ", "Personal Pooja"),
    SPIRITUAL_REMINDER("ఆధ్యాత్మిక స్మరణ", "Spiritual Reminder"),
    GENERAL_REMINDER("సాధారణ రిమైండర్", "General Reminder"),
    CUSTOM("ప్రత్యేక కార్యక్రమం", "Custom Event");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

enum class RecurrenceType(val labelTe: String, val labelEn: String) {
    ONE_TIME("ఒకసారి", "One-time"),
    ANNUAL("ప్రతి సంవత్సరం", "Annual"),
    MONTHLY("ప్రతి నెల", "Monthly");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

data class PersonalEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: EventCategory = EventCategory.FAMILY_OCCASION,
    val linkedProfileId: String? = null,
    val eventDate: LocalDate,
    val eventTime: String? = null, // Optional HH:mm (display metadata for when the event happens)
    val reminderTime: String? = null, // Optional HH:mm (overrides global daily reminder time when set)
    val recurrenceType: RecurrenceType = RecurrenceType.ONE_TIME,
    val reminderEnabled: Boolean = true,
    val advanceOffsetDays: Int = 0, // 0 = same day, 1 = day before, etc.
    val notes: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun isValid(): Boolean {
        val validReminderTime = reminderTime.isNullOrBlank() || REMINDER_TIME_REGEX.matches(reminderTime.trim())
        return id.isNotBlank() && title.trim().isNotEmpty() && advanceOffsetDays in 0..30 && validReminderTime
    }

    /** Resolves the HH:mm slot used to schedule this event's reminder notification. */
    fun effectiveReminderTime(globalReminderTime: String): String =
        reminderTime?.trim()?.takeIf { REMINDER_TIME_REGEX.matches(it) }
            ?: globalReminderTime.trim().takeIf { REMINDER_TIME_REGEX.matches(it) }
            ?: DEFAULT_REMINDER_TIME

    /** Stable deterministic notification ID derived from event UUID hash. */
    fun stableNotificationId(baseId: Int = 1100): Int = baseId + (id.hashCode() and 0x7FFFFFFF) % 50000

    companion object {
        const val DEFAULT_REMINDER_TIME = "08:00"
        val REMINDER_TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    }
}

/**
 * Explicit, documented recurrence calculation policy:
 * - Original [PersonalEvent.eventDate] is NEVER mutated.
 * - ANNUAL Feb 29 events occur on Feb 29 in leap years and on Feb 28 in non-leap years.
 * - MONTHLY events falling on days 29–31 clamp to the last valid day of shorter months
 *   (e.g., Jan 31 -> Feb 28/29 -> Mar 31).
 * - ONE_TIME events occur only on their exact date.
 */
object EventRecurrencePolicy {
    fun occursOn(event: PersonalEvent, date: LocalDate): Boolean {
        if (!event.enabled) return false
        return when (event.recurrenceType) {
            RecurrenceType.ONE_TIME -> date == event.eventDate
            RecurrenceType.ANNUAL -> {
                if (date.isBefore(event.eventDate)) return false
                val target = resolveAnnualDateForYear(event.eventDate, date.year)
                date == target
            }
            RecurrenceType.MONTHLY -> {
                if (date.isBefore(event.eventDate)) return false
                val target = resolveMonthlyDateForMonth(event.eventDate, YearMonth.from(date))
                date == target
            }
        }
    }

    fun resolveAnnualDateForYear(original: LocalDate, year: Int): LocalDate {
        val monthDay = MonthDay.of(original.monthValue, original.dayOfMonth)
        return if (monthDay.monthValue == 2 && monthDay.dayOfMonth == 29 && !YearMonth.of(year, 2).isLeapYear) {
            LocalDate.of(year, 2, 28)
        } else {
            monthDay.atYear(year)
        }
    }

    fun resolveMonthlyDateForMonth(original: LocalDate, month: YearMonth): LocalDate {
        val day = original.dayOfMonth.coerceAtMost(month.lengthOfMonth())
        return month.atDay(day)
    }

    /** Returns the next occurrence on or after [from], or null for past ONE_TIME / disabled events. */
    fun nextOccurrence(event: PersonalEvent, from: LocalDate): LocalDate? {
        if (!event.enabled) return null
        return when (event.recurrenceType) {
            RecurrenceType.ONE_TIME -> event.eventDate.takeIf { !it.isBefore(from) }
            RecurrenceType.ANNUAL -> {
                val baseYear = maxOf(from.year, event.eventDate.year)
                val candidate = resolveAnnualDateForYear(event.eventDate, baseYear)
                if (!candidate.isBefore(from)) candidate else resolveAnnualDateForYear(event.eventDate, baseYear + 1)
            }
            RecurrenceType.MONTHLY -> {
                val startMonth = maxOf(YearMonth.from(from), YearMonth.from(event.eventDate))
                val candidate = resolveMonthlyDateForMonth(event.eventDate, startMonth)
                if (!candidate.isBefore(from)) candidate else resolveMonthlyDateForMonth(event.eventDate, startMonth.plusMonths(1))
            }
        }
    }

    fun eventsInMonth(events: List<PersonalEvent>, month: YearMonth): Map<LocalDate, List<PersonalEvent>> {
        val result = mutableMapOf<LocalDate, MutableList<PersonalEvent>>()
        val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
        for (event in events) {
            if (!event.enabled) continue
            for (day in days) {
                if (occursOn(event, day)) {
                    result.getOrPut(day) { mutableListOf() }.add(event)
                }
            }
        }
        return result
    }

    fun upcomingInRange(
        events: List<PersonalEvent>,
        from: LocalDate,
        daysAhead: Long = 365
    ): List<Pair<LocalDate, PersonalEvent>> {
        val limit = from.plusDays(daysAhead)
        val out = mutableListOf<Pair<LocalDate, PersonalEvent>>()
        for (event in events) {
            if (!event.enabled) continue
            var cursor = nextOccurrence(event, from) ?: continue
            var guard = 0
            while (!cursor.isAfter(limit) && guard < 24) {
                out.add(cursor to event)
                cursor = when (event.recurrenceType) {
                    RecurrenceType.ONE_TIME -> break
                    RecurrenceType.ANNUAL -> resolveAnnualDateForYear(event.eventDate, cursor.year + 1)
                    RecurrenceType.MONTHLY -> resolveMonthlyDateForMonth(event.eventDate, YearMonth.from(cursor).plusMonths(1))
                }
                guard++
            }
        }
        return out.sortedWith(compareBy<Pair<LocalDate, PersonalEvent>> { it.first }.thenBy { it.second.title })
    }
}

/**
 * Distinct tracking of actual notification delivery outcomes vs worker execution.
 */
enum class NotificationDeliveryStatus(val labelTe: String, val labelEn: String) {
    POSTED("పంపబడింది", "Posted"),
    SKIPPED_PERMISSION("అనుమతి లేదు", "Skipped (No Permission)"),
    SKIPPED_DUPLICATE("ఇప్పటికే పంపబడింది", "Skipped (Duplicate)"),
    NO_EVENT("కార్యక్రమం లేదు", "No Matching Event"),
    DISABLED("ఆఫ్‌లో ఉంది", "Disabled"),
    ERROR("లోపం", "Error");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

data class ReminderExecutionRecord(
    val id: String = UUID.randomUUID().toString(),
    val type: String, // "MORNING", "RAHU", "FESTIVAL", "FEST_PREP", "DAILY_PRAYER", "OBSERVANCE", "PERSONAL_EVENT"
    val targetDate: String,
    val status: NotificationDeliveryStatus,
    val timestampMs: Long = System.currentTimeMillis(),
    val summary: String = ""
)

/**
 * Customizable optional Home dashboard sections.
 * Essential hero header, Panchangam card, and bottom navigation always remain accessible.
 */
enum class HomeSectionId(val labelTe: String, val labelEn: String) {
    DAILY_DEVOTIONAL("నేటి భక్తి గ్రంథం", "Daily Devotional"),
    POOJA_COMPANION("నేటి పూజా సహాయకుడు", "Pooja Companion"),
    UPCOMING_FESTIVAL("రాబోయే పండుగ", "Upcoming Festival"),
    PERSONAL_EVENTS("వ్యక్తిగత కార్యక్రమాలు", "Personal Events"),
    TEMPLE_DISCOVERY("ఆలయ దర్శిని & యాత్ర", "Temple Discovery"),
    LIVE_TV("లైవ్ టీవీ ఛానెళ్లు", "Live TV"),
    QUICK_TOOLS("త్వరిత సాధనాలు", "Quick Tools"),
    NEWS("తాజా వార్తలు", "Top News"),
    HOROSCOPE("మీ రాశి ఫలాలు", "Your Rasi Today"),
    PLANNING_FUNCTION("శుభలేఖ & ముహూర్తాలు", "Planning a Function"),
    BABY_NAMES("తెలుగు బేబీ పేర్లు", "Telugu Baby Names");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

data class HomeDashboardConfig(
    val orderedSections: List<HomeSectionId> = HomeSectionId.entries.toList(),
    val hiddenSections: Set<HomeSectionId> = emptySet()
) {
    fun normalized(): HomeDashboardConfig {
        val deduped = orderedSections.distinct().toMutableList()
        HomeSectionId.entries.forEach { id ->
            if (id !in deduped) deduped.add(id)
        }
        return copy(orderedSections = deduped)
    }

    fun visibleSections(): List<HomeSectionId> = normalized().orderedSections.filterNot { it in hiddenSections }

    fun moveUp(id: HomeSectionId): HomeDashboardConfig {
        val list = normalized().orderedSections.toMutableList()
        val idx = list.indexOf(id)
        if (idx <= 0) return this
        list[idx] = list[idx - 1]
        list[idx - 1] = id
        return copy(orderedSections = list)
    }

    fun moveDown(id: HomeSectionId): HomeDashboardConfig {
        val list = normalized().orderedSections.toMutableList()
        val idx = list.indexOf(id)
        if (idx < 0 || idx >= list.lastIndex) return this
        list[idx] = list[idx + 1]
        list[idx + 1] = id
        return copy(orderedSections = list)
    }

    fun toggleVisibility(id: HomeSectionId): HomeDashboardConfig {
        val updatedHidden = if (id in hiddenSections) hiddenSections - id else hiddenSections + id
        return normalized().copy(hiddenSections = updatedHidden)
    }

    companion object {
        fun default(): HomeDashboardConfig = HomeDashboardConfig()
    }
}

/**
 * Bounded LRU cache for Panchangam date calculations keyed by city, date, timezone, and engine version.
 * Thread-safe via synchronization so UI and background coroutines can query safely.
 */
class CalendarPanchangCache(private val maxEntries: Int = 400) {
    private val map = object : LinkedHashMap<String, PanchangData>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PanchangData>?): Boolean =
            size > maxEntries
    }

    fun keyFor(
        date: LocalDate,
        city: City,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calcVersion: String = CALCULATION_VERSION
    ): String = "${city.id}|$date|${zoneId.id}|$calcVersion"

    @Synchronized
    fun get(
        date: LocalDate,
        city: City,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calcVersion: String = CALCULATION_VERSION
    ): PanchangData? = map[keyFor(date, city, zoneId, calcVersion)]

    @Synchronized
    fun getOrCompute(
        date: LocalDate,
        city: City,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calcVersion: String = CALCULATION_VERSION
    ): PanchangData {
        val key = keyFor(date, city, zoneId, calcVersion)
        map[key]?.let { return it }
        val computed = PanchangProvider.getPanchangForDate(date, city)
        map[key] = computed
        return computed
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun invalidateAll() {
        map.clear()
    }

    @Synchronized
    fun invalidateCity(cityId: String) {
        val prefix = "$cityId|"
        val it = map.keys.iterator()
        while (it.hasNext()) {
            if (it.next().startsWith(prefix)) it.remove()
        }
    }

    companion object {
        const val CALCULATION_VERSION = "panchang_v1"
    }
}
