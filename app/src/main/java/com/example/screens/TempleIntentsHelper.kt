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
        val geoIntent = Intent(Intent.ACTION_VIEW, GeoDistanceEngine.buildGeoUri(temple).toUri())
        try {
            context.startActivity(geoIntent)
        } catch (_: ActivityNotFoundException) {
            openExternalUrl(context, GeoDistanceEngine.buildMapPinWebUrl(temple), language, onError)
        }
    }

    fun openDirections(context: Context, temple: TempleEntry, language: Language, onError: (String) -> Unit) {
        openExternalUrl(context, GeoDistanceEngine.buildDirectionsWebUrl(temple), language, onError)
    }

    fun openOfficialSource(context: Context, url: String, language: Language, onError: (String) -> Unit) {
        if (!url.startsWith("https://")) {
            onError(if (language == Language.TELUGU) "అధికారిక లింక్ అందుబాటులో లేదు." else "Official link is unavailable.")
            return
        }
        openExternalUrl(context, url, language, onError)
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
