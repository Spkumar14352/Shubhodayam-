package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.phase4c.NotificationDeliveryStatus
import com.example.data.phase4c.ReminderExecutionRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ReminderCenterState(
    val schemaVersion: Int = ReminderCenterRepository.SCHEMA_VERSION,
    val subscribedFestivalBaseIds: Set<String> = emptySet(),
    val personalEventRemindersEnabled: Boolean = true,
    val personalEventReminderTime: String = "08:00",
    /** Privacy-safe default: private family event titles are hidden from home-screen widgets. */
    val showUpcomingEventOnWidget: Boolean = false,
    val executionHistory: List<ReminderExecutionRecord> = emptyList()
)

/**
 * Local-only repository for Phase 4C Smart Reminder Center preferences,
 * individual festival subscriptions, widget privacy opt-in, and actual notification delivery history.
 */
class ReminderCenterRepository(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<ReminderCenterState> = _state.asStateFlow()

    @Synchronized
    private fun loadState(): ReminderCenterState {
        val p = prefs ?: return ReminderCenterState()
        val subs = p.getStringSet(KEY_SUBSCRIBED_FESTIVALS, emptySet())
            ?.filter { it.isNotBlank() }?.toSet().orEmpty()
        val history = parseHistory(p.getString(KEY_EXECUTION_HISTORY, null))
        return ReminderCenterState(
            schemaVersion = p.getInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION),
            subscribedFestivalBaseIds = subs,
            personalEventRemindersEnabled = p.getBoolean(KEY_PERSONAL_REM_ENABLED, true),
            personalEventReminderTime = p.getString(KEY_PERSONAL_REM_TIME, "08:00") ?: "08:00",
            showUpcomingEventOnWidget = p.getBoolean(KEY_WIDGET_SHOW_EVENT, false),
            executionHistory = history
        )
    }

    private fun parseHistory(raw: String?): List<ReminderExecutionRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val status = runCatching {
                        NotificationDeliveryStatus.valueOf(obj.optString("status"))
                    }.getOrDefault(NotificationDeliveryStatus.ERROR)
                    add(
                        ReminderExecutionRecord(
                            id = obj.optString("id").ifBlank { "$i" },
                            type = obj.optString("type", "REMINDER"),
                            targetDate = obj.optString("targetDate", ""),
                            status = status,
                            timestampMs = obj.optLong("timestampMs", 0L),
                            summary = obj.optString("summary", "")
                        )
                    )
                }
            }.take(MAX_HISTORY)
        }.getOrDefault(emptyList())
    }

    private fun persistHistory(history: List<ReminderExecutionRecord>) {
        val arr = JSONArray()
        history.take(MAX_HISTORY).forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("type", r.type)
                    .put("targetDate", r.targetDate)
                    .put("status", r.status.name)
                    .put("timestampMs", r.timestampMs)
                    .put("summary", r.summary)
            )
        }
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_EXECUTION_HISTORY, arr.toString())
        }
    }

    @Synchronized
    fun toggleFestivalSubscription(baseId: String) {
        if (baseId.isBlank()) return
        val current = _state.value.subscribedFestivalBaseIds
        val updated = if (baseId in current) current - baseId else current + baseId
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putStringSet(KEY_SUBSCRIBED_FESTIVALS, updated)
        }
        _state.value = _state.value.copy(subscribedFestivalBaseIds = updated)
    }

    @Synchronized
    fun setPersonalEventRemindersEnabled(enabled: Boolean) {
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putBoolean(KEY_PERSONAL_REM_ENABLED, enabled)
        }
        _state.value = _state.value.copy(personalEventRemindersEnabled = enabled)
    }

    @Synchronized
    fun setPersonalEventReminderTime(timeStr: String) {
        val clean = timeStr.trim().ifBlank { "08:00" }
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_PERSONAL_REM_TIME, clean)
        }
        _state.value = _state.value.copy(personalEventReminderTime = clean)
    }

    @Synchronized
    fun setShowUpcomingEventOnWidget(show: Boolean) {
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putBoolean(KEY_WIDGET_SHOW_EVENT, show)
        }
        _state.value = _state.value.copy(showUpcomingEventOnWidget = show)
    }

    @Synchronized
    fun recordExecution(record: ReminderExecutionRecord) {
        val updated = (listOf(record) + _state.value.executionHistory).take(MAX_HISTORY)
        persistHistory(updated)
        _state.value = _state.value.copy(executionHistory = updated)
    }

    @Synchronized
    fun clearExecutionHistory() {
        prefs?.edit { remove(KEY_EXECUTION_HISTORY) }
        _state.value = _state.value.copy(executionHistory = emptyList())
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_reminder_center_prefs"
        const val SCHEMA_VERSION = 1
        const val MAX_HISTORY = 30

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_SUBSCRIBED_FESTIVALS = "subscribed_festival_base_ids"
        private const val KEY_PERSONAL_REM_ENABLED = "personal_event_reminders_enabled"
        private const val KEY_PERSONAL_REM_TIME = "personal_event_reminder_time"
        private const val KEY_WIDGET_SHOW_EVENT = "widget_show_upcoming_event"
        private const val KEY_EXECUTION_HISTORY = "execution_history_json"
    }
}
