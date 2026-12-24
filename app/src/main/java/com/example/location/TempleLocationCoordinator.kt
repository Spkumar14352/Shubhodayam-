package com.example.location

import com.example.data.model.City
import com.example.data.model.CityData
import com.example.data.temple.GeoDistanceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory state holder for Temple Discovery & Pilgrimage Planner origin.
 *
 * Strictly separates device GPS origin from the persisted Panchangam city.
 * Device coordinates are NEVER written to disk, logs, Gemini, Supabase, or AdMob.
 */
data class TempleLocationUiState(
    val origin: TempleDiscoveryOrigin = TempleDiscoveryOrigin.ManualCity(CityData.defaultCity),
    val isFetching: Boolean = false,
    val lastError: LocationFailureReason? = null,
    val activeRequestMode: LocationRequestMode = LocationRequestMode.APPROXIMATE
)

class TempleLocationCoordinator(
    private val locationProvider: LocationProvider,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val maxAgeMs: Long = DeviceLocationFix.DEFAULT_MAX_AGE_MS
) {
    private val _state = MutableStateFlow(TempleLocationUiState())
    val state: StateFlow<TempleLocationUiState> = _state.asStateFlow()

    fun initializeFromPreferences(templeOriginCityId: String?, panchangCity: City) {
        val initialCity = templeOriginCityId?.let(CityData::getById) ?: panchangCity
        _state.update { current ->
            if (current.origin is TempleDiscoveryOrigin.DeviceLocation) {
                current
            } else {
                current.copy(
                    origin = TempleDiscoveryOrigin.ManualCity(initialCity),
                    lastError = null
                )
            }
        }
    }

    /**
     * Called when the user changes the Panchangam city.
     * Only mirrors into Temple Discovery when no explicit manual temple override or GPS fix is active.
     */
    fun onPanchangCityChanged(city: City, hasExplicitTempleCityOverride: Boolean) {
        if (hasExplicitTempleCityOverride) return
        _state.update { current ->
            if (current.origin is TempleDiscoveryOrigin.DeviceLocation) {
                current
            } else {
                current.copy(origin = TempleDiscoveryOrigin.ManualCity(city), lastError = null)
            }
        }
    }

    fun selectManualCity(city: City) {
        _state.update {
            it.copy(
                origin = TempleDiscoveryOrigin.ManualCity(city),
                isFetching = false,
                lastError = null
            )
        }
    }

    fun clearToCity(fallbackCity: City) {
        _state.update {
            it.copy(
                origin = TempleDiscoveryOrigin.ManualCity(fallbackCity),
                isFetching = false,
                lastError = null
            )
        }
    }

    fun onPermissionDenied(permanentlyDenied: Boolean) {
        val reason = if (permanentlyDenied) {
            LocationFailureReason.PERMANENTLY_DENIED
        } else {
            LocationFailureReason.PERMISSION_DENIED
        }
        _state.update { current ->
            current.copy(
                isFetching = false,
                lastError = reason
            )
        }
    }

    fun markCancelled() {
        _state.update {
            it.copy(
                isFetching = false,
                lastError = LocationFailureReason.CANCELLED
            )
        }
    }

    suspend fun fetchDeviceLocation(
        mode: LocationRequestMode = LocationRequestMode.APPROXIMATE,
        timeoutMs: Long = LocationProvider.DEFAULT_TIMEOUT_MS
    ): LocationFetchResult {
        if (!locationProvider.hasCoarsePermission() && !locationProvider.hasFinePermission()) {
            val result = LocationFetchResult.Failure(LocationFailureReason.PERMISSION_DENIED)
            _state.update { it.copy(isFetching = false, lastError = result.reason) }
            return result
        }
        if (!locationProvider.isLocationEnabled()) {
            val result = LocationFetchResult.Failure(LocationFailureReason.SERVICES_DISABLED)
            _state.update { it.copy(isFetching = false, lastError = result.reason) }
            return result
        }

        _state.update {
            it.copy(
                isFetching = true,
                lastError = null,
                activeRequestMode = mode
            )
        }

        return try {
            val raw = locationProvider.getCurrentLocation(mode = mode, timeoutMs = timeoutMs)
            when (raw) {
                is LocationFetchResult.Success -> {
                    val fix = raw.fix
                    if (!fix.isValid()) {
                        val fail = LocationFetchResult.Failure(LocationFailureReason.INVALID_COORDINATES)
                        _state.update { it.copy(isFetching = false, lastError = fail.reason) }
                        fail
                    } else if (!GeoDistanceEngine.isOriginFresh(fix.timestampMs, clockMs(), maxAgeMs)) {
                        val fail = LocationFetchResult.Failure(LocationFailureReason.STALE_LOCATION)
                        _state.update { it.copy(isFetching = false, lastError = fail.reason) }
                        fail
                    } else {
                        val nearestCity = CityData.findNearestCity(fix.latitude, fix.longitude)
                        _state.update {
                            it.copy(
                                origin = TempleDiscoveryOrigin.DeviceLocation(fix = fix, nearestCity = nearestCity),
                                isFetching = false,
                                lastError = null,
                                activeRequestMode = mode
                            )
                        }
                        raw
                    }
                }
                is LocationFetchResult.Failure -> {
                    _state.update { it.copy(isFetching = false, lastError = raw.reason) }
                    raw
                }
            }
        } catch (_: CancellationException) {
            _state.update { it.copy(isFetching = false, lastError = LocationFailureReason.CANCELLED) }
            LocationFetchResult.Failure(LocationFailureReason.CANCELLED)
        }
    }
}
