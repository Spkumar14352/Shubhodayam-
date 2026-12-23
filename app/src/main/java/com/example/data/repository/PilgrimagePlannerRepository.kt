package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.model.Language
import com.example.data.phase4c.EventCategory
import com.example.data.phase4c.PersonalEvent
import com.example.data.phase4c.RecurrenceType
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.PilgrimagePlan
import com.example.data.temple.PilgrimagePlannerState
import com.example.data.temple.PilgrimageStop
import com.example.data.temple.TempleCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Local-only persistence for multi-stop Pilgrimage Planner itineraries.
 * Excluded automatically from Android cloud backup via backup_rules.xml allowlist.
 * Strictly validates optional ISO dates, excludes private notes from shared text by default,
 * and supports deterministic reminder creation into FamilyAndEventsRepository.
 */
class PilgrimagePlannerRepository(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<PilgrimagePlannerState> = _state.asStateFlow()

    @Synchronized
    private fun loadState(): PilgrimagePlannerState {
        val p = prefs ?: return PilgrimagePlannerState()
        val plans = parsePlans(p.getString(KEY_PLANS_JSON, null))
        val rawActive = p.getString(KEY_ACTIVE_PLAN_ID, null)
        val activeId = rawActive?.takeIf { id -> plans.any { it.id == id } } ?: plans.firstOrNull()?.id
        return PilgrimagePlannerState(
            schemaVersion = SCHEMA_VERSION,
            plans = plans,
            activePlanId = activeId
        )
    }

    private fun parsePlans(raw: String?): List<PilgrimagePlan> {
        if (raw.isNullOrBlank()) return emptyList()
        val validTempleIds = TempleCatalog.validIds()
        return runCatching {
            val arr = JSONArray(raw)
            val seenIds = mutableSetOf<String>()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim().takeIf { it.isNotEmpty() && seenIds.add(it) } ?: continue
                    val title = obj.optString("title").trim().takeIf { it.isNotEmpty() } ?: continue
                    val rawDate = obj.optString("targetDateIso").trim().takeIf { it.isNotEmpty() }
                    val validDate = validateOptionalDateIso(rawDate)
                    val stopsArr = obj.optJSONArray("stops") ?: JSONArray()
                    val stops = buildList {
                        val seenStops = mutableSetOf<String>()
                        for (j in 0 until stopsArr.length()) {
                            val s = stopsArr.optJSONObject(j) ?: continue
                            val tId = s.optString("templeId").trim()
                            if (tId in validTempleIds && seenStops.add(tId)) {
                                add(
                                    PilgrimageStop(
                                        templeId = tId,
                                        dayNumber = s.optInt("dayNumber", 1).coerceIn(1, 30),
                                        isVisited = s.optBoolean("isVisited", false),
                                        note = s.optString("note", "").trim()
                                    )
                                )
                            }
                        }
                    }
                    add(
                        PilgrimagePlan(
                            id = id,
                            title = title,
                            targetDateIso = validDate,
                            notes = obj.optString("notes", "").trim(),
                            stops = stops,
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persist(plans: List<PilgrimagePlan>, activeId: String?) {
        val arr = JSONArray()
        plans.forEach { p ->
            val stopsArr = JSONArray()
            p.stops.forEach { s ->
                stopsArr.put(
                    JSONObject()
                        .put("templeId", s.templeId)
                        .put("dayNumber", s.dayNumber)
                        .put("isVisited", s.isVisited)
                        .put("note", s.note)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title.trim())
                    .put("targetDateIso", p.targetDateIso.orEmpty())
                    .put("notes", p.notes.trim())
                    .put("stops", stopsArr)
                    .put("createdAtMs", p.createdAtMs)
            )
        }
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_PLANS_JSON, arr.toString())
            if (activeId != null) putString(KEY_ACTIVE_PLAN_ID, activeId) else remove(KEY_ACTIVE_PLAN_ID)
        }
        _state.value = PilgrimagePlannerState(SCHEMA_VERSION, plans, activeId)
    }

    @Synchronized
    fun createPlan(title: String, targetDateIso: String? = null, notes: String = ""): PilgrimagePlan? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val cleanedDateRaw = targetDateIso?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanedDateRaw != null && validateOptionalDateIso(cleanedDateRaw) == null) {
            return null
        }
        val plan = PilgrimagePlan(
            title = cleanTitle,
            targetDateIso = cleanedDateRaw,
            notes = notes.trim()
        )
        persist(_state.value.plans + plan, plan.id)
        return plan
    }

    @Synchronized
    fun updatePlanMeta(planId: String, title: String, targetDateIso: String?, notes: String): Boolean {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return false
        val cleanedDateRaw = targetDateIso?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanedDateRaw != null && validateOptionalDateIso(cleanedDateRaw) == null) {
            return false
        }
        val current = _state.value.plans
        if (current.none { it.id == planId }) return false
        val updated = current.map {
            if (it.id == planId) {
                it.copy(
                    title = cleanTitle,
                    targetDateIso = cleanedDateRaw,
                    notes = notes.trim()
                )
            } else {
                it
            }
        }
        persist(updated, _state.value.activePlanId)
        return true
    }

    @Synchronized
    fun deletePlan(planId: String) {
        val updated = _state.value.plans.filterNot { it.id == planId }
        val newActive = _state.value.activePlanId?.takeIf { id -> updated.any { it.id == id } } ?: updated.firstOrNull()?.id
        persist(updated, newActive)
    }

    @Synchronized
    fun selectActivePlan(planId: String) {
        if (_state.value.plans.none { it.id == planId }) return
        prefs?.edit { putString(KEY_ACTIVE_PLAN_ID, planId) }
        _state.value = _state.value.copy(activePlanId = planId)
    }

    @Synchronized
    fun addStop(planId: String, templeId: String, dayNumber: Int = 1): Boolean {
        if (templeId !in TempleCatalog.validIds()) return false
        val current = _state.value.plans
        val target = current.firstOrNull { it.id == planId } ?: return false
        if (target.stops.any { it.templeId == templeId }) return false
        val updated = current.map { p ->
            if (p.id == planId) {
                p.copy(stops = p.stops + PilgrimageStop(templeId = templeId, dayNumber = dayNumber.coerceIn(1, 30)))
            } else {
                p
            }
        }
        persist(updated, _state.value.activePlanId)
        return true
    }

    @Synchronized
    fun removeStop(planId: String, templeId: String) {
        val updated = _state.value.plans.map { p ->
            if (p.id == planId) p.copy(stops = p.stops.filterNot { it.templeId == templeId }) else p
        }
        persist(updated, _state.value.activePlanId)
    }

    @Synchronized
    fun moveStopUp(planId: String, templeId: String) {
        val updated = _state.value.plans.map { p ->
            if (p.id != planId) p else {
                val list = p.stops.toMutableList()
                val idx = list.indexOfFirst { it.templeId == templeId }
                if (idx > 0) {
                    val item = list.removeAt(idx)
                    list.add(idx - 1, item)
                }
                p.copy(stops = list)
            }
        }
        persist(updated, _state.value.activePlanId)
    }

    @Synchronized
    fun moveStopDown(planId: String, templeId: String) {
        val updated = _state.value.plans.map { p ->
            if (p.id != planId) p else {
                val list = p.stops.toMutableList()
                val idx = list.indexOfFirst { it.templeId == templeId }
                if (idx >= 0 && idx < list.lastIndex) {
                    val item = list.removeAt(idx)
                    list.add(idx + 1, item)
                }
                p.copy(stops = list)
            }
        }
        persist(updated, _state.value.activePlanId)
    }

    @Synchronized
    fun toggleStopVisited(planId: String, templeId: String) {
        val updated = _state.value.plans.map { p ->
            if (p.id != planId) p else {
                p.copy(stops = p.stops.map { s ->
                    if (s.templeId == templeId) s.copy(isVisited = !s.isVisited) else s
                })
            }
        }
        persist(updated, _state.value.activePlanId)
    }

    @Synchronized
    fun optimizeRouteByDistance(planId: String, originLat: Double, originLon: Double) {
        val lookup = TempleCatalog.entries.associateBy { it.id }
        val updated = _state.value.plans.map { p ->
            if (p.id != planId) p else {
                p.copy(stops = GeoDistanceEngine.optimizeStopOrder(p.stops, lookup, originLat, originLon))
            }
        }
        persist(updated, _state.value.activePlanId)
    }

    @Synchronized
    fun clearAllLocalData() {
        prefs?.edit { clear() }
        _state.value = PilgrimagePlannerState(schemaVersion = SCHEMA_VERSION)
    }

    /**
     * Builds a deterministic [PersonalEvent] for Reminder Center integration when the plan
     * has a valid target date. Private plan notes are intentionally omitted from lock-screen-eligible reminders.
     */
    fun buildReminderEvent(plan: PilgrimagePlan, advanceOffsetDays: Int = 1): PersonalEvent? {
        val date = plan.parsedTargetDate() ?: return null
        return PersonalEvent(
            id = "pilgrimage_${plan.id}",
            title = plan.title,
            category = EventCategory.PERSONAL_POOJA,
            eventDate = date,
            recurrenceType = RecurrenceType.ONE_TIME,
            reminderEnabled = true,
            advanceOffsetDays = advanceOffsetDays.coerceIn(0, 7),
            notes = "${plan.stops.size} temple stops planned",
            enabled = true
        )
    }

    /**
     * Formats an itinerary for sharing. Private plan notes and per-stop notes are excluded
     * by default (`includeNotes = false`) to protect family/personal privacy.
     */
    fun formatShareItinerary(
        plan: PilgrimagePlan,
        language: Language,
        originCityName: String,
        originLat: Double,
        originLon: Double,
        includeNotes: Boolean = false
    ): String {
        val lookup = TempleCatalog.entries.associateBy { it.id }
        val totalKm = GeoDistanceEngine.totalStraightLineKm(plan.stops, lookup, originLat, originLon)
        val totalStr = GeoDistanceEngine.formatDistance(totalKm, language)
        return buildString {
            appendLine(plan.title)
            if (!plan.targetDateIso.isNullOrBlank()) {
                appendLine(if (language == Language.TELUGU) "తేదీ: ${plan.targetDateIso}" else "Target Date: ${plan.targetDateIso}")
            }
            appendLine(
                if (language == Language.TELUGU) {
                    "ప్రారంభ నగరం: $originCityName • మొత్తం సరళ రేఖ దూరం: $totalStr"
                } else {
                    "Start City: $originCityName • Straight-line total: $totalStr"
                }
            )
            if (includeNotes && plan.notes.isNotBlank()) {
                appendLine(if (language == Language.TELUGU) "గమనిక: ${plan.notes}" else "Notes: ${plan.notes}")
            }
            appendLine()
            plan.stops.forEachIndexed { idx, stop ->
                val temple = lookup[stop.templeId] ?: return@forEachIndexed
                val mark = if (stop.isVisited) "[x]" else "[ ]"
                appendLine("${idx + 1}. $mark ${temple.name(language)} — ${temple.locationLine(language)}")
                if (includeNotes && stop.note.isNotBlank()) {
                    appendLine("   • ${stop.note}")
                }
            }
            appendLine()
            appendLine(
                if (language == Language.TELUGU) {
                    "గమనిక: దూరాలు మరియు క్రమం గ్రీడీ సరళ రేఖ (Haversine) సూచనలు మాత్రమే; రోడ్డు మార్గ దూరాలు భిన్నంగా ఉండవచ్చు."
                } else {
                    "Note: Distances and ordering use a greedy straight-line (Haversine) heuristic, not an optimal road route."
                }
            )
        }
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_pilgrimage_prefs"
        const val SCHEMA_VERSION = 1

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_PLANS_JSON = "pilgrimage_plans_json"
        private const val KEY_ACTIVE_PLAN_ID = "active_pilgrimage_plan_id"

        /** Strictly validates an ISO-8601 calendar date (`YYYY-MM-DD`). Rejects values like `"2027-02-30"` or `"abc"`. */
        fun validateOptionalDateIso(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) return null
            return runCatching {
                val parsed = LocalDate.parse(trimmed)
                // Guard against silent clamping edge cases by asserting exact round-trip string.
                parsed.toString().takeIf { it == trimmed }
            }.getOrNull()
        }
    }
}
