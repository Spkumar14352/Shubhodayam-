package com.example.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.data.model.Language
import com.example.location.LocationFailureReason
import com.example.location.LocationRequestMode

private fun Context.findActivity(): Activity? {
    var cur: Context? = this
    while (cur is ContextWrapper) {
        if (cur is Activity) return cur
        cur = cur.baseContext
    }
    return null
}

fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun openLocationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

class ForegroundLocationRequester internal constructor(
    val requestWithRationale: (LocationRequestMode) -> Unit
)

/**
 * Provides an explicit user-triggered foreground permission flow.
 * Never requests permissions automatically on composition or app startup.
 * Never requests ACCESS_BACKGROUND_LOCATION.
 */
@Composable
fun rememberForegroundLocationRequester(
    language: Language,
    onRequestLocation: (LocationRequestMode) -> Unit,
    onPermissionDenied: (permanentlyDenied: Boolean) -> Unit,
    onChooseManually: () -> Unit
): ForegroundLocationRequester {
    val context = LocalContext.current
    val isTelugu = language == Language.TELUGU
    var pendingMode by remember { mutableStateOf<LocationRequestMode?>(null) }
    var showRationaleForMode by remember { mutableStateOf<LocationRequestMode?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val targetMode = pendingMode ?: LocationRequestMode.APPROXIMATE
        pendingMode = null
        if (fineGranted || coarseGranted) {
            val effectiveMode = if (fineGranted && targetMode == LocationRequestMode.PRECISE) {
                LocationRequestMode.PRECISE
            } else {
                LocationRequestMode.APPROXIMATE
            }
            onRequestLocation(effectiveMode)
        } else {
            val activity = context.findActivity()
            val canShowCoarse = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_COARSE_LOCATION)
            } ?: true
            val canShowFine = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
            } ?: true
            val permanentlyDenied = !canShowCoarse && !canShowFine
            onPermissionDenied(permanentlyDenied)
        }
    }

    val startFlow: (LocationRequestMode) -> Unit = { mode ->
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (mode == LocationRequestMode.APPROXIMATE && (hasCoarse || hasFine)) {
            onRequestLocation(LocationRequestMode.APPROXIMATE)
        } else if (mode == LocationRequestMode.PRECISE && hasFine) {
            onRequestLocation(LocationRequestMode.PRECISE)
        } else {
            showRationaleForMode = mode
        }
    }

    showRationaleForMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { showRationaleForMode = null },
            title = {
                Text(
                    text = if (isTelugu) "మీ ప్రస్తుత స్థానం ఉపయోగించాలా?" else "Use Your Current Location?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isTelugu) {
                        if (mode == LocationRequestMode.PRECISE) {
                            "సమీప ఆలయాల ఖచ్చితమైన దూరాన్ని చూపడానికి మీ ఫోన్ GPS స్థానాన్ని ఒక్కసారి మాత్రమే ఉపయోగిస్తాం. బ్యాక్‌గ్రౌండ్ ట్రాకింగ్ లేదు. మీ GPS స్థానం సేవ్ చేయబడదు లేదా ఎవరికీ పంపబడదు."
                        } else {
                            "సమీప ఆలయాలను చూపడానికి మీ సుమారు స్థానాన్ని ఒక్కసారి మాత్రమే ఉపయోగిస్తాం. బ్యాక్‌గ్రౌండ్ ట్రాకింగ్ లేదు. మీ స్థానం సేవ్ చేయబడదు లేదా ఎవరికీ పంపబడదు."
                        }
                    } else {
                        if (mode == LocationRequestMode.PRECISE) {
                            "Used once while the app is open to calculate accurate straight-line distances to nearby temples. No background tracking. Your coordinates are never saved or sent to servers."
                        } else {
                            "Used once while the app is open to find nearby temples using your approximate area. No background tracking. Your location is never saved or sent to servers."
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRationaleForMode = null
                        onChooseManually()
                    },
                    modifier = Modifier.testTag("location_rationale_manual_btn")
                ) {
                    Text(if (isTelugu) "నగరాన్ని ఎంచుకోండి" else "Choose Manually")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRationaleForMode = null
                        pendingMode = mode
                        val permissions = if (mode == LocationRequestMode.PRECISE) {
                            arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            )
                        } else {
                            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                        launcher.launch(permissions)
                    },
                    modifier = Modifier.testTag("location_rationale_allow_btn")
                ) {
                    Text(if (isTelugu) "కొనసాగండి" else "Allow")
                }
            }
        )
    }

    return remember(startFlow) { ForegroundLocationRequester(startFlow) }
}

