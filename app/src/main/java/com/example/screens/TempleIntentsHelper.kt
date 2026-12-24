package com.example.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.example.data.model.Language
import com.example.data.temple.GeoDistanceEngine
import com.example.data.temple.TempleEntry

object TempleIntentsHelper {
    fun openMapPin(context: Context, temple: TempleEntry, language: Language, onError: (String) -> Unit) {
        val geoUri = GeoDistanceEngine.buildGeoUri(temple)
        val webUrl = GeoDistanceEngine.buildMapPinWebUrl(temple)
        if (geoUri == null || webUrl == null) {
            onError(
                if (language == Language.TELUGU) "ఈ ఆలయానికి సరైన మ్యాప్ స్థానం అందుబాటులో లేదు."
                else "Valid map coordinates are unavailable for this temple."
            )
            return
        }
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri.toUri())
        try {
            context.startActivity(geoIntent)
        } catch (_: ActivityNotFoundException) {
            openExternalUrl(context, webUrl, language, onError)
        }
    }

    fun openDirections(context: Context, temple: TempleEntry, language: Language, onError: (String) -> Unit) {
        val webUrl = GeoDistanceEngine.buildDirectionsWebUrl(temple)
        if (webUrl == null) {
            onError(
                if (language == Language.TELUGU) "ఈ ఆలయానికి సరైన మార్గ నిర్దేశాలు అందుబాటులో లేవు."
                else "Valid coordinates are unavailable for directions to this temple."
            )
            return
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, webUrl.toUri()).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(mapsIntent)
        } catch (_: ActivityNotFoundException) {
            openExternalUrl(context, webUrl, language, onError)
        }
    }

    fun openOfficialSource(context: Context, url: String, language: Language, onError: (String) -> Unit) {
        if (!GeoDistanceEngine.isValidHttpsUrl(url)) {
            onError(if (language == Language.TELUGU) "అధికారిక లింక్ అందుబాటులో లేదు." else "Official link is unavailable.")
            return
        }
        openExternalUrl(context, url.trim(), language, onError)
    }

    private fun openExternalUrl(context: Context, url: String, language: Language, onError: (String) -> Unit) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onError(
                if (language == Language.TELUGU) "ఈ లింక్ తెరవడానికి యాప్ కనుగొనబడలేదు."
                else "No app found to open this link."
            )
        }
    }

    fun shareText(context: Context, text: String, chooserTitle: String, language: Language, onError: (String) -> Unit) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        } catch (_: ActivityNotFoundException) {
            onError(
                if (language == Language.TELUGU) "భాగస్వామ్యం చేయడానికి యాప్ అందుబాటులో లేదు."
                else "No app available to share."
            )
        }
    }
}
