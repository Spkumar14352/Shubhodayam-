package com.example.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.model.CricketSampleData
import com.example.data.model.Language
import com.example.data.model.LiveCricketMatch
import com.example.data.repository.CricketRepository
import com.example.data.repository.CricketResult
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class IndiaCricketAlertType {
    MATCH_DAY,
    PRE_MATCH_30M,
    MATCH_START,
    MATCH_RESULT,
    POSTPONED,
    CANCELLED
}

enum class MatchFeedCondition {
    UPCOMING,
    LIVE,
    RESULT,
    POSTPONED,
    CANCELLED
}

data class IndiaCricketAlertCandidate(
    val match: LiveCricketMatch,
    val type: IndiaCricketAlertType,
    val isWomen: Boolean,
    val opponent: String,
    val startInstant: Instant?,
    val titleEn: String,
    val bodyEn: String,
    val titleTe: String,
    val bodyTe: String
) {
    fun eventKey(): String = ReminderScheduleCoordinator.cricketAlertEventKey(match.id, type.name)
    fun titleFor(language: Language): String = if (language == Language.TELUGU) titleTe else titleEn
    fun bodyFor(language: Language): String = if (language == Language.TELUGU) bodyTe else bodyEn
}

/**
 * Pure policy engine guaranteeing that India cricket notifications are sent ONLY for
 * verified, fresh, senior Men's & Women's India national international matches — never for
 * sample/demo/stale data, franchise/domestic teams, or fabricated start times.
 */
object IndiaCricketAlertPolicy {
    const val MAX_MATCH_DAY_CACHE_AGE_MS = 6L * 60L * 60L * 1000L
    const val MAX_LIVE_CACHE_AGE_MS = 45L * 60L * 1000L
    const val PRE_MATCH_LEAD_MINUTES = 30L
    private const val PRE_MATCH_EARLIEST_MIN = 45L
    private const val PRE_MATCH_LATEST_MIN = 5L

    private val SAMPLE_IDS: Set<String> = CricketSampleData.sampleMatches.map { it.id.lowercase(Locale.ROOT) }.toSet()
    private val FAKE_ID_PREFIXES = listOf("sample_", "demo_", "test_", "mock_", "fake_", "debug_")
    private val EXCLUDED_TEAM_TOKENS = listOf(
        "india a", "india b", "india c", "india d", "ind-a", "ind-b", "ind a", "ind b",
        "u19", "u-19", "u23", "u-23", "under 19", "under-19", "under 23", "under-23",
        "legends", "champions", "masters", "capitals", "maharajas", "emerging",
        "indians", "indian ", "railways", "services", "board president", "rest of india",
        " xi", " xi ", "select", "green", "blue", "red", "white", "royal"
    )
    private val ALLOWED_TEAM_EXACT = setOf(
        "india", "india women", "india w", "india men", "ind", "ind-w", "ind w", "ind-m"
    )
    private val EXCLUDED_COMPETITION_TOKENS = listOf(
        "ipl", "wpl", "indian t20 league", "ranji", "syed mushtaq", "vijay hazare",
        "duleep", "irani", "tnpl", "kpl", "maharaja trophy", "deodhar", "women's premier league",
        "indian premier league"
    )
    private val ALLOWED_MATCH_TYPES = setOf("test", "odi", "t20", "t20i", "wt20", "wt20i", "wodi", "wtest")
    private val START_TIME_DISPLAY_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun isSampleOrFabricated(match: LiveCricketMatch): Boolean {
        val id = match.id.trim().lowercase(Locale.ROOT)
        if (id.isEmpty() || id in SAMPLE_IDS) return true
        if (FAKE_ID_PREFIXES.any { id.startsWith(it) }) return true
        if (match.name.isBlank() || match.teams.size < 2) return true
        if (match.teams.any { it.isBlank() }) return true
        return false
    }

    fun isStaleCache(fetchTimeEpochMs: Long, nowEpochMs: Long, maxAgeMs: Long): Boolean {
        if (fetchTimeEpochMs <= 0L) return true
        val age = nowEpochMs - fetchTimeEpochMs
        return age > maxAgeMs || age < -10L * 60L * 1000L
    }

