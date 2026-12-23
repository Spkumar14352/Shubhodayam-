package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.model.Language
import com.example.data.model.NumerologyProfile
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.FamilyProfile
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class FamilyAndEventsState(
    val schemaVersion: Int = FamilyAndEventsRepository.SCHEMA_VERSION,
    val profiles: List<FamilyProfile> = emptyList(),
    val activeProfileId: String? = null,
    val events: List<PersonalEvent> = emptyList()
) {
    val activeProfile: FamilyProfile? get() = profiles.firstOrNull { it.id == activeProfileId }
}

/**
 * Strict local-only persistence for private Family Profiles and Personal Events.
 * Both SharedPreferences files are automatically excluded from Android cloud backup
 * and device-transfer rules via the strict allowlist in res/xml/backup_rules.xml.
 * Zero data is ever sent to Gemini, Supabase, or analytics.
 */
class FamilyAndEventsRepository(
    context: Context? = null,
    private val profilesPrefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PROFILES_PREFS_NAME,
        Context.MODE_PRIVATE
    ),
    private val eventsPrefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        EVENTS_PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<FamilyAndEventsState> = _state.asStateFlow()

    @Synchronized
    private fun loadState(): FamilyAndEventsState {
        val profiles = parseProfiles(profilesPrefs?.getString(KEY_PROFILES_JSON, null))
        val rawActive = profilesPrefs?.getString(KEY_ACTIVE_PROFILE_ID, null)
        val activeId = rawActive?.takeIf { id -> profiles.any { it.id == id } } ?: profiles.firstOrNull()?.id
        val validProfileIds = profiles.map { it.id }.toSet()
        val events = parseEvents(eventsPrefs?.getString(KEY_EVENTS_JSON, null), validProfileIds)
        return FamilyAndEventsState(
            schemaVersion = SCHEMA_VERSION,
            profiles = profiles,
            activeProfileId = activeId,
            events = events
        )
    }

    private fun parseProfiles(raw: String?): List<FamilyProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val seenIds = mutableSetOf<String>()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim().takeIf { it.isNotEmpty() && seenIds.add(it) } ?: continue
                    val name = obj.optString("displayName").trim().takeIf { it.isNotEmpty() } ?: continue
                    val birthDate = obj.optString("birthDate").takeIf { it.isNotBlank() }?.let {
                        runCatching { LocalDate.parse(it) }.getOrNull()
                    }
                    val lang = when (obj.optString("preferredLanguage")) {
                        "te" -> Language.TELUGU
                        "en" -> Language.ENGLISH
                        else -> null
                    }
                    add(
                        FamilyProfile(
                            id = id,
                            displayName = name,
                            relationship = obj.optString("relationship", "Self").ifBlank { "Self" },
                            birthDate = birthDate,
                            birthTime = obj.optString("birthTime").takeIf { it.isNotBlank() },
                            birthCity = obj.optString("birthCity").takeIf { it.isNotBlank() },
                            rasiId = obj.optString("rasiId").takeIf { it.isNotBlank() },
                            nakshatraId = obj.optString("nakshatraId").takeIf { it.isNotBlank() },
                            isManualRasi = obj.optBoolean("isManualRasi", true),
                            isManualNakshatra = obj.optBoolean("isManualNakshatra", true),
                            preferredLanguage = lang,
                            remindersEnabled = obj.optBoolean("remindersEnabled", true),
                            linkedNumerologyProfileId = obj.optString("linkedNumerologyProfileId").takeIf { it.isNotBlank() },
                            notes = obj.optString("notes", ""),
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseEvents(raw: String?, validProfileIds: Set<String>): List<PersonalEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val seenIds = mutableSetOf<String>()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim().takeIf { it.isNotEmpty() && seenIds.add(it) } ?: continue
                    val title = obj.optString("title").trim().takeIf { it.isNotEmpty() } ?: continue
                    val date = obj.optString("eventDate").takeIf { it.isNotBlank() }?.let {
                        runCatching { LocalDate.parse(it) }.getOrNull()
                    } ?: continue
                    val category = runCatching {
                        EventCategory.valueOf(obj.optString("category", EventCategory.FAMILY_OCCASION.name))
                    }.getOrDefault(EventCategory.FAMILY_OCCASION)
                    val recurrence = runCatching {
                        RecurrenceType.valueOf(obj.optString("recurrenceType", RecurrenceType.ONE_TIME.name))
                    }.getOrDefault(RecurrenceType.ONE_TIME)
                    val linkedProfile = obj.optString("linkedProfileId").takeIf { it in validProfileIds }
                    add(
                        PersonalEvent(
                            id = id,
                            title = title,
                            category = category,
                            linkedProfileId = linkedProfile,
                            eventDate = date,
                            eventTime = obj.optString("eventTime").takeIf { it.isNotBlank() },
                            reminderTime = obj.optString("reminderTime").takeIf { it.isNotBlank() },
                            recurrenceType = recurrence,
                            reminderEnabled = obj.optBoolean("reminderEnabled", true),
                            advanceOffsetDays = obj.optInt("advanceOffsetDays", 0).coerceIn(0, 30),
                            notes = obj.optString("notes", ""),
                            enabled = obj.optBoolean("enabled", true),
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistProfiles(profiles: List<FamilyProfile>, activeId: String?) {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("displayName", p.displayName.trim())
                    .put("relationship", p.relationship.trim())
                    .put("birthDate", p.birthDate?.toString().orEmpty())
                    .put("birthTime", p.birthTime.orEmpty())
                    .put("birthCity", p.birthCity.orEmpty())
                    .put("rasiId", p.rasiId.orEmpty())
                    .put("nakshatraId", p.nakshatraId.orEmpty())
                    .put("isManualRasi", p.isManualRasi)
                    .put("isManualNakshatra", p.isManualNakshatra)
                    .put("preferredLanguage", p.preferredLanguage?.code.orEmpty())
                    .put("remindersEnabled", p.remindersEnabled)
                    .put("linkedNumerologyProfileId", p.linkedNumerologyProfileId.orEmpty())
                    .put("notes", p.notes.trim())
                    .put("createdAtMs", p.createdAtMs)
            )
        }
        profilesPrefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_PROFILES_JSON, arr.toString())
            if (activeId != null) putString(KEY_ACTIVE_PROFILE_ID, activeId) else remove(KEY_ACTIVE_PROFILE_ID)
        }
    }

    private fun persistEvents(events: List<PersonalEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title.trim())
                    .put("category", e.category.name)
                    .put("linkedProfileId", e.linkedProfileId.orEmpty())
                    .put("eventDate", e.eventDate.toString())
                    .put("eventTime", e.eventTime.orEmpty())
                    .put("reminderTime", e.reminderTime.orEmpty())
                    .put("recurrenceType", e.recurrenceType.name)
                    .put("reminderEnabled", e.reminderEnabled)
                    .put("advanceOffsetDays", e.advanceOffsetDays.coerceIn(0, 30))
                    .put("notes", e.notes.trim())
                    .put("enabled", e.enabled)
                    .put("createdAtMs", e.createdAtMs)
            )
        }
        eventsPrefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_EVENTS_JSON, arr.toString())
        }
    }

    @Synchronized
    fun upsertProfile(profile: FamilyProfile): Boolean {
        if (!profile.isValid()) return false
        val cleaned = profile.copy(
            displayName = profile.displayName.trim(),
            relationship = profile.relationship.trim().ifBlank { "Custom" },
            birthTime = profile.birthTime?.trim()?.takeIf { it.isNotEmpty() },
            birthCity = profile.birthCity?.trim()?.takeIf { it.isNotEmpty() },
            notes = profile.notes.trim()
        )
        val current = _state.value.profiles
        val idx = current.indexOfFirst { it.id == cleaned.id }
        val updated = if (idx >= 0) {
            current.toMutableList().apply { set(idx, cleaned) }
        } else {
            current + cleaned
        }
        val activeId = _state.value.activeProfileId ?: cleaned.id
        persistProfiles(updated, activeId)
        _state.value = _state.value.copy(profiles = updated, activeProfileId = activeId)
        return true
    }

    @Synchronized
    fun deleteProfile(profileId: String) {
        val updatedProfiles = _state.value.profiles.filterNot { it.id == profileId }
        val newActive = _state.value.activeProfileId
            ?.takeIf { id -> updatedProfiles.any { it.id == id } }
            ?: updatedProfiles.firstOrNull()?.id
        // Unlink events referencing the deleted profile instead of deleting user events unexpectedly.
        val updatedEvents = _state.value.events.map { e ->
            if (e.linkedProfileId == profileId) e.copy(linkedProfileId = null) else e
        }
        persistProfiles(updatedProfiles, newActive)
        persistEvents(updatedEvents)
        _state.value = _state.value.copy(
            profiles = updatedProfiles,
            activeProfileId = newActive,
            events = updatedEvents
        )
    }

    @Synchronized
    fun selectActiveProfile(profileId: String) {
        if (_state.value.profiles.none { it.id == profileId }) return
        profilesPrefs?.edit { putString(KEY_ACTIVE_PROFILE_ID, profileId) }
        _state.value = _state.value.copy(activeProfileId = profileId)
    }

    /**
     * Non-destructive one-way import from existing local NumerologyProfile records.
     * Skips any profile already linked to the same Numerology ID.
     */
    @Synchronized
    fun importFromNumerology(numerologyProfiles: List<NumerologyProfile>): Int {
        val existingLinks = _state.value.profiles.mapNotNull { it.linkedNumerologyProfileId }.toSet()
        var imported = 0
        numerologyProfiles.forEach { num ->
            if (num.id in existingLinks) return@forEach
            val ok = upsertProfile(
                FamilyProfile(
                    displayName = num.fullName.ifBlank { num.label },
                    relationship = num.label.ifBlank { "Custom" },
                    birthDate = num.birthDate,
                    linkedNumerologyProfileId = num.id
                )
            )
            if (ok) imported++
        }
        return imported
    }

    @Synchronized
    fun upsertEvent(event: PersonalEvent): Boolean {
        if (!event.isValid()) return false
        val validProfileId = event.linkedProfileId?.takeIf { id ->
            _state.value.profiles.any { it.id == id }
        }
        val cleaned = event.copy(
            title = event.title.trim(),
            linkedProfileId = validProfileId,
            eventTime = event.eventTime?.trim()?.takeIf { it.isNotEmpty() },
            reminderTime = event.reminderTime?.trim()?.takeIf { it.isNotEmpty() },
            advanceOffsetDays = event.advanceOffsetDays.coerceIn(0, 30),
            notes = event.notes.trim()
        )
        val current = _state.value.events
        val idx = current.indexOfFirst { it.id == cleaned.id }
        val updated = if (idx >= 0) {
            current.toMutableList().apply { set(idx, cleaned) }
        } else {
            current + cleaned
        }
        persistEvents(updated)
        _state.value = _state.value.copy(events = updated)
        return true
    }

    @Synchronized
    fun deleteEvent(eventId: String) {
        val updated = _state.value.events.filterNot { it.id == eventId }
        persistEvents(updated)
        _state.value = _state.value.copy(events = updated)
    }

    @Synchronized
    fun toggleEventEnabled(eventId: String) {
        val updated = _state.value.events.map { e ->
            if (e.id == eventId) e.copy(enabled = !e.enabled) else e
        }
        persistEvents(updated)
        _state.value = _state.value.copy(events = updated)
    }

    @Synchronized
    fun clearAllLocalData() {
        profilesPrefs?.edit { clear() }
        eventsPrefs?.edit { clear() }
        _state.value = FamilyAndEventsState()
    }

    companion object {
        const val PROFILES_PREFS_NAME = "shubhodaya_family_profiles_prefs"
        const val EVENTS_PREFS_NAME = "shubhodaya_personal_events_prefs"
        const val SCHEMA_VERSION = 1

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_PROFILES_JSON = "family_profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_family_profile_id"
        private const val KEY_EVENTS_JSON = "personal_events_json"
    }
}