@Composable
fun LocationErrorRecoveryBanner(
    language: Language,
    error: LocationFailureReason,
    onOpenSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onChooseManually: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (error == LocationFailureReason.CANCELLED) return
    val isTelugu = language == Language.TELUGU
    val message = when (error) {
        LocationFailureReason.PERMISSION_DENIED ->
            if (isTelugu) "లోకేషన్ అనుమతి నిరాకరించబడింది. నగరాన్ని మాన్యువల్‌గా ఎంచుకోండి."
            else "Location permission denied. You can choose a city manually."
        LocationFailureReason.PERMANENTLY_DENIED ->
            if (isTelugu) "లోకేషన్ అనుమతి శాశ్వతంగా ఆఫ్ చేయబడింది. సెట్టింగ్స్‌లో ఆన్ చేయండి లేదా నగరాన్ని ఎంచుకోండి."
            else "Location permission is disabled. Open App Settings to enable or choose a city manually."
        LocationFailureReason.SERVICES_DISABLED ->
            if (isTelugu) "డివైస్ లోకేషన్ (GPS) ఆఫ్‌లో ఉంది. దాన్ని ఆన్ చేయండి లేదా నగరాన్ని ఎంచుకోండి."
            else "Device Location (GPS) is turned off. Turn it on or choose a city manually."
        LocationFailureReason.TIMEOUT ->
            if (isTelugu) "GPS స్థానం పొందడానికి సమయం మించిపోయింది. మళ్లీ ప్రయత్నించండి లేదా నగరాన్ని ఎంచుకోండి."
            else "Timed out getting location. Retry or choose a city manually."
        LocationFailureReason.PROVIDER_UNAVAILABLE ->
            if (isTelugu) "ఈ డివైస్‌లో లోకేషన్ ప్రొవైడర్ అందుబాటులో లేదు."
            else "Location provider unavailable on this device. Use manual selection."
        LocationFailureReason.STALE_LOCATION ->
            if (isTelugu) "తాజా స్థానం లభించలేదు. మళ్లీ ప్రయత్నించండి."
            else "No fresh location fix available. Please retry or choose manually."
        else ->
            if (isTelugu) "స్థానం పొందడం సాధ్యం కాలేదు. నగరాన్ని మాన్యువల్‌గా ఎంచుకోండి."
            else "Unable to get current location. Please choose a city manually."
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("location_error_banner")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (error) {
                    LocationFailureReason.PERMANENTLY_DENIED -> {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("location_open_app_settings_btn")
                        ) {
                            Text(if (isTelugu) "యాప్ సెట్టింగ్స్" else "App Settings")
                        }
                    }
                    LocationFailureReason.SERVICES_DISABLED -> {
                        OutlinedButton(
                            onClick = onOpenLocationSettings,
                            modifier = Modifier.testTag("location_open_gps_settings_btn")
                        ) {
                            Text(if (isTelugu) "లోకేషన్ సెట్టింగ్స్" else "Location Settings")
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("location_retry_btn")
                        ) {
                            Text(if (isTelugu) "మళ్లీ ప్రయత్నించు" else "Retry")
                        }
                    }
                }
                TextButton(
                    onClick = onChooseManually,
                    modifier = Modifier.testTag("location_choose_manually_btn")
                ) {
                    Text(if (isTelugu) "నగరాన్ని ఎంచుకోండి" else "Choose Manually")
                }
            }
        }
    }
}
