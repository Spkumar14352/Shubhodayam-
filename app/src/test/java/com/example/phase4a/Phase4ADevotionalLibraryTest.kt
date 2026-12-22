package com.example.phase4a

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.devotional.Deity
import com.example.data.devotional.DevotionalAudioMeta
import com.example.data.devotional.DevotionalCatalog
import com.example.data.devotional.DevotionalCategory
import com.example.data.repository.DevotionalPreferencesRepository
import com.example.data.repository.DevotionalUserState
import com.example.services.AudioPlaybackMode
import com.example.services.AudioTrackItem
import com.example.services.RadioPlayerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4ADevotionalLibraryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(
            DevotionalPreferencesRepository.PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit().clear().commit()
    }

    @Test
    fun catalogPassesIntegrityValidation() {
        val errors = DevotionalCatalog.validateCatalog()
        assertTrue("Expected zero catalog validation errors, got: $errors", errors.isEmpty())
        assertTrue("Expected at least 20 curated entries", DevotionalCatalog.entries.size >= 20)
        assertEquals(
            "All entry IDs must be unique",
            DevotionalCatalog.entries.size,
            DevotionalCatalog.entries.map { it.id }.toSet().size
        )
    }

    @Test
    fun catalogCoversAllEightCategoriesAndAllTenDeities() {
        val presentCategories = DevotionalCatalog.entries.map { it.category }.toSet()
        assertEquals(DevotionalCategory.entries.toSet(), presentCategories)
        assertEquals(8, DevotionalCategory.entries.size)

        val presentDeities = DevotionalCatalog.entries.map { it.deity }.toSet()
        assertEquals(Deity.entries.toSet(), presentDeities)
        assertEquals(10, Deity.entries.size)
    }

    @Test
    fun catalogContainsNoFabricatedOrUnauthorizedAudioUrls() {
        for (entry in DevotionalCatalog.entries) {
            val audio = entry.audioMeta
            if (audio != null) {
                if (!audio.audioUrl.isNullOrBlank()) {
                    assertTrue(
                        "Entry ${entry.id} must use HTTPS",
                        audio.audioUrl.startsWith("https://", ignoreCase = true)
                    )
                    assertTrue(
                        "Entry ${entry.id} must be explicitly authorized",
                        audio.isAuthorized
                    )
                }
            }
            val invalidMeta = DevotionalAudioMeta(audioUrl = "http://example.com/a.mp3", isAuthorized = true)
            assertFalse(invalidMeta.hasPlayableAuthorizedStream())
            val unauthorizedMeta = DevotionalAudioMeta(audioUrl = "https://example.com/a.mp3", isAuthorized = false)
            assertFalse(unauthorizedMeta.hasPlayableAuthorizedStream())
        }
    }

    @Test
    fun catalogHasNoExaggeratedClaimsAndValidRelatedReferences() {
        val disallowedTelugu = listOf("ఖచ్చితంగా ధనవంతులు", "రోగం పూర్తిగా నయం", "100% అద్భుతం")
        for (entry in DevotionalCatalog.entries) {
            disallowedTelugu.forEach { phrase ->
                assertFalse("Disallowed claim '$phrase' in ${entry.id}", entry.meaningTe.contains(phrase))
                assertFalse("Disallowed claim '$phrase' in ${entry.contextTe}", entry.contextTe.contains(phrase))
            }
            val resolved = DevotionalCatalog.relatedEntries(entry)
            assertEquals("All relatedIds must resolve for ${entry.id}", entry.relatedIds.size, resolved.size)
        }
    }

    @Test
    fun dailyEntrySelectionIsDeterministicByDate() {
        val d1 = LocalDate.of(2026, 12, 22)
        val pickA = DevotionalCatalog.dailyEntryFor(d1)
        val pickB = DevotionalCatalog.dailyEntryFor(d1)
        assertEquals("Same date must select same entry", pickA.id, pickB.id)

        val picksAcrossMonth = (0L until DevotionalCatalog.entries.size.toLong())
            .map { DevotionalCatalog.dailyEntryFor(d1.plusDays(it)).id }
            .toSet()
        assertEquals(
            "Consecutive days should cycle cleanly through entire catalog",
            DevotionalCatalog.entries.size,
            picksAcrossMonth.size
        )
    }

    @Test
    fun bilingualSearchAndFiltersWorkAccurately() {
        // English search
        val gayatriEn = DevotionalCatalog.search(query = "Gayatri")
        assertTrue(gayatriEn.any { it.titleEn.contains("Gayatri", ignoreCase = true) })

        // Telugu search
        val shivaTe = DevotionalCatalog.search(query = "శివ")
        assertTrue(shivaTe.isNotEmpty())

        // Category + Deity intersection
        val ganeshSlokas = DevotionalCatalog.search(
            category = DevotionalCategory.SLOKAS,
            deity = Deity.GANESHA
        )
        assertTrue(ganeshSlokas.isNotEmpty())
        assertTrue(ganeshSlokas.all { it.category == DevotionalCategory.SLOKAS && it.deity == Deity.GANESHA })

        // Favorites filter
        val sampleIds = DevotionalCatalog.entries.take(2).map { it.id }.toSet()
        val favResults = DevotionalCatalog.search(favoritesOnly = true, favoriteIds = sampleIds)
        assertEquals(sampleIds, favResults.map { it.id }.toSet())

        // Recent ordering preserved
        val orderedRecent = listOf(
            DevotionalCatalog.entries[2].id,
            DevotionalCatalog.entries[0].id
        )
        val recentResults = DevotionalCatalog.search(recentIds = orderedRecent)
        assertEquals(orderedRecent, recentResults.map { it.id })
    }

    @Test
    fun devotionalPreferencesRepositoryPersistsStateAndClampsBounds() {
        val repo = DevotionalPreferencesRepository(context)
        val firstId = DevotionalCatalog.entries.first().id
        val secondId = DevotionalCatalog.entries[1].id

        // Favorites toggle
        repo.toggleFavorite(firstId)
        assertTrue(repo.state.value.favoriteIds.contains(firstId))
        repo.toggleFavorite(firstId)
        assertFalse(repo.state.value.favoriteIds.contains(firstId))
        repo.toggleFavorite(secondId)

        // Recently viewed deduplication + MRU + cap at MAX_RECENT
        for (i in 1..20) {
            repo.recordViewed("entry_$i")
        }
        repo.recordViewed("entry_5")
        assertEquals(DevotionalPreferencesRepository.MAX_RECENT, repo.state.value.recentIds.size)
        assertEquals("entry_5", repo.state.value.recentIds.first())
        assertEquals(1, repo.state.value.recentIds.count { it == "entry_5" })

        // Recent audio history
        repo.recordAudioPlayed("track_1")
        repo.recordAudioPlayed("track_2")
        repo.recordAudioPlayed("track_1")
        assertEquals(listOf("track_1", "track_2"), repo.state.value.recentAudioIds)

        // Text size bounds
        repo.setTextSizeSp(10f)
        assertEquals(DevotionalUserState.MIN_TEXT_SIZE_SP, repo.state.value.textSizeSp)
        repo.setTextSizeSp(40f)
        assertEquals(DevotionalUserState.MAX_TEXT_SIZE_SP, repo.state.value.textSizeSp)
        repo.setTextSizeSp(22f)
        assertEquals(22f, repo.state.value.textSizeSp)

        // Reading mode
        repo.setReadingMode(true)
        assertTrue(repo.state.value.readingMode)

        // Reload in new repository instance to confirm SharedPreferences persistence
        val reloaded = DevotionalPreferencesRepository(context)
        assertTrue(reloaded.state.value.favoriteIds.contains(secondId))
        assertEquals("entry_5", reloaded.state.value.recentIds.first())
        assertEquals(listOf("track_1", "track_2"), reloaded.state.value.recentAudioIds)
        assertEquals(22f, reloaded.state.value.textSizeSp)
        assertTrue(reloaded.state.value.readingMode)
    }

    @Test
    fun audioTrackValidationAndQueueNavigationWork() {
        val insecure = AudioTrackItem(
            id = "t0",
            titleTe = "టెస్ట్",
            titleEn = "Test",
            streamUrl = "http://cdn.example.com/audio.mp3",
            isAuthorized = true
        )
        assertFalse(insecure.isValidPlayable())

        val unauthorized = AudioTrackItem(
            id = "t0b",
            titleTe = "టెస్ట్",
            titleEn = "Test",
            streamUrl = "https://cdn.example.com/audio.mp3",
            isAuthorized = false
        )
        assertFalse(unauthorized.isValidPlayable())

        val track1 = AudioTrackItem(
            id = "t1",
            titleTe = "ఒకటి",
            titleEn = "One",
            streamUrl = "https://cdn.example.com/1.mp3",
            isAuthorized = true
        )
        val track2 = AudioTrackItem(
            id = "t2",
            titleTe = "రెండు",
            titleEn = "Two",
            streamUrl = "https://cdn.example.com/2.mp3",
            isAuthorized = true
        )
        assertTrue(track1.isValidPlayable())

        val stateStart = RadioPlayerState(
            currentTrack = track1,
            audioMode = AudioPlaybackMode.DEVOTIONAL,
            isPlaying = true,
            queue = listOf(track1, track2),
            queueIndex = 0
        )
        assertTrue(stateStart.hasActiveMedia)
        assertTrue(stateStart.hasNextTrack)
        assertFalse(stateStart.hasPreviousTrack)

        val stateEnd = stateStart.copy(currentTrack = track2, queueIndex = 1)
        assertFalse(stateEnd.hasNextTrack)
        assertTrue(stateEnd.hasPreviousTrack)
        assertNotNull(stateEnd.currentTrack)
    }

    @Test
    fun unicodeNfcSearchStripsZeroWidthCharactersAndHandlesNormalization() {
        val rawQueryWithZeroWidth = "గణ\u200Bపతి\u200C"
        val normalized = DevotionalCatalog.normalizeForSearch(rawQueryWithZeroWidth)
        assertFalse(normalized.contains('\u200B'))
        assertFalse(normalized.contains('\u200C'))
        assertEquals("గణపతి", normalized)

        val matches = DevotionalCatalog.search(query = "  Gayatri\u200B  ")
        assertTrue(matches.any { it.titleEn.contains("Gayatri", ignoreCase = true) })
    }

    @Test
    fun catalogEntriesUseEvidenceBasedAttributionAndTextType() {
        for (entry in DevotionalCatalog.entries) {
            assertNotNull("textType must be set for ${entry.id}", entry.textType)
            assertNotNull("verificationStatus must be set for ${entry.id}", entry.verificationStatus)
            assertTrue("sourceAttribution must be populated for ${entry.id}", entry.sourceAttribution.isNotBlank())
        }
        assertEquals("1.1.0", DevotionalCatalog.CATALOG_VERSION)
    }

    @Test
    fun audioMetadataValidationAuthorizedQueueAndSleepTimerHelpersWork() {
        val valid = AudioTrackItem(
            id = "ok",
            titleTe = "ట్రాక్",
            titleEn = "Track",
            streamUrl = "https://cdn.example.com/ok.mp3",
            isAuthorized = true,
            performerOrSource = "Public Domain",
            license = "CC0",
            sourceUrl = "https://cdn.example.com/license"
        )
        assertTrue(valid.validateMetadata().isEmpty())

        val badSource = valid.copy(sourceUrl = "http://insecure.example.com")
        assertTrue(badSource.validateMetadata().isNotEmpty())

        val builtQueue = AudioTrackItem.buildAuthorizedQueue(DevotionalCatalog.entries)
        assertTrue(builtQueue.all { it.isValidPlayable() })

        val now = 1_000_000L
        val withTimer = RadioPlayerState(
            currentTrack = valid,
            audioMode = AudioPlaybackMode.DEVOTIONAL,
            sleepTimerEndMs = now + 90_000L,
            sleepTimerDurationMinutes = 5,
            hasEnded = true
        )
        assertEquals(90_000L, withTimer.sleepTimerRemainingMs(now))
        assertEquals(0L, withTimer.sleepTimerRemainingMs(now + 120_000L))
        assertTrue(withTimer.hasEnded)

        val cleared = withTimer.withoutSleepTimer()
        assertEquals(null, cleared.sleepTimerEndMs)
        assertEquals(null, cleared.sleepTimerDurationMinutes)
        assertEquals(null, cleared.sleepTimerRemainingMs(now))
    }
}

