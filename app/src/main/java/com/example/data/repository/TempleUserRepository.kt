package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleUserState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Local-only persistence for temple favorites, visited records, personal visit notes,
 * and bounded recently viewed history.
 * Excluded automatically from Android cloud backup via the strict allowlist in backup_rules.xml.
 */
class TempleUserRepository(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<TempleUserState> = _state.asStateFlow()

    @Synchronized
    private fun loadState(): TempleUserState {
        val p = prefs ?: return TempleUserState()
        val validIds = TempleCatalog.validIds()
        val favorites = p.getStringSet(KEY_FAVORITES, emptySet())
            ?.filter { it in validIds }
            ?.toSet()
            .orEmpty()
        val visited = parseStringMap(p.getString(KEY_VISITED_JSON, null), validIds)
        val notes = parseStringMap(p.getString(KEY_NOTES_JSON, null), validIds)
        val recent = parseIdList(p.getString(KEY_RECENTLY_VIEWED_JSON, null), validIds)
        return TempleUserState(
            schemaVersion = SCHEMA_VERSION,
            favoriteIds = favorites,
            visitedDatesByTempleId = visited,
            notesByTempleId = notes,
            recentlyViewedIds = recent
        )
    }

    private fun parseStringMap(raw: String?, validIds: Set<String>): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k in validIds) {
                        val v = obj.optString(k).trim()
                        if (v.isNotEmpty()) put(k, v)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseIdList(raw: String?, validIds: Set<String>): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val seen = mutableSetOf<String>()
            buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id in validIds && seen.add(id)) {
                        add(id)
                        if (size >= MAX_RECENT_HISTORY) break
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistMap(key: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(key, obj.toString())
        }
    }

    private fun persistIdList(key: String, ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(key, arr.toString())
        }
    }

    @Synchronized
    fun toggleFavorite(templeId: String): Boolean {
        if (templeId !in TempleCatalog.validIds()) return false
        val current = _state.value.favoriteIds
        val updated = if (templeId in current) current - templeId else current + templeId
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putStringSet(KEY_FAVORITES, updated)
        }
        _state.value = _state.value.copy(favoriteIds = updated)
        return templeId in updated
    }

    @Synchronized
    fun toggleVisited(templeId: String, dateIso: String = LocalDate.now().toString()): Boolean {
        if (templeId !in TempleCatalog.validIds()) return false
        val current = _state.value.visitedDatesByTempleId.toMutableMap()
        val nowVisited = if (templeId in current) {
            current.remove(templeId)
            false
        } else {
            val safeDate = runCatching { LocalDate.parse(dateIso.trim()).toString() }
                .getOrElse { LocalDate.now().toString() }
            current[templeId] = safeDate
            true
        }
        persistMap(KEY_VISITED_JSON, current)
        _state.value = _state.value.copy(visitedDatesByTempleId = current)
        return nowVisited
    }

    @Synchronized
    fun saveNote(templeId: String, note: String): Boolean {
        if (templeId !in TempleCatalog.validIds()) return false
        val cleaned = note.trim().take(MAX_NOTE_LENGTH)
        val current = _state.value.notesByTempleId.toMutableMap()
        if (cleaned.isEmpty()) current.remove(templeId) else current[templeId] = cleaned
        persistMap(KEY_NOTES_JSON, current)
        _state.value = _state.value.copy(notesByTempleId = current)
        return true
    }

    @Synchronized
    fun recordTempleViewed(templeId: String): Boolean {
        if (templeId !in TempleCatalog.validIds()) return false
        val updated = (listOf(templeId) + _state.value.recentlyViewedIds.filterNot { it == templeId })
            .take(MAX_RECENT_HISTORY)
        persistIdList(KEY_RECENTLY_VIEWED_JSON, updated)
        _state.value = _state.value.copy(recentlyViewedIds = updated)
        return true
    }

    @Synchronized
    fun clearTempleHistory() {
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            remove(KEY_RECENTLY_VIEWED_JSON)
        }
        _state.value = _state.value.copy(recentlyViewedIds = emptyList())
    }

    @Synchronized
    fun clearAllLocalData() {
        prefs?.edit { clear() }
        _state.value = TempleUserState(schemaVersion = SCHEMA_VERSION)
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_temple_prefs"
        const val SCHEMA_VERSION = 2
        const val MAX_NOTE_LENGTH = 500
        const val MAX_RECENT_HISTORY = 20

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_FAVORITES = "favorite_temple_ids"
        private const val KEY_VISITED_JSON = "visited_temples_json"
        private const val KEY_NOTES_JSON = "temple_notes_json"
        private const val KEY_RECENTLY_VIEWED_JSON = "recently_viewed_temple_ids_json"
    }
}
