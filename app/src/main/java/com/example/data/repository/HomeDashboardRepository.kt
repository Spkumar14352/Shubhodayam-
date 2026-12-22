package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.phase4c.HomeDashboardConfig
import com.example.data.phase4c.HomeSectionId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only persistence for Phase 4C Customizable Home Dashboard layout.
 * Automatically appends newly introduced section IDs and strips duplicates/invalid IDs.
 */
class HomeDashboardRepository(
    context: Context? = null,
    private val prefs: SharedPreferences? = context?.applicationContext?.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<HomeDashboardConfig> = _config.asStateFlow()

    @Synchronized
    private fun loadConfig(): HomeDashboardConfig {
        val p = prefs ?: return HomeDashboardConfig.default()
        return runCatching {
            val orderRaw = p.getString(KEY_ORDER, null)
            val ordered = if (orderRaw.isNullOrBlank()) {
                HomeSectionId.entries.toList()
            } else {
                orderRaw.split(",").mapNotNull { name ->
                    runCatching { HomeSectionId.valueOf(name.trim()) }.getOrNull()
                }
            }
            val hiddenRaw = p.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
            val hidden = hiddenRaw.mapNotNull { name ->
                runCatching { HomeSectionId.valueOf(name.trim()) }.getOrNull()
            }.toSet()
            HomeDashboardConfig(orderedSections = ordered, hiddenSections = hidden).normalized()
        }.getOrDefault(HomeDashboardConfig.default())
    }

    private fun persist(cfg: HomeDashboardConfig) {
        val normalized = cfg.normalized()
        prefs?.edit {
            putInt(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
            putString(KEY_ORDER, normalized.orderedSections.joinToString(",") { it.name })
            putStringSet(KEY_HIDDEN, normalized.hiddenSections.map { it.name }.toSet())
        }
        _config.value = normalized
    }

    @Synchronized
    fun moveUp(id: HomeSectionId) = persist(_config.value.moveUp(id))

    @Synchronized
    fun moveDown(id: HomeSectionId) = persist(_config.value.moveDown(id))

    @Synchronized
    fun toggleVisibility(id: HomeSectionId) = persist(_config.value.toggleVisibility(id))

    @Synchronized
    fun resetToDefault() = persist(HomeDashboardConfig.default())

    companion object {
        const val PREFS_NAME = "shubhodaya_dashboard_prefs"
        const val SCHEMA_VERSION = 1

        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_ORDER = "home_section_order"
        private const val KEY_HIDDEN = "home_hidden_sections"
    }
}
