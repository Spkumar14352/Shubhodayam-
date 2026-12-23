package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.temple.TempleCatalog
import com.example.data.temple.TempleUserState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.time.LocalDate

/**
 * Local-only persistence for temple favorites, visited records, and personal visit notes.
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
        return TempleUserState(
            schemaVersion = SCHEMA_VERSION,
            favoriteIds = favorites,
            visitedDatesByTempleId = visited,
            notesByTempleId = notes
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

    private fun persistMap(key: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(key, obj.toString())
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
            current[templeId] = dateIso.ifBlank { LocalDate.now().toString() }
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
    fun clearAllLocalData() {
        prefs?.edit { clear() }
        _state.value = TempleUserState(schemaVersion = SCHEMA_VERSION)
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_temple_prefs"
        const val SCHEMA_VERSION = 1
        const val MAX_NOTE_LENGTH = 500

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_FAVORITES = "favorite_temple_ids"
        private const val KEY_VISITED_JSON = "visited_temples_json"
        private const val KEY_NOTES_JSON = "temple_notes_json"
    }
}
