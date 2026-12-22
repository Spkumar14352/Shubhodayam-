package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.pooja.GuidedPoojaSession
import com.example.data.pooja.PoojaCatalog
import com.example.data.pooja.SamagriItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Opt-in local reminder preferences for Phase 4B.
 * All toggles default to false so notifications are strictly user-initiated.
 */
data class Phase4BReminderPreferences(
    val dailyPrayerReminderEnabled: Boolean = false,
    val dailyPrayerTime: String = "07:00",
    val festivalPrepReminderEnabled: Boolean = false,
    val festivalDayReminderEnabled: Boolean = false,
    val observanceReminderEnabled: Boolean = false
)

data class PoojaCompanionState(
    val schemaVersion: Int = PoojaCompanionRepository.SCHEMA_VERSION,
    val catalogVersion: String = PoojaCatalog.CATALOG_VERSION,
    val favoritePoojaIds: Set<String> = emptySet(),
    val recentPoojaIds: List<String> = emptyList(),
    val favoriteFestivalIds: Set<String> = emptySet(),
    val checkedSamagriByKey: Map<String, Set<String>> = emptyMap(),
    val customSamagriByKey: Map<String, List<SamagriItem>> = emptyMap(),
    val activeSession: GuidedPoojaSession? = null,
    val readerTextSizeSp: Float = DEFAULT_TEXT_SIZE_SP,
    val readingMode: Boolean = false,
    val reminders: Phase4BReminderPreferences = Phase4BReminderPreferences()
) {
    fun checkedFor(key: String): Set<String> = checkedSamagriByKey[key].orEmpty()
    fun customFor(key: String): List<SamagriItem> = customSamagriByKey[key].orEmpty()

    companion object {
        const val MIN_TEXT_SIZE_SP = 14f
        const val MAX_TEXT_SIZE_SP = 28f
        const val DEFAULT_TEXT_SIZE_SP = 18f
    }
}

/**
 * Local-only SharedPreferences repository for Phase 4B Pooja Vidhanam, Samagri checklists,
 * Guided Pooja sessions, Festival favorites, and opt-in spiritual reminder settings.
 * Handles missing/corrupted JSON and stale content IDs safely without crashing.
 */