    fun isIndiaNationalTeam(teamName: String, shortName: String = ""): Boolean {
        val normName = teamName.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        val normShort = shortName.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        if (normName.isBlank() && normShort.isBlank()) return false

        val combined = "$normName $normShort"
        if (EXCLUDED_TEAM_TOKENS.any { combined.contains(it) }) return false

        return normName in ALLOWED_TEAM_EXACT || normShort in ALLOWED_TEAM_EXACT
    }

    fun isWomenMatch(match: LiveCricketMatch): Boolean {
        val matchType = match.matchType.trim().lowercase(Locale.ROOT)
        if (matchType.startsWith("w")) return true
        val haystack = buildString {
            append(match.name).append(' ')
            append(match.tournament).append(' ')
            append(match.teams.joinToString(" ")).append(' ')
            append(match.teamInfo.joinToString(" ") { "${it.name} ${it.shortname}" })
        }.lowercase(Locale.ROOT)
        return haystack.contains("women") ||
            Regex("\\bind[-\\s]?w\\b").containsMatchIn(haystack) ||
            Regex("\\bwt20i?\\b|\\bwodi\\b|\\bwtest\\b").containsMatchIn(haystack)
    }

    fun isVerifiedIndiaInternationalMatch(match: LiveCricketMatch): Boolean {
        if (isSampleOrFabricated(match)) return false

        val meta = "${match.name} ${match.tournament}".lowercase(Locale.ROOT)
        if (EXCLUDED_COMPETITION_TOKENS.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(meta) }) {
            return false
        }

        val matchType = match.matchType.trim().lowercase(Locale.ROOT)
        if (matchType.isNotEmpty() && matchType !in ALLOWED_MATCH_TYPES) {
            return false
        }

