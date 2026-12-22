package com.example.data.pooja

import com.example.data.devotional.Deity
import com.example.data.devotional.DevotionalCatalog
import com.example.data.devotional.VerificationStatus
import com.example.data.model.Language

enum class PoojaCategory(val id: String, val titleTe: String, val titleEn: String) {
    DAILY_POOJA("daily_pooja", "నిత్య పూజ", "Daily Pooja"),
    DEITY_SPECIFIC("deity_specific", "దైవ విశేష పూజ", "Deity-specific Pooja"),
    FESTIVAL_POOJA("festival_pooja", "పండుగ పూజ", "Festival Pooja"),
    SPECIAL_OCCASION("special_occasion", "విశేష సందర్భ పూజ", "Special Occasion Pooja"),
    HOUSEHOLD_WORSHIP("household_worship", "గృహ సంప్రదాయ ఆరాధన", "Traditional Household Worship");

    fun label(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
}

enum class PoojaGuideCompleteness(val labelTe: String, val labelEn: String) {
    COMPLETE_HOME_GUIDE("సరళ గృహ పూజా విధానం", "Simple Home Guide"),
    INTRODUCTORY_GUIDE("ప్రాథమిక మార్గదర్శిని & సన్నాహక జాబితా", "Introductory Guide & Prep List");

    fun label(language: Language): String = if (language == Language.TELUGU) labelTe else labelEn
}

data class SamagriItem(
    val id: String,
    val nameTe: String,
    val nameEn: String,
    val isRequired: Boolean = true,
    val isCustom: Boolean = false
) {
    fun label(language: Language): String = if (language == Language.TELUGU) nameTe else nameEn
    fun bilingualLabel(): String = if (nameTe == nameEn || nameTe.isBlank()) nameEn else "$nameTe ($nameEn)"
}

data class PoojaStep(
    val stepNumber: Int,
    val titleTe: String,
    val titleEn: String,
    val instructionTe: String,
    val instructionEn: String,
    val linkedDevotionalId: String? = null
) {
    fun title(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
    fun instruction(language: Language): String = if (language == Language.TELUGU) instructionTe else instructionEn
}

data class PoojaEntry(
    val id: String,
    val titleTe: String,
    val titleEn: String,
    val deity: Deity?,
    val category: PoojaCategory,
    val significanceTe: String,
    val significanceEn: String,
    val preparationMinutes: Int,
    val durationLabelTe: String,
    val durationLabelEn: String,
    val materials: List<SamagriItem>,
    val preparationInstructionsTe: String,
    val preparationInstructionsEn: String,
    val steps: List<PoojaStep>,
    val linkedDevotionalIds: List<String> = emptyList(),
    val closingPrayerTe: String,
    val closingPrayerEn: String,
    val regionalVariationsTe: String,
    val regionalVariationsEn: String,
    val sourceAttribution: String,
    val contentRevision: String = "1.0.0",
    val guideCompleteness: PoojaGuideCompleteness = PoojaGuideCompleteness.COMPLETE_HOME_GUIDE,
    val verificationStatus: VerificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
    val verifiedDate: String? = null,
    val keywords: List<String> = emptyList()
) {
    fun title(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
    fun significance(language: Language): String = if (language == Language.TELUGU) significanceTe else significanceEn
    fun durationLabel(language: Language): String = if (language == Language.TELUGU) durationLabelTe else durationLabelEn
    fun preparationInstructions(language: Language): String =
        if (language == Language.TELUGU) preparationInstructionsTe else preparationInstructionsEn
    fun closingPrayer(language: Language): String = if (language == Language.TELUGU) closingPrayerTe else closingPrayerEn
    fun regionalVariations(language: Language): String =
        if (language == Language.TELUGU) regionalVariationsTe else regionalVariationsEn
}

data class GuidedPoojaSession(
    val poojaId: String,
    val currentStepIndex: Int = 0,
    val completedStepNumbers: Set<Int> = emptySet(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val keepScreenAwake: Boolean = false
)

data class VrathamEntry(
    val id: String,
    val titleTe: String,
    val titleEn: String,
    val deityLabelTe: String,
    val deityLabelEn: String,
    val purposeTe: String,
    val purposeEn: String,
    val culturalSignificanceTe: String,
    val culturalSignificanceEn: String,
    val observanceInfoTe: String,
    val observanceInfoEn: String,
    val wellnessNoteTe: String = DEFAULT_WELLNESS_NOTE_TE,
    val wellnessNoteEn: String = DEFAULT_WELLNESS_NOTE_EN,
    val linkedDevotionalIds: List<String> = emptyList(),
    val linkedPoojaId: String? = null,
    val sourceAttribution: String,
    val verificationStatus: VerificationStatus = VerificationStatus.EDITORIAL_SUMMARY,
    val verifiedDate: String? = null
) {
    fun title(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
    fun deityLabel(language: Language): String = if (language == Language.TELUGU) deityLabelTe else deityLabelEn
    fun purpose(language: Language): String = if (language == Language.TELUGU) purposeTe else purposeEn
    fun culturalSignificance(language: Language): String =
        if (language == Language.TELUGU) culturalSignificanceTe else culturalSignificanceEn
    fun observanceInfo(language: Language): String =
        if (language == Language.TELUGU) observanceInfoTe else observanceInfoEn
    fun wellnessNote(language: Language): String =
        if (language == Language.TELUGU) wellnessNoteTe else wellnessNoteEn

    companion object {
        const val DEFAULT_WELLNESS_NOTE_TE =
            "గమనిక: ఇది సాంస్కృతిక మరియు ఆధ్యాత్మిక సమాచారం మాత్రమే, వైద్య సలహా కాదు. పిల్లలు, గర్భిణీలు మరియు ఆరోగ్య సమస్యలు ఉన్నవారు తమ ఆరోగ్యానికి అనుగుణంగా సురక్షితంగా ఆచరించండి."
        const val DEFAULT_WELLNESS_NOTE_EN =
            "Note: This is cultural and spiritual information only, not medical advice. Children, pregnant individuals, and anyone with health conditions should prioritize personal health and hydration."
    }
}

/**
 * Companion metadata enriching festivals already calculated by [com.example.data.festivals.FestivalCalendar].
 * Never stores hardcoded yearly dates to prevent conflicting schedules.
 */
data class FestivalCompanionMeta(
    val baseId: String,
    val titleTe: String,
    val titleEn: String,
    val isRuleBacked: Boolean,
    val regionalVariationsTe: String,
    val regionalVariationsEn: String,
    val preparationChecklist: List<SamagriItem>,
    val linkedPoojaId: String?,
    val linkedDevotionalIds: List<String>,
    val sourceReference: String,
    val unavailableNoteTe: String = "",
    val unavailableNoteEn: String = ""
) {
    fun validateReferences(poojaIds: Set<String>): List<String> {
        val errors = mutableListOf<String>()
        if (baseId.isBlank()) errors.add("Blank festival baseId")
        if (linkedPoojaId != null && linkedPoojaId !in poojaIds) {
            errors.add("Broken linkedPoojaId '$linkedPoojaId' in festival $baseId")
        }
        linkedDevotionalIds.forEach { dId ->
            if (DevotionalCatalog.getById(dId) == null) {
                errors.add("Broken linkedDevotionalId '$dId' in festival $baseId")
            }
        }
        return errors
    }
}