class PoojaCompanionRepository(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<PoojaCompanionState> = _state.asStateFlow()

    private fun loadState(): PoojaCompanionState {
        val p = prefs ?: return PoojaCompanionState()
        return try {
            val validPoojaIds = PoojaCatalog.entries.map { it.id }.toSet()
            val favPoojas = p.getStringSet(KEY_FAV_POOJAS, emptySet())
                ?.filter { it in validPoojaIds }?.toSet().orEmpty()
            val recentPoojas = p.getString(KEY_RECENT_POOJAS, "").orEmpty()
                .split(",").map { it.trim() }
                .filter { it.isNotEmpty() && it in validPoojaIds }
                .distinct()
                .take(MAX_RECENT)
            val favFests = p.getStringSet(KEY_FAV_FESTIVALS, emptySet())
                ?.filter { it.isNotBlank() }?.toSet().orEmpty()

            val checkedMap = parseCheckedMap(p.getString(KEY_CHECKED_SAMAGRI, null))
            val customMap = parseCustomMap(p.getString(KEY_CUSTOM_SAMAGRI, null))
            val session = parseSession(p.getString(KEY_ACTIVE_SESSION, null), validPoojaIds)

            val textSize = p.getFloat(KEY_TEXT_SIZE, PoojaCompanionState.DEFAULT_TEXT_SIZE_SP)
                .coerceIn(PoojaCompanionState.MIN_TEXT_SIZE_SP, PoojaCompanionState.MAX_TEXT_SIZE_SP)
            val readingMode = p.getBoolean(KEY_READING_MODE, false)

            val reminders = Phase4BReminderPreferences(
                dailyPrayerReminderEnabled = p.getBoolean(KEY_REM_DAILY_PRAYER, false),
                dailyPrayerTime = p.getString(KEY_REM_DAILY_TIME, "07:00") ?: "07:00",
                festivalPrepReminderEnabled = p.getBoolean(KEY_REM_FEST_PREP, false),
                festivalDayReminderEnabled = p.getBoolean(KEY_REM_FEST_DAY, false),
                observanceReminderEnabled = p.getBoolean(KEY_REM_OBSERVANCE, false)
            )

            PoojaCompanionState(
                schemaVersion = p.getInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION),
                catalogVersion = p.getString(KEY_CATALOG_VERSION, PoojaCatalog.CATALOG_VERSION) ?: PoojaCatalog.CATALOG_VERSION,
                favoritePoojaIds = favPoojas,
                recentPoojaIds = recentPoojas,
                favoriteFestivalIds = favFests,
                checkedSamagriByKey = checkedMap,
                customSamagriByKey = customMap,
                activeSession = session,
                readerTextSizeSp = textSize,
                readingMode = readingMode,
                reminders = reminders
            )
        } catch (_: Exception) {
            PoojaCompanionState()
        }
    }

    private fun parseCheckedMap(raw: String?): Map<String, Set<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val arr = obj.optJSONArray(key) ?: return@forEach
                    val set = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }.toSet()
                    put(key, set)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseCustomMap(raw: String?): Map<String, List<SamagriItem>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val arr = obj.optJSONArray(key) ?: return@forEach
                    val items = (0 until arr.length()).mapNotNull { idx ->
                        val item = arr.optJSONObject(idx) ?: return@mapNotNull null
                        val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
                        val nameEn = item.optString("nameEn").takeIf(String::isNotBlank) ?: return@mapNotNull null
                        val nameTe = item.optString("nameTe").ifBlank { nameEn }
                        SamagriItem(
                            id = id,
                            nameTe = nameTe,
                            nameEn = nameEn,
                            isRequired = item.optBoolean("isRequired", true),
                            isCustom = true
                        )
                    }
                    put(key, items)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseSession(raw: String?, validPoojaIds: Set<String>): GuidedPoojaSession? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val poojaId = obj.optString("poojaId").takeIf { it in validPoojaIds } ?: return null
            val entry = PoojaCatalog.getById(poojaId) ?: return null
            val maxStepIndex = (entry.steps.size - 1).coerceAtLeast(0)
            val stepIdx = obj.optInt("currentStepIndex", 0).coerceIn(0, maxStepIndex)
            val completedArr = obj.optJSONArray("completedStepNumbers")
            val completed = (0 until (completedArr?.length() ?: 0))
                .mapNotNull { completedArr?.optInt(it) }
                .filter { it in 1..entry.steps.size }
                .toSet()
            GuidedPoojaSession(
                poojaId = poojaId,
                currentStepIndex = stepIdx,
                completedStepNumbers = completed,
                updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
                keepScreenAwake = obj.optBoolean("keepScreenAwake", false)
            )
        }.getOrNull()
    }

    private fun persistCheckedMap(map: Map<String, Set<String>>) {
        val obj = JSONObject()
        map.forEach { (k, set) -> obj.put(k, JSONArray(set.toList())) }
        prefs?.edit()?.putString(KEY_CHECKED_SAMAGRI, obj.toString())?.putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)?.apply()
    }

    private fun persistCustomMap(map: Map<String, List<SamagriItem>>) {
        val obj = JSONObject()
        map.forEach { (k, list) ->
            val arr = JSONArray()
            list.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("nameTe", item.nameTe)
                        .put("nameEn", item.nameEn)
                        .put("isRequired", item.isRequired)
                )
            }
            obj.put(k, arr)
        }
        prefs?.edit()?.putString(KEY_CUSTOM_SAMAGRI, obj.toString())?.putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)?.apply()
    }

    private fun persistSession(session: GuidedPoojaSession?) {
        val edit = prefs?.edit()?.putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION) ?: return
        if (session == null) {
            edit.remove(KEY_ACTIVE_SESSION).apply()
            return
        }
        val obj = JSONObject()
            .put("poojaId", session.poojaId)
            .put("currentStepIndex", session.currentStepIndex)
            .put("completedStepNumbers", JSONArray(session.completedStepNumbers.toList()))
            .put("updatedAtMs", session.updatedAtMs)
            .put("keepScreenAwake", session.keepScreenAwake)
        edit.putString(KEY_ACTIVE_SESSION, obj.toString()).apply()
    }

    fun togglePoojaFavorite(poojaId: String) {
        if (PoojaCatalog.getById(poojaId) == null) return
        val current = _state.value.favoritePoojaIds
        val updated = if (poojaId in current) current - poojaId else current + poojaId
        prefs?.edit()?.putStringSet(KEY_FAV_POOJAS, updated)?.putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)?.apply()
        _state.value = _state.value.copy(favoritePoojaIds = updated)
    }

    fun recordPoojaViewed(poojaId: String) {
        if (PoojaCatalog.getById(poojaId) == null) return
        val updated = (listOf(poojaId) + _state.value.recentPoojaIds.filterNot { it == poojaId }).take(MAX_RECENT)
        prefs?.edit()?.putString(KEY_RECENT_POOJAS, updated.joinToString(","))?.apply()
        _state.value = _state.value.copy(recentPoojaIds = updated)
    }

    fun toggleFestivalFavorite(baseId: String) {
        if (baseId.isBlank()) return
        val current = _state.value.favoriteFestivalIds
        val updated = if (baseId in current) current - baseId else current + baseId
        prefs?.edit()?.putStringSet(KEY_FAV_FESTIVALS, updated)?.apply()
        _state.value = _state.value.copy(favoriteFestivalIds = updated)
    }

    fun toggleSamagriItem(checklistKey: String, itemId: String) {
        val currentSet = _state.value.checkedFor(checklistKey)
        val updatedSet = if (itemId in currentSet) currentSet - itemId else currentSet + itemId
        val updatedMap = _state.value.checkedSamagriByKey + (checklistKey to updatedSet)
        persistCheckedMap(updatedMap)
        _state.value = _state.value.copy(checkedSamagriByKey = updatedMap)
    }

    fun setAllSamagriChecked(checklistKey: String, itemIds: List<String>, checked: Boolean) {
        val updatedSet = if (checked) itemIds.toSet() else emptySet()
        val updatedMap = _state.value.checkedSamagriByKey + (checklistKey to updatedSet)
        persistCheckedMap(updatedMap)
        _state.value = _state.value.copy(checkedSamagriByKey = updatedMap)
    }

    fun addCustomSamagri(checklistKey: String, rawName: String, builtInItems: List<SamagriItem>, isRequired: Boolean = false): Boolean {
        val clean = rawName.trim()
        if (clean.isEmpty()) return false
        val normalized = clean.lowercase()
        val existingCustom = _state.value.customFor(checklistKey)
        val duplicateInBuiltIn = builtInItems.any {
            it.nameEn.trim().lowercase() == normalized || it.nameTe.trim().lowercase() == normalized
        }
        val duplicateInCustom = existingCustom.any {
            it.nameEn.trim().lowercase() == normalized || it.nameTe.trim().lowercase() == normalized
        }
        if (duplicateInBuiltIn || duplicateInCustom) return false

        val id = "custom_${normalized.replace(Regex("[^a-z0-9\\u0C00-\\u0C7F]+"), "_")}_${System.currentTimeMillis()}"
        val newItem = SamagriItem(id = id, nameTe = clean, nameEn = clean, isRequired = isRequired, isCustom = true)
        val updatedMap = _state.value.customSamagriByKey + (checklistKey to (existingCustom + newItem))
        persistCustomMap(updatedMap)
        _state.value = _state.value.copy(customSamagriByKey = updatedMap)
        return true
    }

    fun removeCustomSamagri(checklistKey: String, itemId: String) {
        val updatedCustom = _state.value.customFor(checklistKey).filterNot { it.id == itemId }
        val updatedCustomMap = _state.value.customSamagriByKey + (checklistKey to updatedCustom)
        val updatedCheckedSet = _state.value.checkedFor(checklistKey) - itemId
        val updatedCheckedMap = _state.value.checkedSamagriByKey + (checklistKey to updatedCheckedSet)
        persistCustomMap(updatedCustomMap)
        persistCheckedMap(updatedCheckedMap)
        _state.value = _state.value.copy(
            customSamagriByKey = updatedCustomMap,
            checkedSamagriByKey = updatedCheckedMap
        )
    }

    fun resetChecklist(checklistKey: String) {
        val updatedCheckedMap = _state.value.checkedSamagriByKey - checklistKey
        persistCheckedMap(updatedCheckedMap)
        _state.value = _state.value.copy(checkedSamagriByKey = updatedCheckedMap)
    }

    fun startOrUpdateSession(poojaId: String, stepIndex: Int, completedSteps: Set<Int>, keepScreenAwake: Boolean) {
        val entry = PoojaCatalog.getById(poojaId) ?: return
        val clampedIdx = stepIndex.coerceIn(0, (entry.steps.size - 1).coerceAtLeast(0))
        val session = GuidedPoojaSession(
            poojaId = poojaId,
            currentStepIndex = clampedIdx,
            completedStepNumbers = completedSteps.filter { it in 1..entry.steps.size }.toSet(),
            updatedAtMs = System.currentTimeMillis(),
            keepScreenAwake = keepScreenAwake
        )
        persistSession(session)
        _state.value = _state.value.copy(activeSession = session)
    }

    fun clearSession() {
        persistSession(null)
        _state.value = _state.value.copy(activeSession = null)
    }

    fun setTextSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(PoojaCompanionState.MIN_TEXT_SIZE_SP, PoojaCompanionState.MAX_TEXT_SIZE_SP)
        prefs?.edit()?.putFloat(KEY_TEXT_SIZE, clamped)?.apply()
        _state.value = _state.value.copy(readerTextSizeSp = clamped)
    }

    fun setReadingMode(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_READING_MODE, enabled)?.apply()
        _state.value = _state.value.copy(readingMode = enabled)
    }

    fun updateReminders(updated: Phase4BReminderPreferences) {
        prefs?.edit()
            ?.putBoolean(KEY_REM_DAILY_PRAYER, updated.dailyPrayerReminderEnabled)
            ?.putString(KEY_REM_DAILY_TIME, updated.dailyPrayerTime)
            ?.putBoolean(KEY_REM_FEST_PREP, updated.festivalPrepReminderEnabled)
            ?.putBoolean(KEY_REM_FEST_DAY, updated.festivalDayReminderEnabled)
            ?.putBoolean(KEY_REM_OBSERVANCE, updated.observanceReminderEnabled)
            ?.putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            ?.apply()
        _state.value = _state.value.copy(reminders = updated)
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_pooja_companion_prefs"
        const val SCHEMA_VERSION = 1
        const val MAX_RECENT = 15

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_CATALOG_VERSION = "catalog_version"
        private const val KEY_FAV_POOJAS = "fav_pooja_ids"
        private const val KEY_RECENT_POOJAS = "recent_pooja_ids"
        private const val KEY_FAV_FESTIVALS = "fav_festival_ids"
        private const val KEY_CHECKED_SAMAGRI = "checked_samagri_json"
        private const val KEY_CUSTOM_SAMAGRI = "custom_samagri_json"
        private const val KEY_ACTIVE_SESSION = "active_guided_session_json"
        private const val KEY_TEXT_SIZE = "pooja_text_size_sp"
        private const val KEY_READING_MODE = "pooja_reading_mode"
        private const val KEY_REM_DAILY_PRAYER = "rem_daily_prayer"
        private const val KEY_REM_DAILY_TIME = "rem_daily_time"
        private const val KEY_REM_FEST_PREP = "rem_fest_prep"
        private const val KEY_REM_FEST_DAY = "rem_fest_day"
        private const val KEY_REM_OBSERVANCE = "rem_observance"
    }
}