        val teamsMatch = match.teams.any { teamName ->
            val short = match.teamInfo.firstOrNull {
                it.name.equals(teamName, ignoreCase = true)
            }?.shortname.orEmpty()
            isIndiaNationalTeam(teamName, short)
        }
        val infoMatch = match.teamInfo.any { isIndiaNationalTeam(it.name, it.shortname) }
        return teamsMatch || infoMatch
    }

    fun detectCondition(match: LiveCricketMatch): MatchFeedCondition {
        val status = match.status.trim().lowercase(Locale.ROOT)
        if (status.contains("postponed") || status.contains("rescheduled")) {
            return MatchFeedCondition.POSTPONED
        }
        if (status.contains("cancelled") || status.contains("canceled") ||
            status.contains("abandoned") || status.contains("called off") ||
            status.contains("no result")
        ) {
            return MatchFeedCondition.CANCELLED
        }
        if (match.matchEnded) return MatchFeedCondition.RESULT
        if (match.matchStarted) return MatchFeedCondition.LIVE
        return MatchFeedCondition.UPCOMING
    }

    /**
     * Parses `dateTimeGMT` strictly without fabricating missing times.
     */
    fun parseMatchStartInstant(match: LiveCricketMatch): Instant? {
        val raw = match.dateTimeGMT.trim()
        if (raw.isEmpty()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(raw).toInstant(ZoneOffset.UTC) }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US))
                    .toInstant(ZoneOffset.UTC)
            }.getOrNull()
    }

    fun opponentName(match: LiveCricketMatch): String {
        val nonIndia = match.teams.firstOrNull { teamName ->
            val short = match.teamInfo.firstOrNull {
                it.name.equals(teamName, ignoreCase = true)
            }?.shortname.orEmpty()
            !isIndiaNationalTeam(teamName, short)
        }
        return nonIndia?.trim().takeUnless { it.isNullOrBlank() } ?: match.name.trim()
    }

    fun isMatchOnLocalDate(match: LiveCricketMatch, localDate: LocalDate, zone: ZoneId): Boolean {
        val startInstant = parseMatchStartInstant(match)
        if (startInstant != null) {
            return startInstant.atZone(zone).toLocalDate() == localDate
        }
        val dateStr = match.date.trim()
        if (dateStr.isNotEmpty()) {
            return runCatching { LocalDate.parse(dateStr.take(10)) == localDate }.getOrDefault(false)
        }
        return false
    }

    fun evaluateAlerts(
        matches: List<LiveCricketMatch>,
        fetchTimeEpochMs: Long,
        now: ZonedDateTime,
        prefs: UserPreferences,
        isAlreadyDelivered: (eventKey: String) -> Boolean,
        wasAnyPreAlertSentForMatch: (matchId: String) -> Boolean
    ): List<IndiaCricketAlertCandidate> {
        if (!prefs.notificationsEnabled) return emptyList()
        val anyCricketEnabled = prefs.cricketMatchDayEnabled ||
            prefs.cricketPreMatchEnabled ||
            prefs.cricketMatchStartEnabled ||
            prefs.cricketMatchResultEnabled
        if (!anyCricketEnabled) return emptyList()

        val nowMs = now.toInstant().toEpochMilli()
        val staleForMatchDay = isStaleCache(fetchTimeEpochMs, nowMs, MAX_MATCH_DAY_CACHE_AGE_MS)
        val staleForLive = isStaleCache(fetchTimeEpochMs, nowMs, MAX_LIVE_CACHE_AGE_MS)
        if (staleForMatchDay) return emptyList()

        val localToday = now.toLocalDate()
        val nowInstant = now.toInstant()
        val candidates = mutableListOf<IndiaCricketAlertCandidate>()

        for (match in matches) {
            if (!isVerifiedIndiaInternationalMatch(match)) continue

            val condition = detectCondition(match)
            val isWomen = isWomenMatch(match)
            val opponent = opponentName(match)
            val startInstant = parseMatchStartInstant(match)
            val isToday = isMatchOnLocalDate(match, localToday, now.zone)

            when (condition) {
                MatchFeedCondition.POSTPONED, MatchFeedCondition.CANCELLED -> {
                    val alertType = if (condition == MatchFeedCondition.POSTPONED) {
                        IndiaCricketAlertType.POSTPONED
                    } else {
                        IndiaCricketAlertType.CANCELLED
                    }
                    val key = ReminderScheduleCoordinator.cricketAlertEventKey(match.id, alertType.name)
                    if (!isAlreadyDelivered(key) && (isToday || wasAnyPreAlertSentForMatch(match.id))) {
                        candidates.add(buildCandidate(match, alertType, isWomen, opponent, startInstant, now.zone))
                    }
                }
                MatchFeedCondition.UPCOMING -> {
                    if (prefs.cricketMatchDayEnabled && isToday) {
                        val key = ReminderScheduleCoordinator.cricketAlertEventKey(match.id, IndiaCricketAlertType.MATCH_DAY.name)
                        if (!isAlreadyDelivered(key)) {
                            candidates.add(buildCandidate(match, IndiaCricketAlertType.MATCH_DAY, isWomen, opponent, startInstant, now.zone))
                        }
                    }
                    if (prefs.cricketPreMatchEnabled && !staleForLive && startInstant != null) {
                        val minsUntilStart = Duration.between(nowInstant, startInstant).toMinutes()
                        if (minsUntilStart in PRE_MATCH_LATEST_MIN..PRE_MATCH_EARLIEST_MIN) {
                            val key = ReminderScheduleCoordinator.cricketAlertEventKey(match.id, IndiaCricketAlertType.PRE_MATCH_30M.name)
                            if (!isAlreadyDelivered(key)) {
                                candidates.add(buildCandidate(match, IndiaCricketAlertType.PRE_MATCH_30M, isWomen, opponent, startInstant, now.zone))
                            }
                        }
                    }
                }
                MatchFeedCondition.LIVE -> {
                    if (prefs.cricketMatchStartEnabled && !staleForLive) {
                        val key = ReminderScheduleCoordinator.cricketAlertEventKey(match.id, IndiaCricketAlertType.MATCH_START.name)
                        if (!isAlreadyDelivered(key)) {
                            candidates.add(buildCandidate(match, IndiaCricketAlertType.MATCH_START, isWomen, opponent, startInstant, now.zone))
                        }
                    }
                }
                MatchFeedCondition.RESULT -> {
                    if (prefs.cricketMatchResultEnabled && !staleForLive && match.status.isNotBlank()) {
                        val key = ReminderScheduleCoordinator.cricketAlertEventKey(match.id, IndiaCricketAlertType.MATCH_RESULT.name)
                        if (!isAlreadyDelivered(key)) {
                            candidates.add(buildCandidate(match, IndiaCricketAlertType.MATCH_RESULT, isWomen, opponent, startInstant, now.zone))
                        }
                    }
                }
            }
        }
        return candidates
    }

    fun estimatedMatchDurationHours(match: LiveCricketMatch): Long {
        return when (match.matchType.trim().lowercase(Locale.ROOT)) {
            "t20", "t20i", "wt20", "wt20i" -> 4L
            "odi", "wodi" -> 8L
            "test", "wtest" -> 9L
            else -> 6L
        }
    }

    private fun buildCandidate(
        match: LiveCricketMatch,
        type: IndiaCricketAlertType,
        isWomen: Boolean,
        opponent: String,
        startInstant: Instant?,
        zone: ZoneId
    ): IndiaCricketAlertCandidate {
        val teamEn = if (isWomen) "India Women" else "India"
        val teamTe = if (isWomen) "భారత మహిళల జట్టు" else "భారత జట్టు"
        val timeText = startInstant?.atZone(zone)?.toLocalTime()?.format(START_TIME_DISPLAY_FMT)
        val venueSuffix = match.venue.trim().takeIf { it.isNotEmpty() }?.let { " • $it" }.orEmpty()
        val formatLabel = match.matchType.trim().uppercase(Locale.ROOT).takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()

        val (titleEn, bodyEn, titleTe, bodyTe) = when (type) {
            IndiaCricketAlertType.MATCH_DAY -> QuadStrings(
                titleEn = "$teamEn vs $opponent Today$formatLabel",
                bodyEn = buildString {
                    if (timeText != null) append("Starts at $timeText") else append(match.status.ifBlank { "Match day" })
                    append(venueSuffix)
                },
                titleTe = "నేడు $teamTe vs $opponent$formatLabel",
                bodyTe = buildString {
                    if (timeText != null) append("ప్రారంభం: $timeText") else append(match.status.ifBlank { "నేడు మ్యాచ్" })
                    append(venueSuffix)
                }
            )
            IndiaCricketAlertType.PRE_MATCH_30M -> QuadStrings(
                titleEn = "$teamEn vs $opponent starts soon",
                bodyEn = buildString {
                    append(if (timeText != null) "Scheduled start: $timeText" else "Match starts in about 30 minutes")
                    append(venueSuffix)
                },
                titleTe = "$teamTe vs $opponent త్వరలో ప్రారంభం",
                bodyTe = buildString {
                    append(if (timeText != null) "ప్రారంభ సమయం: $timeText" else "మరో 30 నిమిషాల్లో మ్యాచ్ ప్రారంభం")
                    append(venueSuffix)
                }
            )
            IndiaCricketAlertType.MATCH_START -> QuadStrings(
                titleEn = "$teamEn vs $opponent is Live",
                bodyEn = match.status.ifBlank { "Match has started$venueSuffix" },
                titleTe = "$teamTe vs $opponent ప్రారంభమైంది",
                bodyTe = match.status.ifBlank { "మ్యాచ్ లైవ్‌లో ఉంది$venueSuffix" }
            )
            IndiaCricketAlertType.MATCH_RESULT -> QuadStrings(
                titleEn = "$teamEn vs $opponent — Result",
                bodyEn = match.status,
                titleTe = "$teamTe vs $opponent — ఫలితం",
                bodyTe = match.status
            )
            IndiaCricketAlertType.POSTPONED -> QuadStrings(
                titleEn = "$teamEn vs $opponent Postponed",
                bodyEn = match.status.ifBlank { "Match has been postponed." },
                titleTe = "$teamTe vs $opponent వాయిదా పడింది",
                bodyTe = match.status.ifBlank { "మ్యాచ్ వాయిదా వేయబడింది." }
            )
            IndiaCricketAlertType.CANCELLED -> QuadStrings(
                titleEn = "$teamEn vs $opponent Cancelled",
                bodyEn = match.status.ifBlank { "Match has been cancelled or abandoned." },
                titleTe = "$teamTe vs $opponent రద్దు అయింది",
                bodyTe = match.status.ifBlank { "మ్యాచ్ రద్దు చేయబడింది." }
            )
        }

        return IndiaCricketAlertCandidate(
            match = match,
            type = type,
            isWomen = isWomen,
            opponent = opponent,
            startInstant = startInstant,
            titleEn = titleEn,
            bodyEn = bodyEn,
            titleTe = titleTe,
            bodyTe = bodyTe
        )
    }

    private data class QuadStrings(
        val titleEn: String,
        val bodyEn: String,
        val titleTe: String,
        val bodyTe: String
    )
}

