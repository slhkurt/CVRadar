package com.example.data.remote

import android.util.Log
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.model.WorkPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class OpenFeedJob(
    val title: String,
    val company: String,
    val sourceName: String,
    val workMode: String,
    val location: String,
    val tags: List<String>,
    val url: String
)

object OpenJobFeedClient {
    private const val TAG = "OpenJobFeedClient"
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 6_500

    /**
     * Fetches open, zero-cost public job feeds (Remotive & Arbeitnow JSON APIs).
     * Never throws; returns empty list on network errors so fallback layers continue seamlessly.
     */
    suspend fun fetchMatchingOpenJobs(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        limit: Int = 10
    ): List<OpenFeedJob> = withContext(Dispatchers.IO) {
        val keywords = extractSearchKeywords(profile, experiences, projects, educations)
        val primaryQuery = keywords.firstOrNull().orEmpty().ifBlank { "software developer" }

        coroutineScope {
            val remotiveDeferred = async { fetchRemotiveJobs(primaryQuery) }
            val arbeitnowDeferred = async { fetchArbeitnowJobs() }

            val combined = remotiveDeferred.await() + arbeitnowDeferred.await()
            val scored = combined
                .distinctBy { "${it.title.lowercase()}|${it.company.lowercase()}" }
                .map { job -> job to scoreOpenJob(job, keywords, profile.workPreference) }
                .sortedByDescending { it.second }
                .take(limit)
                .map { it.first }

            scored
        }
    }

