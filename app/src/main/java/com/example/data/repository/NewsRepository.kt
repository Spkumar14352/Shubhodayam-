package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.data.model.NewsFeed
import com.example.data.model.NewsFeedsData
import com.example.data.model.RssArticle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class NewsSourceType {
    LIVE,
    CACHED,
    SAMPLE_FALLBACK
}

data class NewsLoadResult(
    val articles: List<RssArticle>,
    val sourceType: NewsSourceType,
    val lastUpdatedMillis: Long,
    val errorMessage: String? = null
)

class NewsRepository(
    context: Context,
    private val client: OkHttpClient = defaultClient,
    private val rss2JsonEndpoint: String = DEFAULT_RSS2JSON_ENDPOINT
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("shubhodaya_news_cache", Context.MODE_PRIVATE)
    private val categoryMutexes = ConcurrentHashMap<String, Mutex>()

    suspend fun getNewsForCategory(category: String, forceRefresh: Boolean = false): List<RssArticle> =
        loadNewsForCategory(category, forceRefresh).articles

    /**
     * Loads news for [category] ("Telugu", "India", "Sports", "Devotional"), deduplicating
     * concurrent refreshes per category and returning explicit Live / Cached / Sample attribution.
     */
    suspend fun loadNewsForCategory(
        category: String,
        forceRefresh: Boolean = false
    ): NewsLoadResult = withContext(Dispatchers.IO) {
        val mutex = categoryMutexes.computeIfAbsent(category) { Mutex() }
        mutex.withLock {
            val cacheKey = "cache_$category"
            val cachedJson = prefs.getString(cacheKey, null)
            val lastUpdated = prefs.getLong("time_$category", 0L)

            val fifteenMinutes = 15 * 60 * 1000L
            if (!forceRefresh && cachedJson != null && (System.currentTimeMillis() - lastUpdated) < fifteenMinutes) {
                val cachedArticles = parseArticlesJson(cachedJson)
                if (cachedArticles.isNotEmpty()) {
                    return@withLock NewsLoadResult(
                        articles = cachedArticles,
                        sourceType = NewsSourceType.CACHED,
                        lastUpdatedMillis = lastUpdated
                    )
                }
            }

            val feeds = NewsFeedsData.feeds.filter { it.category.equals(category, ignoreCase = true) }
            val freshArticles = mutableListOf<RssArticle>()
            var rateLimited = false
            var lastFailure: String? = null

            for (feed in feeds) {
                try {
                    val outcome = fetchRssFeedOutcome(feed)
                    freshArticles.addAll(outcome.articles)
                    if (outcome.rateLimited) rateLimited = true
                    if (outcome.error != null) lastFailure = outcome.error
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed fetching feed ${feed.name}: ${e.javaClass.simpleName}")
                    lastFailure = "Network unavailable"
                }
            }

            if (freshArticles.isNotEmpty()) {
                val deduped = freshArticles
                    .sortedByDescending { it.timestamp }
                    .distinctBy { article ->
                        val normLink = article.link.trim().lowercase(Locale.ROOT).substringBefore('#')
                        val normTitle = article.title.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
                        normLink.ifBlank { article.guid.trim().lowercase(Locale.ROOT) }.ifBlank { normTitle }
                    }
                val updatedAt = System.currentTimeMillis()
                saveArticlesToCache(category, deduped, updatedAt)
                return@withLock NewsLoadResult(
                    articles = deduped,
                    sourceType = NewsSourceType.LIVE,
                    lastUpdatedMillis = updatedAt
                )
            }

            if (cachedJson != null) {
                val cachedArticles = parseArticlesJson(cachedJson)
                if (cachedArticles.isNotEmpty()) {
                    val msg = if (rateLimited) {
                        "News feed rate-limited. Showing saved articles."
                    } else {
                        "Unable to reach live feeds. Showing saved articles."
                    }
                    return@withLock NewsLoadResult(
                        articles = cachedArticles,
                        sourceType = NewsSourceType.CACHED,
                        lastUpdatedMillis = lastUpdated,
                        errorMessage = msg
                    )
                }
            }

            val fallbackMsg = when {
                rateLimited -> "News feed rate limit reached. Showing sample preview."
                lastFailure != null -> "Offline or feed unavailable. Showing sample preview."
                else -> "Live news unavailable. Showing sample preview."
            }
            NewsLoadResult(
                articles = getCategoryFallbacks(category),
                sourceType = NewsSourceType.SAMPLE_FALLBACK,
                lastUpdatedMillis = 0L,
                errorMessage = fallbackMsg
            )
        }
    }

    private data class FeedOutcome(
        val articles: List<RssArticle>,
        val rateLimited: Boolean = false,
        val error: String? = null
    )

    suspend fun fetchRssFeed(feed: NewsFeed): List<RssArticle> = withContext(Dispatchers.IO) {
        fetchRssFeedOutcome(feed).articles
    }

    private fun fetchRssFeedOutcome(feed: NewsFeed): FeedOutcome {
        val encodedUrl = URLEncoder.encode(feed.feedUrl, StandardCharsets.UTF_8.toString())
        val endpoint = "$rss2JsonEndpoint?rss_url=$encodedUrl"

        val request = Request.Builder()
            .url(endpoint)
            .header("User-Agent", "ShubhodayaAndroid/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429) {
                Log.w(TAG, "News feed HTTP 429 rate-limited for ${feed.id}")
                return FeedOutcome(emptyList(), rateLimited = true, error = "Rate limit exceeded")
            }
            if (!response.isSuccessful) {
                return FeedOutcome(emptyList(), error = "HTTP ${response.code}")
            }
            val bodyString = response.body?.string()
                ?: return FeedOutcome(emptyList(), error = "Empty response")

            val json = JSONObject(bodyString)
            if (json.optString("status") != "ok") {
                return FeedOutcome(emptyList(), error = "Feed status error")
            }

            val itemsArray = json.optJSONArray("items") ?: return FeedOutcome(emptyList())
            val results = mutableListOf<RssArticle>()

            for (i in 0 until itemsArray.length()) {
                val item = itemsArray.getJSONObject(i)
                val title = item.optString("title").trim()
                if (title.isBlank()) continue

                val link = sanitizeHttpUrl(item.optString("link")) ?: continue
                val guid = item.optString("guid", link)
                val pubDate = item.optString("pubDate")
                val description = item.optString("description")
                val content = item.optString("content")
                val author = item.optString("author")
                val rawThumb = item.optString("thumbnail").ifBlank {
                    item.optJSONObject("enclosure")?.optString("link") ?: ""
                }
                val thumbnail = sanitizeHttpUrl(rawThumb).orEmpty()

                val parsedTs = parseDateToTs(pubDate)

                results.add(
                    RssArticle(
                        id = "${feed.id}_$i",
                        title = title,
                        link = link,
                        guid = guid,
                        pubDate = pubDate,
                        description = description,
                        content = content,
                        author = author,
                        thumbnail = thumbnail,
                        sourceName = feed.nameTelugu.ifBlank { feed.name },
                        category = feed.category,
                        timestamp = parsedTs
                    )
                )
            }
            return FeedOutcome(results)
        }
    }

    fun getLastUpdatedTime(category: String): Long {
        return prefs.getLong("time_$category", 0L)
    }

    private fun saveArticlesToCache(category: String, articles: List<RssArticle>, timestampMs: Long) {
        try {
            val jsonArray = JSONArray()
            articles.take(50).forEach { a ->
                val obj = JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("link", a.link)
                    put("guid", a.guid)
                    put("pubDate", a.pubDate)
                    put("description", a.description)
                    put("content", a.content)
                    put("author", a.author)
                    put("thumbnail", a.thumbnail)
                    put("sourceName", a.sourceName)
                    put("category", a.category)
                    put("timestamp", a.timestamp)
                }
                jsonArray.put(obj)
            }
            prefs.edit()
                .putString("cache_$category", jsonArray.toString())
                .putLong("time_$category", timestampMs)
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving news cache (${e.javaClass.simpleName})")
        }
    }

    private fun parseArticlesJson(jsonString: String): List<RssArticle> {
        val list = mutableListOf<RssArticle>()
        try {
            val array = JSONArray(jsonString)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val link = sanitizeHttpUrl(obj.optString("link")) ?: continue
                list.add(
                    RssArticle(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        link = link,
                        guid = obj.optString("guid"),
                        pubDate = obj.optString("pubDate"),
                        description = obj.optString("description"),
                        content = obj.optString("content"),
                        author = obj.optString("author"),
                        thumbnail = sanitizeHttpUrl(obj.optString("thumbnail")).orEmpty(),
                        sourceName = obj.optString("sourceName"),
                        category = obj.optString("category"),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing cached news (${e.javaClass.simpleName})")
        }
        return list
    }

    private fun parseDateToTs(dateStr: String): Long {
        if (dateStr.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                val parsed = sdf.parse(dateStr)
                if (parsed != null) return parsed.time
            } catch (_: Exception) { }
        }
        return System.currentTimeMillis()
    }

    private fun getCategoryFallbacks(category: String): List<RssArticle> {
        val now = System.currentTimeMillis()
        return when (category) {
            "Telugu" -> listOf(
                RssArticle(
                    id = "te_1",
                    title = "ఆంధ్రప్రదేశ్, తెలంగాణలో సంక్షేమ పథకాలు వేగవంతం",
                    link = "https://www.eenadu.net",
                    description = "తెలుగు రాష్ట్రాల్లో అభివృద్ధి పనులకు శ్రీకారం. తాజా విధివిధానాలు ప్రకటన.",
                    sourceName = "ఈనాడు",
                    category = "Telugu",
                    timestamp = now - 15 * 60 * 1000L
                ),
                RssArticle(
                    id = "te_2",
                    title = "తిరుమల శ్రీవారి ఆలయంలో భక్తుల రద్దీ సాధారణం",
                    link = "https://www.sakshi.com",
                    description = "స్వామివారి దర్శనానికి 4 గంటల సమయం. క్యూలైన్లలో భక్తులకు నిరంతర అన్నప్రసాద వితరణ.",
                    sourceName = "సాక్షి",
                    category = "Telugu",
                    timestamp = now - 45 * 60 * 1000L
                )
            )
            "India" -> listOf(
                RssArticle(
                    id = "in_1",
                    title = "India steps up green energy initiatives nationwide",
                    link = "https://www.thehindu.com",
                    description = "Government announces expanded solar grid connectivity and electric transport subsidies.",
                    sourceName = "The Hindu",
                    category = "India",
                    timestamp = now - 20 * 60 * 1000L
                )
            )
            "Sports" -> listOf(
                RssArticle(
                    id = "sp_1",
                    title = "Team India commences preparation for upcoming international series",
                    link = "https://www.espncricinfo.com",
                    description = "Intensive net sessions underway with emphasis on pace bowling and spin variations.",
                    sourceName = "ESPNCricinfo",
                    category = "Sports",
                    timestamp = now - 30 * 60 * 1000L
                )
            )
            "Devotional" -> listOf(
                RssArticle(
                    id = "dev_1",
                    title = "కార్తీక మాస విశిష్టత & దీపారాధన ఫలం",
                    link = "https://www.speakingtree.in",
                    description = "శివ కేశవుల పూజలు, సోమవార ఉపవాస నియమాలు మరియు విశేష పుణ్యఫలాలు.",
                    sourceName = "ఆధ్యాత్మికం",
                    category = "Devotional",
                    timestamp = now - 60 * 60 * 1000L
                )
            )
            else -> emptyList()
        }
    }

    companion object {
        private const val TAG = "NewsRepository"
        private const val DEFAULT_RSS2JSON_ENDPOINT = "https://api.rss2json.com/v1/api.json"

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        }

        internal fun sanitizeHttpUrl(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            return if (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
            ) {
                trimmed
            } else {
                null
            }
        }
    }
}