/**
 * Lightweight daily WorkManager sync reusing [CricketRepository] (which uses the Supabase
 * cricket proxy and 5-minute cache). Posts match-day/status alerts and schedules targeted
 * one-time event checks instead of aggressive background polling.
 */
class IndiaCricketSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.IO) {
        try {
            if (ReminderScheduleCoordinator.isStaleGeneration(
                    applicationContext,
                    IndiaCricketReminderScheduler.SYNC_WORK_NAME,
                    inputData
                )
            ) {
                return@withContext ListenableWorker.Result.success()
            }

            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!IndiaCricketReminderScheduler.isAnyCricketAlertEnabled(prefs)) {
                IndiaCricketReminderScheduler.cancelAll(applicationContext)
                return@withContext ListenableWorker.Result.success()
            }

            val repo = CricketRepository(applicationContext)
            val result = repo.getCurrentMatches(forceRefresh = false)
            if (result is CricketResult.Success) {
                val fetchTimeMs = repo.getLastFetchTimeMillis()
                IndiaCricketReminderScheduler.processVerifiedMatches(
                    context = applicationContext,
                    matches = result.matches,
                    fetchTimeEpochMs = fetchTimeMs,
                    prefs = prefs
                )
            }
            // Never alert on MissingApiKey / Error / sample fallback!

