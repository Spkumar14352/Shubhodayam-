package com.example.astrology

import com.example.astrology.birthplace.CoordinatePrecision
import com.example.astrology.birthplace.SelectedBirthplace
import com.example.astrology.birthprofile.BirthProfile
import com.example.astrology.birthprofile.BirthTimeAccuracy
import com.example.astrology.compatibility.AshtakootaCalculator
import com.example.astrology.compatibility.AshtakootaCompletenessStatus
import com.example.astrology.compatibility.CompatibilityFactorStatus
import com.example.astrology.compatibility.CompatibilityRoleMode
import com.example.astrology.compatibility.KootaId
import com.example.astrology.compatibility.PersonCompatibilityInputSummary
import com.example.astrology.compatibility.RegionalFactorId
import com.example.astrology.compatibility.RegionalMatchStatus
import com.example.astrology.compatibility.RegionalMatchingCalculator
import com.example.astrology.dasha.DashaUncertaintyEvaluator
import com.example.astrology.dasha.VimshottariDashaResult
import com.example.astrology.kundali.BoundaryStability
import com.example.astrology.vedic.VedicClassifier
import com.example.data.model.Language
import com.example.data.model.RasiData
import com.example.data.repository.ProxyAuthHeaders
import com.example.services.AiPanditResult
import com.example.services.AiPanditService
import com.example.services.AiReportFeature
import com.example.services.AiReportReason
import com.example.services.AiReportResult
import com.example.services.AiReportService
import com.example.services.AstrologyContextAvailability
import com.example.services.PanditAstrologyContext
import com.example.services.PanditMode
import com.example.services.PanditQuestionCategory
import com.example.services.PanditResponseSource
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5B3PersonalizedPanditTest {

    private val hyderabad = SelectedBirthplace(
        name = "Hyderabad",
        country = "India",
        latitude = 17.385,
        longitude = 78.4867,
        timeZoneId = "Asia/Kolkata",
        precision = CoordinatePrecision.CITY_CENTROID,
        isManual = false,
    )

    private val referenceInstant = Instant.parse("2026-12-28T06:00:00Z")

    private fun makeProfile(
        id: String = "prof-1",
        name: String = "Ravi Sharma",
        date: LocalDate = LocalDate.of(1992, 5, 14),
        time: LocalTime? = LocalTime.of(10, 30),
        accuracy: BirthTimeAccuracy = BirthTimeAccuracy.EXACT,
        uncertaintyMinutes: Int? = null,
    ) = BirthProfile(
        id = id,
        displayName = name,
        birthDate = date,
        birthTime = time,
        birthTimeAccuracy = accuracy,
        uncertaintyMinutes = uncertaintyMinutes,
        birthplace = hyderabad,
        createdAtMs = 1_700_000_000_000L,
        updatedAtMs = 1_700_000_000_000L,
    )

    private fun personSummaryWithStableRashiOnly(
        label: String,
        rashiIndex: Int,
    ) = PersonCompatibilityInputSummary(
        profileId = label,
        displayLabel = label,
        birthDateIso = "1992-05-14",
        timeZoneId = "Asia/Kolkata",
        birthTimeAccuracy = BirthTimeAccuracy.UNKNOWN,
        moonRashi = VedicClassifier.classifyRashi(rashiIndex * 30.0 + 10.0),
        moonNakshatra = null,
        lagnaRashi = null,
        moonStability = BoundaryStability.STABLE,
        nakshatraStability = BoundaryStability.CHANGES,
        lagnaStability = BoundaryStability.UNAVAILABLE,
        candidates = emptyList(),
        moonSiderealLongitudeDeg = rashiIndex * 30.0 + 10.0,
        venusRashi = null,
        marsRashi = null,
        jupiterRashi = null,
        warningsEn = emptyList(),
        warningsTe = emptyList(),
    )

    // ---- 1A. Compatibility partial Rashi-only scoring ----

    @Test
    fun ashtakootaRetainsStableRashiFactorsAndNonDualVashyaWhenNakshatraMissing() {
        // Aries (0) & Taurus (1) are BOTH non-dual Vashya signs.
        val a = personSummaryWithStableRashiOnly("A", 0)
        val b = personSummaryWithStableRashiOnly("B", 1)
        val res = AshtakootaCalculator.evaluate(a, b, CompatibilityRoleMode.PERSON_A_BRIDE_PERSON_B_GROOM)
        val eval = res.primaryEvaluation

        assertEquals(AshtakootaCompletenessStatus.PARTIAL, eval.completenessStatus)
        assertFalse(eval.isComplete)
        assertNull(eval.completeNominalTotal)

        val byId = eval.kootas.associateBy { it.id }
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.VARNA).status)
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.GRAHA_MAITRI).status)
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.BHAKOOT).status)
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.VASHYA).status)
        // Nakshatra-dependent Kootas MUST remain UNAVAILABLE (never 0).
        for (nakId in listOf(KootaId.TARA, KootaId.YONI, KootaId.GANA, KootaId.NADI)) {
            assertEquals(CompatibilityFactorStatus.UNAVAILABLE, byId.getValue(nakId).status)
            assertNull(byId.getValue(nakId).nominalScore)
        }
        assertEquals(1.0 + 2.0 + 5.0 + 7.0, eval.computedMaxPossible, 0.001)
    }

    @Test
    fun ashtakootaWithholdsVashyaForDualSignWhenNakshatraDegreeMissing() {
        // Sagittarius (8) is a dual Vashya sign (splits at 15°).
        val a = personSummaryWithStableRashiOnly("A", 8)
        val b = personSummaryWithStableRashiOnly("B", 1)
        val res = AshtakootaCalculator.evaluate(a, b, CompatibilityRoleMode.PERSON_A_BRIDE_PERSON_B_GROOM)
        val byId = res.primaryEvaluation.kootas.associateBy { it.id }
        assertEquals(AshtakootaCompletenessStatus.PARTIAL, res.primaryEvaluation.completenessStatus)
        assertEquals(CompatibilityFactorStatus.UNAVAILABLE, byId.getValue(KootaId.VASHYA).status)
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.VARNA).status)
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.GRAHA_MAITRI).status)
        assertEquals(CompatibilityFactorStatus.COMPUTED, byId.getValue(KootaId.BHAKOOT).status)
    }

    @Test
    fun regionalMatchingRetainsRashiOnlyFactorsWhenNakshatraMissing() {
        val a = personSummaryWithStableRashiOnly("A", 0)
        val b = personSummaryWithStableRashiOnly("B", 1)
        val reg = RegionalMatchingCalculator.evaluate(a, b, CompatibilityRoleMode.PERSON_A_BRIDE_PERSON_B_GROOM)
        val byId = reg.factors.associateBy { it.id }

        assertTrue(byId.getValue(RegionalFactorId.RASHI).status != RegionalMatchStatus.UNAVAILABLE)
        assertTrue(byId.getValue(RegionalFactorId.RASHI_ADHIPATI).status != RegionalMatchStatus.UNAVAILABLE)
        assertTrue(byId.getValue(RegionalFactorId.VASHYA).status != RegionalMatchStatus.UNAVAILABLE)
        assertEquals(RegionalMatchStatus.UNAVAILABLE, byId.getValue(RegionalFactorId.RAJJU).status)
        assertEquals(RegionalMatchStatus.UNAVAILABLE, byId.getValue(RegionalFactorId.VEDHA).status)
        assertEquals(3, reg.evaluatedCount)
    }

    // ---- 1B. Dasha honest sampled-estimate terminology ----

    @Test
    fun dashaUncertaintyDoesNotClaimProvenContinuousEnvelopeFromSampling() {
        val profile = makeProfile(
            time = LocalTime.of(10, 30),
            accuracy = BirthTimeAccuracy.APPROXIMATE,
            uncertaintyMinutes = 30,
        )
        val res = DashaUncertaintyEvaluator().evaluate(profile, referenceInstant)
        assertTrue(res is VimshottariDashaResult.Computed)
        val computed = res as VimshottariDashaResult.Computed
        assertFalse(computed.uncertainty.areRangesProvenEnvelopes)
        assertTrue(computed.uncertainty.mahadashaRanges.all { !it.isMonotonicEnvelopeProven })
        val joinedEn = computed.uncertainty.warningsEn.joinToString(" ").lowercase()
        assertTrue("Expected honest sampled wording: $joinedEn", joinedEn.contains("sampl"))
    }

    // ---- 2 & 3. Context Builder & Zero-PII Guarantee ----

    @Test
    fun contextBuilderProducesValidSchemaAndExcludesAllPii() {
        val profile = makeProfile(name = "Secret Full Name XYZ", id = "secret-uuid-999")
        val ctx = PanditAstrologyContext.buildFromProfile(profile, referenceInstant)
        val json = ctx.toJsonObject()

        assertEquals(PanditAstrologyContext.SCHEMA_VERSION, json.getString("schemaVersion"))
        assertEquals("2026-12-28", json.getString("referenceDateIso"))
        assertFalse(PanditAstrologyContext.hasForbiddenPiiKeys(json))

        val raw = json.toString()
        assertFalse(raw.contains("Secret Full Name"))
        assertFalse(raw.contains("secret-uuid-999"))
        assertFalse(raw.contains("1992-05-14"))
        assertFalse(raw.contains("10:30"))
        assertFalse(raw.contains("Hyderabad"))
        assertFalse(raw.contains("17.385"))
        assertFalse(raw.contains("78.4867"))
        assertFalse(raw.contains("Asia/Kolkata"))
        assertNotNull(ctx.moonSign)
        assertNotNull(ctx.nakshatra)
        assertTrue(ctx.uncertaintyFlags.contains("PRELIMINARY_LAHIRI"))
    }

    @Test
    fun unknownTimeProfileWithholdsLagnaAndHousesAndReturnsHonestAvailability() {
        val profile = makeProfile(
            time = null,
            accuracy = BirthTimeAccuracy.UNKNOWN,
        )
        val ctx = PanditAstrologyContext.buildFromProfile(profile, referenceInstant)
        assertEquals(AstrologyContextAvailability.UNKNOWN_TIME, ctx.availabilityStatus)
        assertNull(ctx.lagnaSign)
        assertNull(ctx.currentDasha)
        assertTrue(ctx.planets.isEmpty())
        assertTrue(ctx.uncertaintyFlags.contains("UNKNOWN_BIRTH_TIME"))
        assertTrue(ctx.uncertaintyFlags.contains("LAGNA_WITHHELD_UNSTABLE"))
        assertFalse(PanditAstrologyContext.hasForbiddenPiiKeys(ctx.toJsonObject()))
    }

    @Test
    fun consentPreviewDisclosesCalculatedFieldsAndNotSentPii() {
        val profile = makeProfile()
        val ctx = PanditAstrologyContext.buildFromProfile(profile, referenceInstant)
        val previewEn = ctx.toPreviewLines(Language.ENGLISH).joinToString("\n")
        val previewTe = ctx.toPreviewLines(Language.TELUGU).joinToString("\n")
        assertTrue(previewEn.contains("Reference date:"))
        assertTrue(previewEn.contains("NOT sent:"))
        assertFalse(previewEn.contains("Ravi Sharma"))
        assertFalse(previewEn.contains("17.385"))
        assertTrue(previewTe.contains("పంపబడనివి:"))
    }

    // ---- 4. All 12 Question Categories & Bilingual/Roman Telugu ----

    @Test
    fun allTwelveCategoriesHaveEnglishTeluguAndRomanTeluguPrompts() {
        assertEquals(12, PanditQuestionCategory.entries.size)
        PanditQuestionCategory.entries.forEach { cat ->
            assertTrue(cat.labelEn.isNotBlank())
            assertTrue(cat.labelTe.isNotBlank())
            assertTrue(cat.promptEn.isNotBlank())
            assertTrue(cat.promptTe.isNotBlank())
            assertTrue(cat.promptRomanTe.isNotBlank())
            assertTrue(cat.offlineGuidanceEn.isNotBlank())
            assertTrue(cat.offlineGuidanceTe.isNotBlank())
        }
    }

    // ---- 5 & 7. Consent Gating, Offline Personalized Fallback & Transient Retry ----

    @Test
    fun personalizedRequestWithoutConsentNeverCallsNetworkAndReturnsLocalSummary() = runBlocking {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                calls++
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"text":"should not happen"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }).build()
        val service = AiPanditService(
            client = client,
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { ProxyAuthHeaders("jwt-token", "anon") },
            isDebugBuild = false,
        )
        val ctx = PanditAstrologyContext.buildFromProfile(makeProfile(), referenceInstant)
        val result = service.ask(
            question = "Explain my current Dasha",
            language = Language.ENGLISH,
            userRasi = RasiData.allRasis.first(),
            mode = PanditMode.PERSONALIZED_ASTROLOGY,
            category = PanditQuestionCategory.DASHA,
            astrologyContext = ctx,
            consentConfirmed = false,
        )
        assertEquals(0, calls)
        assertTrue(result is AiPanditResult.OfflineFallback)
        val fb = result as AiPanditResult.OfflineFallback
        assertEquals(PanditResponseSource.VERIFIED_OFFLINE_INFO, fb.sourceKind)
        assertEquals("consent_required", fb.errorCode)
        assertTrue(fb.text.contains("locally calculated horoscope"))
    }

    @Test
    fun personalizedRequestWithConsentSendsZeroPiiAndReturnsAiWithHoroscopeBadge() = runBlocking {
        var capturedBody = ""
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val buf = Buffer()
                chain.request().body?.writeTo(buf)
                capturedBody = buf.readUtf8()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"text":"Grounded interpretation","model":"gemini-3.5-flash-lite"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }).build()
        val service = AiPanditService(
            client = client,
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { ProxyAuthHeaders("jwt-token", "anon") },
            isDebugBuild = false,
        )
        val profile = makeProfile(name = "Private User", id = "internal-pid-42")
        val ctx = PanditAstrologyContext.buildFromProfile(profile, referenceInstant)
        val result = service.ask(
            question = "What themes stand out?",
            language = Language.ENGLISH,
            userRasi = RasiData.allRasis.first(),
            mode = PanditMode.PERSONALIZED_ASTROLOGY,
            category = PanditQuestionCategory.HOROSCOPE_EXPLANATION,
            astrologyContext = ctx,
            consentConfirmed = true,
        )
        assertTrue(result is AiPanditResult.Success)
        assertEquals(PanditResponseSource.AI_WITH_HOROSCOPE, (result as AiPanditResult.Success).sourceKind)

        val sentJson = JSONObject(capturedBody)
        assertEquals("PERSONALIZED_ASTROLOGY", sentJson.getString("mode"))
        assertTrue(sentJson.getBoolean("consentConfirmed"))
        assertFalse(PanditAstrologyContext.hasForbiddenPiiKeys(sentJson.getJSONObject("astrologyContext")))
        assertFalse(capturedBody.contains("Private User"))
        assertFalse(capturedBody.contains("internal-pid-42"))
        assertFalse(capturedBody.contains("17.385"))
        assertFalse(capturedBody.contains("1992-05-14"))
    }

    @Test
    fun transientHttp503RetriesExactlyOnceAndRecovers() = runBlocking {
        var attempts = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                attempts++
                if (attempts == 1) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Unavailable")
                        .body("""{"error":"temp"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"text":"Recovered response"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }).build()
        val service = AiPanditService(
            client = client,
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { ProxyAuthHeaders("jwt-token", "anon") },
            isDebugBuild = false,
        )
        val result = service.ask(
            question = "What is Karma Yoga?",
            language = Language.ENGLISH,
            userRasi = RasiData.allRasis.first(),
        )
        assertEquals(2, attempts)
        assertTrue(result is AiPanditResult.Success)
    }

    // ---- 8. Privacy-safe personalized AI reporting ----

    @Test
    fun personalizedReportRedactsExcerptBeforeTransmission() = runBlocking {
        var capturedBody = ""
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val buf = Buffer()
                chain.request().body?.writeTo(buf)
                capturedBody = buf.readUtf8()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(201)
                    .message("Created")
                    .body("""{"ok":true,"reportId":"r-1","deduplicated":false}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }).build()
        val reportService = AiReportService(
            context = null,
            prefs = null,
            client = client,
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { ProxyAuthHeaders("jwt-token", "anon") },
        )
        val res = reportService.submitReport(
            feature = AiReportFeature.PANDIT,
            reason = AiReportReason.INACCURATE,
            excerpt = "Very sensitive personal horoscope reading text",
            note = "Response seemed generic",
            language = Language.ENGLISH,
            isOfflineFallback = false,
            isPersonalized = true,
        )
        assertTrue(res is AiReportResult.Submitted)
        assertFalse(capturedBody.contains("Very sensitive personal horoscope reading text"))
        assertTrue(capturedBody.contains(AiReportService.REDACTED_PERSONALIZED_EXCERPT))
        val payload = JSONObject(capturedBody)
        assertTrue(payload.getBoolean("isPersonalized"))
    }
}