    private fun fetchRemotiveJobs(query: String): List<OpenFeedJob> {
        return runCatching {
            val encoded = URLEncoder.encode(query.take(60), StandardCharsets.UTF_8.name())
            val endpoint = "https://remotive.com/api/remote-jobs?search=$encoded&limit=12"
            val body = httpGetJson(endpoint) ?: return emptyList()
            val jobsArray = JSONObject(body).optJSONArray("jobs") ?: return emptyList()
            buildList {
                for (i in 0 until jobsArray.length()) {
                    val obj = jobsArray.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val company = obj.optString("company_name").trim()
                    val url = sanitizeHttpUrl(obj.optString("url")) ?: continue
                    if (title.isBlank()) continue
                    val jobType = obj.optString("job_type").lowercase()
                    val workMode = when {
                        jobType.contains("part") -> "Yarı Zamanlı / Uzaktan"
                        else -> "Uzaktan"
                    }
                    val location = obj.optString("candidate_required_location").trim().ifBlank { "Uzaktan / Global" }
                    val tagsArr = obj.optJSONArray("tags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (t in 0 until tagsArr.length()) {
                                val tag = tagsArr.optString(t).trim()
                                if (tag.isNotEmpty()) add(tag)
                            }
                        }
                        val category = obj.optString("category").trim()
                        if (category.isNotEmpty()) add(category)
                    }.distinct().take(8)

                    add(
                        OpenFeedJob(
                            title = title,
                            company = company.ifBlank { "Remotive İşveren" },
                            sourceName = "Remotive",
                            workMode = workMode,
                            location = location,
                            tags = tags,
                            url = url
                        )
                    )
                }
            }
        }.onFailure {
            Log.w(TAG, "Remotive feed unavailable: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun fetchArbeitnowJobs(): List<OpenFeedJob> {
        return runCatching {
            val body = httpGetJson("https://www.arbeitnow.com/api/job-board-api") ?: return emptyList()
            val dataArray = JSONObject(body).optJSONArray("data") ?: return emptyList()
            buildList {
                val maxScan = dataArray.length().coerceAtMost(30)
                for (i in 0 until maxScan) {
                    val obj = dataArray.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val company = obj.optString("company_name").trim()
                    val url = sanitizeHttpUrl(obj.optString("url")) ?: continue
                    if (title.isBlank()) continue
                    val isRemote = obj.optBoolean("remote", false)
                    val jobTypes = obj.optJSONArray("job_types")
                    val jobTypeHint = buildString {
                        if (jobTypes != null) {
                            for (j in 0 until jobTypes.length()) {
                                append(jobTypes.optString(j)).append(' ')
                            }
                        }
                    }.lowercase()
                    val workMode = when {
                        isRemote -> "Uzaktan"
                        jobTypeHint.contains("part") -> "Yarı Zamanlı"
                        jobTypeHint.contains("hybrid") -> "Hibrit"
                        else -> "Tam Zamanlı"
                    }
                    val location = obj.optString("location").trim().ifBlank {
                        if (isRemote) "Uzaktan" else "Avrupa / Hibrit"
                    }
                    val tagsArr = obj.optJSONArray("tags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (t in 0 until tagsArr.length()) {
                                val tag = tagsArr.optString(t).trim()
                                if (tag.isNotEmpty()) add(tag)
                            }
                        }
                    }.distinct().take(8)

                    add(
                        OpenFeedJob(
                            title = title,
                            company = company.ifBlank { "Arbeitnow İşveren" },
                            sourceName = "Arbeitnow",
                            workMode = workMode,
                            location = location,
                            tags = tags,
                            url = url
                        )
                    )
                }
            }
        }.onFailure {
            Log.w(TAG, "Arbeitnow feed unavailable: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun httpGetJson(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CVRadar-Android/1.0")
            }
            if (connection.responseCode in 200..299) {
                connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } else {
                Log.w(TAG, "Feed $urlString returned HTTP ${connection.responseCode}")
                null
            }
        } finally {
            connection?.disconnect()
        }
    }

    fun extractSearchKeywords(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>
    ): List<String> {
        val raw = mutableListOf<String>()
        if (profile.headline.isNotBlank()) raw.add(profile.headline.trim())
        experiences.forEach { exp ->
            if (exp.roleTitle.isNotBlank()) raw.add(exp.roleTitle.trim())
            raw.addAll(exp.tools)
        }
        raw.addAll(profile.skills)
        projects.forEach { proj ->
            raw.addAll(proj.technologies)
        }
        educations.forEach { edu ->
            if (edu.fieldOfStudy.isNotBlank()) raw.add(edu.fieldOfStudy.trim())
        }
        return raw.map { it.trim() }.filter { it.length >= 2 }.distinct().take(12)
    }

    private fun scoreOpenJob(
        job: OpenFeedJob,
        keywords: List<String>,
        workPreferenceCode: String
    ): Int {
        val haystack = "${job.title} ${job.tags.joinToString(" ")}".lowercase()
        var score = 0
        keywords.forEachIndexed { idx, kw ->
            val token = kw.lowercase()
            if (haystack.contains(token)) {
                score += if (idx < 3) 20 else 10
            }
        }
        val pref = WorkPreference.fromCode(workPreferenceCode)
        if (pref == WorkPreference.REMOTE && job.workMode.contains("Uzaktan", ignoreCase = true)) {
            score += 12
        } else if (pref == WorkPreference.FULL_TIME && job.workMode.contains("Tam Zamanlı", ignoreCase = true)) {
            score += 8
        }
        return score
    }

    fun sanitizeHttpUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val normalized = if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            return null
        }
        return runCatching {
            val parsed = URL(normalized)
            if (parsed.host.isNullOrBlank()) null else normalized
        }.getOrNull()
    }

    fun buildSafeLinkedInSearchUrl(query: String): String {
        val clean = query.trim().ifBlank { "Software Developer" }.take(100)
        val encoded = URLEncoder.encode(clean, StandardCharsets.UTF_8.name())
        return "https://www.linkedin.com/jobs/search/?keywords=$encoded"
    }

    fun ensureSafeJobUrl(rawUrl: String?, fallbackQuery: String): String {
        return sanitizeHttpUrl(rawUrl) ?: buildSafeLinkedInSearchUrl(fallbackQuery)
    }
}