            IndiaCricketReminderScheduler.enqueueNextDailySync(
                context = applicationContext,
                inputData = inputData,
                now = ZonedDateTime.now().plusMinutes(1)
            )
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "India cricket daily sync failed: ${e.javaClass.simpleName}")
            if (runAttemptCount < 2) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "IndiaCricketSyncWorker"
    }
}

/**
 * Targeted one-time worker scheduled ahead of a verified India match start (or optional
 * match-start / match-result check). Refreshes via [CricketRepository] once so postponed
 * or cancelled matches are caught before alerting.
 */
class IndiaCricketEventWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result = withContext(Dispatchers.IO) {
        try {
            val prefs = UserPreferencesRepository(applicationContext).userPreferences.value
            if (!IndiaCricketReminderScheduler.isAnyCricketAlertEnabled(prefs)) {
                return@withContext ListenableWorker.Result.success()
            }
            val targetMatchId = inputData.getString(KEY_MATCH_ID).orEmpty()
            val repo = CricketRepository(applicationContext)
            val result = repo.getCurrentMatches(forceRefresh = false)
            if (result is CricketResult.Success) {
                val fetchTimeMs = repo.getLastFetchTimeMillis()
                val scoped = if (targetMatchId.isNotBlank()) {
                    result.matches.filter { it.id == targetMatchId }
                } else {
                    result.matches
                }
                IndiaCricketReminderScheduler.processVerifiedMatches(
                    context = applicationContext,
                    matches = scoped,
                    fetchTimeEpochMs = fetchTimeMs,
                    prefs = prefs,
                    scheduleFollowUps = true
                )
            }
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "India cricket event check failed: ${e.javaClass.simpleName}")
            ListenableWorker.Result.success()
        }
    }

    companion object {
        private const val TAG = "IndiaCricketEventWorker"
        const val KEY_MATCH_ID = "cricket_match_id"
        const val KEY_EVENT_TYPE = "cricket_event_type"
    }
}

object IndiaCricketReminderScheduler {
    const val SYNC_WORK_NAME = "shubhodaya_india_cricket_daily_sync"
    const val WORK_TAG = "india_cricket_reminder"
    private const val EVENT_WORK_TAG = "india_cricket_event"
    private const val KEY_LAST_SCHEDULED_DATE = "last_scheduled_cricket_sync"
    private val DEFAULT_SYNC_TIME: LocalTime = LocalTime.of(7, 30)

    fun isAnyCricketAlertEnabled(prefs: UserPreferences): Boolean =
        prefs.notificationsEnabled && (
            prefs.cricketMatchDayEnabled ||
                prefs.cricketPreMatchEnabled ||
                prefs.cricketMatchStartEnabled ||
                prefs.cricketMatchResultEnabled
            )

