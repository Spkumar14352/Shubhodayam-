package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Foreground-only Android location provider backed by the platform [LocationManager] and
 * [LocationManagerCompat.getCurrentLocation]. Works offline and on devices without Google Play
 * Services. Never requests background location, never logs coordinates, and never persists fixes.
 */
class AndroidLocationProvider(
    private val context: Context,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
    private val maxAgeMs: Long = DeviceLocationFix.DEFAULT_MAX_AGE_MS
) : LocationProvider {

    private val appContext = context.applicationContext

    private fun locationManager(): LocationManager? =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    override fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun isLocationEnabled(): Boolean {
        val manager = locationManager() ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(manager) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(
        mode: LocationRequestMode,
        timeoutMs: Long
    ): LocationFetchResult {
        val fineGranted = hasFinePermission()
        val coarseGranted = hasCoarsePermission()
        if (!fineGranted && !coarseGranted) {
            return LocationFetchResult.Failure(LocationFailureReason.PERMISSION_DENIED)
        }

        val manager = locationManager()
            ?: return LocationFetchResult.Failure(LocationFailureReason.PROVIDER_UNAVAILABLE)

        if (!isLocationEnabled()) {
            return LocationFetchResult.Failure(LocationFailureReason.SERVICES_DISABLED)
        }

        val effectiveAccuracy = if (mode == LocationRequestMode.PRECISE && fineGranted) {
            LocationAccuracyLevel.PRECISE
        } else {
            LocationAccuracyLevel.APPROXIMATE
        }

        val providerName = chooseBestProvider(manager, effectiveAccuracy)
            ?: return LocationFetchResult.Failure(LocationFailureReason.PROVIDER_UNAVAILABLE)

        return try {
            val location = withTimeoutOrNull(timeoutMs.coerceAtLeast(1_000L)) {
                requestSingleFix(manager, providerName)
            }
            if (location == null) {
                // Fall back to a fresh cached last-known location if available; reject stale fixes.
                val cached = getFreshLastKnown(manager, effectiveAccuracy)
                if (cached != null) {
                    LocationFetchResult.Success(cached)
                } else {
                    LocationFetchResult.Failure(LocationFailureReason.TIMEOUT)
                }
            } else {
                toValidatedFix(location, effectiveAccuracy)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            LocationFetchResult.Failure(LocationFailureReason.PERMISSION_DENIED)
        } catch (_: IllegalArgumentException) {
            LocationFetchResult.Failure(LocationFailureReason.PROVIDER_UNAVAILABLE)
        } catch (_: Exception) {
            LocationFetchResult.Failure(LocationFailureReason.UNKNOWN)
        }
    }

    private fun chooseBestProvider(
        manager: LocationManager,
        accuracy: LocationAccuracyLevel
    ): String? {
        val candidates = if (accuracy == LocationAccuracyLevel.PRECISE) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        }
        return candidates.firstOrNull { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(
        manager: LocationManager,
        providerName: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancellationSignal = CancellationSignal()
        cont.invokeOnCancellation { cancellationSignal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(
                manager,
                providerName,
                cancellationSignal,
                ContextCompat.getMainExecutor(appContext)
            ) { location ->
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        } catch (_: SecurityException) {
            if (cont.isActive) cont.resume(null)
        } catch (_: IllegalArgumentException) {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    private fun getFreshLastKnown(
        manager: LocationManager,
        accuracy: LocationAccuracyLevel
    ): DeviceLocationFix? {
        val providers = if (accuracy == LocationAccuracyLevel.PRECISE) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        }
        val now = nowMsProvider()
        return providers.mapNotNull { p ->
            runCatching { manager.getLastKnownLocation(p) }.getOrNull()
        }.mapNotNull { loc ->
            val result = toValidatedFix(loc, accuracy, now)
            (result as? LocationFetchResult.Success)?.fix
        }.maxByOrNull { it.timestampMs }
    }

    private fun toValidatedFix(
        location: Location,
        accuracy: LocationAccuracyLevel,
        nowMs: Long = nowMsProvider()
    ): LocationFetchResult {
        val acc = if (location.hasAccuracy()) location.accuracy else null
        val fix = DeviceLocationFix(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = acc,
            timestampMs = if (location.time > 0L) location.time else nowMs,
            accuracyLevel = accuracy,
            providerName = location.provider ?: "android_location"
        )
        if (!fix.isValid()) {
            return LocationFetchResult.Failure(LocationFailureReason.INVALID_COORDINATES)
        }
        if (!fix.isFresh(nowMs, maxAgeMs)) {
            return LocationFetchResult.Failure(LocationFailureReason.STALE_LOCATION)
        }
        return LocationFetchResult.Success(fix)
    }
}
