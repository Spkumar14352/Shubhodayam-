# Content Source Register — Phase 4A & Phase 4B

This register documents content scope, completeness, licensing/attribution posture, and verification status for offline catalogs bundled in Shubhodayam.

## 1. Phase 4A — Devotional Library (`DevotionalCatalog.kt`, v1.1.0)

- **Entries:** `23` curated offline records across `8` categories and `10` deities.
- **License:** Traditional public-domain Sanskrit/Telugu devotional texts and original editorial summaries (`Public Domain (Traditional Text)`).
- **Audio Assets:** Zero third-party audio stream URLs are bundled (`audioMeta.audioUrl == null`, `isAuthorized == false`) until licensed HTTPS recordings are procured.
- **Verification Posture:** Every entry explicitly declares `textType` (`COMPLETE_TEXT`, `EXCERPT`, `ORIGINAL_RETELLING`, or `UNAVAILABLE`), `verificationStatus` (`TRADITIONAL_SOURCE_REVIEWED`, `EDITORIAL_SUMMARY`, or `PENDING_REVIEW`), `sourceAttribution`, and nullable `verifiedDate` (`null` unless supporting review evidence is explicitly recorded).
- **Entry IDs (23):** `sloka_ganesha_shuklambaradharam`, `sloka_ganesha_vakratunda`, `sloka_guru_brahma`, `sloka_saraswati_namastubhyam`, `sloka_lakshmi_namastestu`, `sloka_deepam_shubham`, `sloka_durga_sarvamangala`, `sloka_shiva_kshamapana`, `sloka_asato_ma`, `mantra_shiva_panchakshara`, `mantra_gayatri`, `mantra_maha_mrityunjaya`, `mantra_vishnu_narayana`, `stotram_venkateswara_dhyana`, `stotram_hanuman_buddhirbalam`, `suprabhatam_kausalya`, `ashtottara_ganesha_dwadasa`, `bhajan_ayyappa_saranam`, `bhajan_sai_namasmarana`, `harathi_karpura_gauram`, `story_ganesha_pradakshina`, `story_shabari_devotion`, `story_gurukula_humility`.

## 2. Phase 4B — Pooja Vidhanam (`PoojaCatalog.kt`, v1.0.0)

- **Entries:** `14` household pooja guides across `5` categories (`DAILY`, `DEITY`, `WEEKLY`, `SPECIAL`, `INTRODUCTORY`).
- **Completeness Classification:** Simple daily/household guides provide step-by-step walkthroughs linked to verified `DevotionalCatalog` IDs. Complex rituals (`pooja_ayyappa`, `pooja_satyanarayana`) are transparently labeled as **Introductory Guides** with preparation checklists rather than claiming full priestly manuals.
- **Claims Policy:** Zero medical, financial, fertility, or supernatural guarantees; explicitly notes regional and family custom variations.
- **Entry IDs (14):** `pooja_nitya`, `pooja_ganesh`, `pooja_shiva`, `pooja_vishnu`, `pooja_venkateswara`, `pooja_lakshmi`, `pooja_hanuman`, `pooja_saraswati`, `pooja_durga`, `pooja_sai_baba`, `pooja_tulasi`, `pooja_deepa_aradhana`, `pooja_ayyappa`, `pooja_satyanarayana`.

## 3. Phase 4B — Vratham & Cultural Observances (`VrathamCatalog.kt`, v1.0.0)

- **Entries:** `10` observances (`vratham_ekadashi`, `vratham_pradosham`, `vratham_sankashti`, `vratham_pournami`, `vratham_amavasya`, plus 5 additional traditional entries).
- **Editorial Policy:** Strictly cultural and spiritual information. Every entry carries bilingual non-medical wellness disclaimers (`wellnessNoteTe` / `wellnessNoteEn`) and avoids restrictive fasting prescriptions.

## 4. Phase 4B — Festival Companion (`FestivalCompanionCatalog.kt`)

- **Entries:** `19` companion metadata records enriching the existing `FestivalCalendar` / `data/festivalRules.ts` calculation engine (no competing date engine).
- **Rule-Backed Coverage:** `16/19` festivals are backed directly by `data/festivalRules.ts` rules.
- **Explicitly Flagged Pending Rules (`isRuleBacked = false`):**
  - `guru_purnima` — Covered under generic Ashadha Purnima; user advised to consult Panchangam.
  - `navaratri` — Standalone multi-day rule not yet added; user advised to consult Panchangam.
  - `ratha_saptami` — Standalone rule not yet added; user advised to consult Panchangam.
