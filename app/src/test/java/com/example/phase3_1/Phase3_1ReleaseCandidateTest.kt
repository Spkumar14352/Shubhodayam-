package com.example.phase3_1

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.data.festivals.FestivalCalendar
import com.example.data.model.CityData
import com.example.data.model.Language
import com.example.data.model.PanchangProvider
import com.example.data.repository.ProxyAuthHeaders
import com.example.data.repository.SessionCipher
import com.example.services.AiReportFeature
import com.example.services.AiReportReason
import com.example.services.AiReportResult
import com.example.services.AiReportService
import com.example.services.AiReportStatus
import com.example.services.AiReportSyncWorker
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3_1ReleaseCandidateTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AiReportService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private class FakeCipher(
        var failEncrypt: Boolean = false,
        var failDecrypt: Boolean = false
    ) : SessionCipher {
        override fun encrypt(plaintext: String): String? {
            if (failEncrypt) return null
            val b64 = Base64.encodeToString(plaintext.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            return "encv1:$b64"
        }

        override fun decrypt(ciphertext: String): String? {
            if (failDecrypt || !ciphertext.startsWith("encv1:")) return null
            return runCatching {
                val raw = Base64.decode(ciphertext.removePrefix("encv1:"), Base64.NO_WRAP)
                String(raw, StandardCharsets.UTF_8)
            }.getOrNull()
        }
    }

    @Test
    fun encryptedReportQueueMigratesLegacyPlaintextAndRecoversFromCorruption() = runTest {
        val prefs = context.getSharedPreferences(AiReportService.PREFS_NAME, Context.MODE_PRIVATE)
        val cipher = FakeCipher()
        val now = 1_766_000_000_000L

        // Seed legacy plaintext entry from Phase 3
        val legacyArray = JSONArray().put(
            JSONObject()
                .put("feature", "pandit")
                .put("reason", "inaccurate")
                .put("excerpt", "Sensitive legacy excerpt")
                .put("note", "Private note")
                .put("language", "en")
                .put("sourceKind", "ai")
                .put("createdAtMs", now)
        )
        prefs.edit().putString(AiReportService.KEY_LEGACY_QUEUE, legacyArray.toString()).commit()

        val service = AiReportService(
            prefs = prefs,
            proxyUrlProvider = { "" },
            authHeadersProvider = { null },
            cipher = cipher,
            clockMs = { now }
        )

        val migrated = service.getQueuedReports()
        assertEquals(1, migrated.size)
        assertEquals("Sensitive legacy excerpt", migrated.first().excerpt)
        assertEquals(AiReportStatus.PENDING, migrated.first().status)
        assertTrue(migrated.first().idempotencyKey.isNotBlank())

        // Plaintext legacy key must be wiped; encrypted blob must not contain plaintext
        assertNull(prefs.getString(AiReportService.KEY_LEGACY_QUEUE, null))
        val encBlob = prefs.getString(AiReportService.KEY_QUEUE_ENC, null)
        assertNotNull(encBlob)
        assertFalse(encBlob!!.contains("Sensitive legacy excerpt"))
        assertFalse(encBlob.contains("Private note"))

        // Simulated corruption / invalidated Keystore key wipes safely
        cipher.failDecrypt = true
        assertTrue(service.getQueuedReports().isEmpty())
        assertNull(prefs.getString(AiReportService.KEY_QUEUE_ENC, null))
    }

    @Test
    fun encryptionFailureReturnsFailedWithoutStoringPlaintext() = runTest {
        val prefs = context.getSharedPreferences(AiReportService.PREFS_NAME, Context.MODE_PRIVATE)
        val service = AiReportService(
            prefs = prefs,
            proxyUrlProvider = { "" },
            authHeadersProvider = { null },
            cipher = FakeCipher(failEncrypt = true)
        )

        val result = service.submitReport(
            AiReportFeature.GREETING,
            AiReportReason.OTHER,
            "Do not leak me",
            "Secret note",
            Language.ENGLISH,
            isOfflineFallback = false
        )
        assertTrue(result is AiReportResult.Failed)
        assertNull(prefs.getString(AiReportService.KEY_LEGACY_QUEUE, null))
        assertNull(prefs.getString(AiReportService.KEY_QUEUE_ENC, null))
    }

    @Test
    fun retrySyncPreservesIdempotencyKeyScrubsOnAcceptAndHandlesPermanentFailure() = runTest {
        val prefs = context.getSharedPreferences(AiReportService.PREFS_NAME, Context.MODE_PRIVATE)
        val cipher = FakeCipher()
        var now = 1_766_000_000_000L
        var responseCode = 503
        var responseBody = """{"error":"unavailable"}"""
        var enqueueCalls = 0
        val capturedIds = mutableListOf<String>()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                val bodyJson = JSONObject(buf.readUtf8())
                capturedIds.add(bodyJson.optString("clientReportId"))
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(responseCode)
                    .message("status")
                    .body(responseBody.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val service = AiReportService(
            prefs = prefs,
            client = client,
            proxyUrlProvider = { "https://vdumcpaxmdgjzmfxeplu.supabase.co/functions/v1/ai-proxy" },
            authHeadersProvider = { ProxyAuthHeaders("jwt.token", "anon-key") },
            cipher = cipher,
            clockMs = { now },
            onPendingEnqueued = { enqueueCalls++ }
        )

        // 1. Transient 503 queues report as PENDING and triggers WorkManager schedule
        val first = service.submitReport(
            AiReportFeature.PANDIT,
            AiReportReason.MISLEADING,
            "Questionable text",
            "User note",
            Language.ENGLISH,
            isOfflineFallback = false
        )
        assertTrue(first is AiReportResult.QueuedLocally)
        val idKey = (first as AiReportResult.QueuedLocally).idempotencyKey
        assertEquals(1, enqueueCalls)
        assertEquals(1, service.getPendingReports().size)

        // 2. Retry on 200 deduplicated sends identical idempotencyKey and scrubs excerpt/note
        responseCode = 200
        responseBody = """{"ok":true,"reportId":"rep-777","deduplicated":true}"""
        now += 60_000L
        val outcome = service.flushPendingReports()
        assertEquals(1, outcome.submitted)
        assertEquals(0, outcome.remainingPending)
        assertEquals(listOf(idKey, idKey), capturedIds)

        val stored = service.getQueuedReports().first { it.idempotencyKey == idKey }
        assertEquals(AiReportStatus.SUBMITTED, stored.status)
        assertEquals("rep-777", stored.serverReportId)
        assertEquals("", stored.excerpt)
        assertEquals("", stored.note)

        // 3. Permanent HTTP 400 validation error transitions directly to FAILED (not retried)
        responseCode = 400
        responseBody = """{"error":"bad payload"}"""
        val badRes = service.submitReport(
            AiReportFeature.BABY_NAMES,
            AiReportReason.INAPPROPRIATE,
            "Bad report",
            "",
            Language.TELUGU,
            isOfflineFallback = false
        )
        assertTrue(badRes is AiReportResult.Failed)
        assertEquals(400, (badRes as AiReportResult.Failed).httpCode)
        assertEquals(0, service.getPendingReports().size)
        assertEquals(1, service.getQueuedReports().count { it.status == AiReportStatus.FAILED })

        // 4. Retention pruning removes SUBMITTED after 7 days
        now += AiReportService.SUBMITTED_RETENTION_MS + 10_000L
        val afterRetention = service.getQueuedReports()
        assertFalse(afterRetention.any { it.idempotencyKey == idKey })
    }

    @Test
    fun syncWorkerSucceedsWhenQueueEmpty() = runTest {
        val worker = TestListenableWorkerBuilder<AiReportSyncWorker>(context).build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun panchangamAndMajor2027FestivalsResolveDeterministically() {
        val city = CityData.defaultCity
        val festivals2027 = FestivalCalendar.forYear(context, 2027, city.latitude, city.longitude)
        assertTrue("Expected populated 2027 festival list", festivals2027.size >= 10)
        assertTrue(festivals2027.all { f ->
            runCatching { LocalDate.parse(f.dateString).year == 2027 }.getOrDefault(false)
        })

        // Verify representative dates compute cleanly with zero nulls/blanks
        val namesLower = festivals2027.joinToString(" ") { "${it.nameEn} ${it.nameTe}".lowercase() }
        assertTrue("Expected Ugadi in 2027", namesLower.contains("ugadi") || namesLower.contains("ఉగాది"))
        assertTrue("Expected Sankranti in 2027", namesLower.contains("sankranti") || namesLower.contains("సంక్రాంతి"))

        val sampleDate = PanchangProvider.getPanchangForDate(LocalDate.of(2027, 4, 7), city)
        assertTrue(sampleDate.tithiEn.isNotBlank())
        assertTrue(sampleDate.nakshatramEn.isNotBlank())
        assertTrue(sampleDate.sunrise.isNotBlank() && sampleDate.sunset.isNotBlank())
    }
}