    fun syncSchedule(
        context: Context,
        prefs: UserPreferences,
        forceReplace: Boolean = false,
        now: ZonedDateTime = ZonedDateTime.now()
    ) {
        val appContext = context.applicationContext
        if (!isAnyCricketAlertEnabled(prefs)) {
            cancelAll(appContext)
            return
        }
        val schedulerPrefs = appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
        val normalized = "${DEFAULT_SYNC_TIME}_${now.zone.id}"
        val shouldReplace = forceReplace || schedulerPrefs.getString(KEY_LAST_SCHEDULED_DATE, null) != normalized
        val delayMillis = ReminderScheduleCoordinator.computeNextLocalDelayMillis(DEFAULT_SYNC_TIME, now)

        val enqueued = ReminderScheduleCoordinator.syncExternal(
            context = appContext,
            uniqueWorkName = SYNC_WORK_NAME,
            shouldReplace = shouldReplace
        ) { generation ->
            OneTimeWorkRequestBuilder<IndiaCricketSyncWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            schedulerPrefs.edit { putString(KEY_LAST_SCHEDULED_DATE, normalized) }
        }
    }

    internal fun enqueueNextDailySync(
        context: Context,
        inputData: Data,
        now: ZonedDateTime = ZonedDateTime.now().plusMinutes(1)
    ): Boolean {
        val delayMillis = ReminderScheduleCoordinator.computeNextLocalDelayMillis(DEFAULT_SYNC_TIME, now)
        val normalized = "${DEFAULT_SYNC_TIME}_${now.zone.id}"
        val enqueued = ReminderScheduleCoordinator.enqueueNextAfterCompletion(
            context = context,
            uniqueWorkName = SYNC_WORK_NAME,
            inputData = inputData
        ) { generation ->
            OneTimeWorkRequestBuilder<IndiaCricketSyncWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderScheduleCoordinator.KEY_SCHEDULE_GENERATION to generation))
                .addTag(WORK_TAG)
                .build()
        }
        if (enqueued) {
            context.applicationContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
                .edit { putString(KEY_LAST_SCHEDULED_DATE, normalized) }
        }
        return enqueued
    }

    /**
     * Reuses verified matches already fetched by the UI (zero extra network calls).
     */
    fun onVerifiedMatchesFetched(
        context: Context,
        matches: List<LiveCricketMatch>,
        fetchTimeEpochMs: Long,
        prefs: UserPreferences
    ) {
        if (!isAnyCricketAlertEnabled(prefs)) return
        processVerifiedMatches(context.applicationContext, matches, fetchTimeEpochMs, prefs, scheduleFollowUps = true)
    }

    internal fun processVerifiedMatches(
        context: Context,
        matches: List<LiveCricketMatch>,
        fetchTimeEpochMs: Long,
        prefs: UserPreferences,
        now: ZonedDateTime = ZonedDateTime.now(),
        scheduleFollowUps: Boolean = true
    ): Int {
        val appContext = context.applicationContext
        val scheduler = LocalNotificationScheduler(appContext)
        val candidates = IndiaCricketAlertPolicy.evaluateAlerts(
            matches = matches,
            fetchTimeEpochMs = fetchTimeEpochMs,
            now = now,
            prefs = prefs,
            isAlreadyDelivered = { key -> ReminderScheduleCoordinator.isEventDelivered(appContext, key) },
            wasAnyPreAlertSentForMatch = { matchId ->
                ReminderScheduleCoordinator.isEventDelivered(
                    appContext,
                    ReminderScheduleCoordinator.cricketAlertEventKey(matchId, IndiaCricketAlertType.MATCH_DAY.name)
                ) || ReminderScheduleCoordinator.isEventDelivered(
                    appContext,
                    ReminderScheduleCoordinator.cricketAlertEventKey(matchId, IndiaCricketAlertType.PRE_MATCH_30M.name)
                )
            }
        )

        var postedCount = 0
        for (candidate in candidates) {
            val eventKey = candidate.eventKey()
            if (!ReminderScheduleCoordinator.tryClaimEventDelivery(appContext, eventKey)) continue
            val posted = scheduler.showIndiaCricketNotification(
                match = candidate.match,
                eventType = candidate.type.name,
                title = candidate.titleFor(prefs.language),
                body = candidate.bodyFor(prefs.language)
            )
            if (posted) {
                ReminderScheduleCoordinator.markEventDelivered(appContext, eventKey, now.toLocalDate())
                postedCount++
            } else {
                ReminderScheduleCoordinator.releaseEventClaim(eventKey)
            }
        }

        if (scheduleFollowUps) {
            scheduleTargetedFollowUps(appContext, matches, fetchTimeEpochMs, prefs, now)
        }
        return postedCount
    }

    private fun scheduleTargetedFollowUps(
        context: Context,
        matches: List<LiveCricketMatch>,
        fetchTimeEpochMs: Long,
        prefs: UserPreferences,
        now: ZonedDateTime
    ) {
        val nowInstant = now.toInstant()
        if (IndiaCricketAlertPolicy.isStaleCache(fetchTimeEpochMs, nowInstant.toEpochMilli(), IndiaCricketAlertPolicy.MAX_MATCH_DAY_CACHE_AGE_MS)) {
            return
        }
        val wm = try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            return
        }

        for (match in matches) {
            if (!IndiaCricketAlertPolicy.isVerifiedIndiaInternationalMatch(match)) continue
            val condition = IndiaCricketAlertPolicy.detectCondition(match)
            val preWorkName = eventWorkName(match.id, IndiaCricketAlertType.PRE_MATCH_30M)
            val startWorkName = eventWorkName(match.id, IndiaCricketAlertType.MATCH_START)
            val resultWorkName = eventWorkName(match.id, IndiaCricketAlertType.MATCH_RESULT)

            if (condition == MatchFeedCondition.CANCELLED || condition == MatchFeedCondition.POSTPONED) {
                wm.cancelUniqueWork(preWorkName)
                wm.cancelUniqueWork(startWorkName)
                wm.cancelUniqueWork(resultWorkName)
                continue
            }

            val startInstant = IndiaCricketAlertPolicy.parseMatchStartInstant(match) ?: continue
            val preMatchTarget = startInstant.minusSeconds(IndiaCricketAlertPolicy.PRE_MATCH_LEAD_MINUTES * 60L)

            if (condition == MatchFeedCondition.UPCOMING && prefs.cricketPreMatchEnabled) {
                val delayMs = Duration.between(nowInstant, preMatchTarget).toMillis()
                if (delayMs in 60_000L..(36L * 3_600_000L)) {
                    enqueueEventCheck(wm, preWorkName, match.id, IndiaCricketAlertType.PRE_MATCH_30M, delayMs)
                }
            }
            if (condition == MatchFeedCondition.UPCOMING && prefs.cricketMatchStartEnabled) {
                val startDelayMs = Duration.between(nowInstant, startInstant.plusSeconds(120L)).toMillis()
                if (startDelayMs in 60_000L..(36L * 3_600_000L)) {
                    enqueueEventCheck(wm, startWorkName, match.id, IndiaCricketAlertType.MATCH_START, startDelayMs)
                }
            }
            if ((condition == MatchFeedCondition.UPCOMING || condition == MatchFeedCondition.LIVE) && prefs.cricketMatchResultEnabled) {
                val estHours = IndiaCricketAlertPolicy.estimatedMatchDurationHours(match)
                val resultTarget = startInstant.plusSeconds(estHours * 3600L)
                val resultDelayMs = Duration.between(nowInstant, resultTarget).toMillis()
                if (resultDelayMs in 60_000L..(36L * 3_600_000L)) {
                    enqueueEventCheck(wm, resultWorkName, match.id, IndiaCricketAlertType.MATCH_RESULT, resultDelayMs)
                }
            }
        }
    }

    private fun enqueueEventCheck(
        wm: WorkManager,
        uniqueName: String,
        matchId: String,
        type: IndiaCricketAlertType,
        delayMs: Long
    ) {
        val req = OneTimeWorkRequestBuilder<IndiaCricketEventWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    IndiaCricketEventWorker.KEY_MATCH_ID to matchId,
                    IndiaCricketEventWorker.KEY_EVENT_TYPE to type.name
                )
            )
            .addTag(EVENT_WORK_TAG)
            .build()
        wm.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, req)
    }

    fun eventWorkName(matchId: String, type: IndiaCricketAlertType): String =
        "shubhodaya_cricket_evt_${matchId.trim().take(32)}_${type.name.lowercase(Locale.ROOT)}"

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(DailyMorningReminderScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_LAST_SCHEDULED_DATE) }
        ReminderScheduleCoordinator.cancelAndInvalidate(appContext, SYNC_WORK_NAME)
        try {
            WorkManager.getInstance(appContext).cancelAllWorkByTag(EVENT_WORK_TAG)
        } catch (_: IllegalStateException) {
            // WorkManager unavailable in isolated test contexts.
        }
    }
}
