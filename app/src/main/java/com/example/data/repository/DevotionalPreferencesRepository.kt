package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DevotionalUserState(
    val favoriteIds: Set<String> = emptySet(),
    val recentIds: List<String> = emptyList(),
    val recentAudioIds: List<String> = emptyList(),
    val textSizeSp: Float = DEFAULT_TEXT_SIZE_SP,
    val readingMode: Boolean = false
) {
    companion object {
        const val MIN_TEXT_SIZE_SP = 14f
        const val MAX_TEXT_SIZE_SP = 28f
        const val DEFAULT_TEXT_SIZE_SP = 18f
    }
}

/**
 * Local offline-first persistence for devotional favorites, recently viewed entries,
 * recently played audio, accessible text scale, and distraction-free reading mode.
 */
class DevotionalPreferencesRepository(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<DevotionalUserState> = _state.asStateFlow()

    private fun loadState(): DevotionalUserState {
        val p = prefs ?: return DevotionalUserState()
        val favorites = p.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
        val recent = p.getString(KEY_RECENT, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_RECENT)
        val recentAudio = p.getString(KEY_RECENT_AUDIO, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_RECENT)
        val textSize = p.getFloat(KEY_TEXT_SIZE, DevotionalUserState.DEFAULT_TEXT_SIZE_SP)
            .coerceIn(DevotionalUserState.MIN_TEXT_SIZE_SP, DevotionalUserState.MAX_TEXT_SIZE_SP)
        val readingMode = p.getBoolean(KEY_READING_MODE, false)

        return DevotionalUserState(
            favoriteIds = favorites,
            recentIds = recent,
            recentAudioIds = recentAudio,
            textSizeSp = textSize,
            readingMode = readingMode
        )
    }

    fun toggleFavorite(entryId: String) {
        if (entryId.isBlank()) return
        val current = _state.value.favoriteIds
        val updated = if (current.contains(entryId)) current - entryId else current + entryId
        prefs?.edit()?.putStringSet(KEY_FAVORITES, updated)?.apply()
        _state.value = _state.value.copy(favoriteIds = updated)
    }

    fun recordViewed(entryId: String) {
        if (entryId.isBlank()) return
        val updated = (listOf(entryId) + _state.value.recentIds.filterNot { it == entryId })
            .take(MAX_RECENT)
        prefs?.edit()?.putString(KEY_RECENT, updated.joinToString(","))?.apply()
        _state.value = _state.value.copy(recentIds = updated)
    }

    fun recordAudioPlayed(trackId: String) {
        if (trackId.isBlank()) return
        val updated = (listOf(trackId) + _state.value.recentAudioIds.filterNot { it == trackId })
            .take(MAX_RECENT)
        prefs?.edit()?.putString(KEY_RECENT_AUDIO, updated.joinToString(","))?.apply()
        _state.value = _state.value.copy(recentAudioIds = updated)
    }

    fun setTextSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(
            DevotionalUserState.MIN_TEXT_SIZE_SP,
            DevotionalUserState.MAX_TEXT_SIZE_SP
        )
        prefs?.edit()?.putFloat(KEY_TEXT_SIZE, clamped)?.apply()
        _state.value = _state.value.copy(textSizeSp = clamped)
    }

    fun setReadingMode(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_READING_MODE, enabled)?.apply()
        _state.value = _state.value.copy(readingMode = enabled)
    }

    companion object {
        const val PREFS_NAME = "shubhodaya_devotional_prefs"
        private const val KEY_FAVORITES = "favorite_entry_ids"
        private const val KEY_RECENT = "recent_entry_ids"
        private const val KEY_RECENT_AUDIO = "recent_audio_ids"
        private const val KEY_TEXT_SIZE = "reader_text_size_sp"
        private const val KEY_READING_MODE = "reader_reading_mode"
        const val MAX_RECENT = 15
    }
}
