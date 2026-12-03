package com.example.data.repository

import android.util.Log
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.JobRecommendation
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.model.WorkPreference
import com.example.data.remote.OpenFeedJob
import com.example.data.remote.OpenJobFeedClient
import com.example.util.firebase.OperationType
import com.example.util.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class JobsRefreshOutcome(
    val jobs: List<JobRecommendation>,
    val sourceSummary: String,
    val fromCache: Boolean = false
)

class JobsRepository(
    private val db: FirebaseFirestore,
    private val aiRepository: AiRepository
) {
    companion object {
        private const val TAG = "JobsRepository"
        private const val CACHE_TTL_MS = 5L * 60L * 1000L // 5 dakika önbellek
        private const val REFRESH_COOLDOWN_MS = 10_000L // 10 saniye istek koruması
    }

    private val auth = Firebase.auth

    private data class CachedJobsEntry(
        val fingerprint: String,
        val fetchedAtMs: Long,
        val sourceSummary: String,
        val jobs: List<JobRecommendation>
    )

    @Volatile
    private var memoryCache: CachedJobsEntry? = null

    @Volatile
    private var lastManualRefreshMs: Long = 0L

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("İş önerileri için giriş yapmalısınız.")
        check(uid == expectedUserId) { "Kullanıcı oturumu değişti." }
        return uid
    }

    fun observeRecommendedJobs(userId: String): Flow<List<JobRecommendation>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/recommendedJobs"
        emitAll(
            db.collection("users").document(uid).collection("recommendedJobs")
                .orderBy("matchScore", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(JobRecommendation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun refreshRecommendations(
        userId: String,
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        forceRefresh: Boolean = true
    ): Result<JobsRefreshOutcome> {
        val path = "users/$userId/recommendedJobs"
        return try {
            val uid = requireUserId(userId)
            val nowMs = System.currentTimeMillis()
            val fingerprint = buildPoolFingerprint(uid, profile, experiences, projects, educations)

            // 1. Cooldown & TTL cache protection against unnecessary API / quota calls
            val cached = memoryCache
            if (!forceRefresh && cached != null && cached.fingerprint == fingerprint &&
                (nowMs - cached.fetchedAtMs) < CACHE_TTL_MS
            ) {
                return Result.success(
                    JobsRefreshOutcome(
                        jobs = cached.jobs,
                        sourceSummary = "${cached.sourceSummary} (Önbellek)",
                        fromCache = true
                    )
                )
            }
            if (forceRefresh && cached != null && cached.fingerprint == fingerprint &&
                (nowMs - lastManualRefreshMs) < REFRESH_COOLDOWN_MS
            ) {
                return Result.success(
                    JobsRefreshOutcome(
                        jobs = cached.jobs,
                        sourceSummary = "Kısa süre önce yenilendi — mevcut öneriler korundu.",
                        fromCache = true
                    )
                )
            }
            lastManualRefreshMs = nowMs

            // 2. Fetch open, zero-cost live job feeds (Remotive + Arbeitnow)
            val openFeedJobs = OpenJobFeedClient.fetchMatchingOpenJobs(
                profile = profile,
                experiences = experiences,
                projects = projects,
                educations = educations,
                limit = 10
            )

            // 3. Hybrid AI matching (combines Experience Pool + open feeds), with resilient fallback
            val aiResult = aiRepository.recommendJobs(
                profile = profile,
                experiences = experiences,
                projects = projects,
                educations = educations,
                openFeedJobs = openFeedJobs
            )

            val aiJobs = aiResult.getOrNull().orEmpty()
            val (finalJobs, sourceSummary) = when {
                aiJobs.size >= 3 && openFeedJobs.isNotEmpty() -> {
                    aiJobs to "Açık İş Beslemeleri + AI Eşleştirme"
                }
                aiJobs.isNotEmpty() -> {
                    val supplemented = if (aiJobs.size < 4) {
                        val extra = buildResilientFallbackJobs(uid, profile, experiences, projects, educations, openFeedJobs)
                        (aiJobs + extra).distinctBy { it.title.lowercase() }.take(6)
                    } else {
                        aiJobs
                    }
                    supplemented to if (openFeedJobs.isNotEmpty()) {
                        "Açık İş Beslemeleri + AI Eşleştirme"
                    } else {
                        "Deneyim Havuzu + AI Eşleştirme"
                    }
                }
                openFeedJobs.isNotEmpty() -> {
                    buildResilientFallbackJobs(uid, profile, experiences, projects, educations, openFeedJobs) to
                        "Açık İş Beslemeleri (Yerel Eşleştirme)"
                }
                else -> {
                    buildResilientFallbackJobs(uid, profile, experiences, projects, educations, emptyList()) to
                        "Deneyim Havuzu Yedek Önerileri"
                }
            }

            val sanitizedJobs = finalJobs.map { job ->
                val cleanTitle = job.title.ifBlank { profile.headline.ifBlank { "Yazılım Uzmanı" } }.take(150)
                job.copy(
                    userId = uid,
                    title = cleanTitle,
                    companyOrSource = job.companyOrSource.ifBlank { "LinkedIn İş Arama" }.take(120),
                    workMode = job.workMode.ifBlank { WorkPreference.fromCode(profile.workPreference).labelTr }.take(60),
                    location = job.location.ifBlank { profile.city.ifBlank { "Türkiye / Uzaktan" } }.take(100),
                    matchScore = job.matchScore.coerceIn(0L, 100L),
                    applyOrSearchUrl = OpenJobFeedClient.ensureSafeJobUrl(job.applyOrSearchUrl, cleanTitle).take(500)
                )
            }

            // 4. Persist to Firestore cache (ignore transient offline write errors gracefully)
            runCatching {
                val col = db.collection("users").document(uid).collection("recommendedJobs")
                val existing = col.get().await()
                for (doc in existing.documents) {
                    doc.reference.delete().await()
                }
                for (job in sanitizedJobs) {
                    val docRef = col.document()
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "title" to job.title,
                            "companyOrSource" to job.companyOrSource,
                            "workMode" to job.workMode,
                            "location" to job.location,
                            "matchScore" to job.matchScore,
                            "matchReason" to job.matchReason.take(1000),
                            "missingKeywordHint" to job.missingKeywordHint.take(500),
                            "applyOrSearchUrl" to job.applyOrSearchUrl,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }.onFailure { err ->
                Log.w(TAG, "Firestore job cache write skipped: ${err.message}")
                if (err is FirebaseFirestoreException) {
                    handleFirestoreError(err, OperationType.WRITE, path)
                }
            }

            memoryCache = CachedJobsEntry(
                fingerprint = fingerprint,
                fetchedAtMs = nowMs,
                sourceSummary = sourceSummary,
                jobs = sanitizedJobs
            )

            Result.success(
                JobsRefreshOutcome(
                    jobs = sanitizedJobs,
                    sourceSummary = sourceSummary,
                    fromCache = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "refreshRecommendations failed, returning Experience Pool fallback", e)
            val uid = auth.currentUser?.uid ?: userId
            val fallback = buildResilientFallbackJobs(uid, profile, experiences, projects, educations, emptyList())
            Result.success(
                JobsRefreshOutcome(
                    jobs = fallback,
                    sourceSummary = "Deneyim Havuzu Yedek Önerileri",
                    fromCache = false
                )
            )
        }
    }

    private fun buildPoolFingerprint(
        uid: String,
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>
    ): String {
        return listOf(
            uid,
            profile.headline,
            profile.city,
            profile.workPreference,
            profile.skills.sorted().joinToString(","),
            experiences.joinToString("|") { "${it.roleTitle}:${it.tools.joinToString(",")}" },
            projects.joinToString("|") { "${it.name}:${it.technologies.joinToString(",")}" },
            educations.size.toString()
        ).joinToString("#")
    }

    private fun buildResilientFallbackJobs(
        userId: String,
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        openFeedJobs: List<OpenFeedJob>
    ): List<JobRecommendation> {
        val poolKeywords = OpenJobFeedClient.extractSearchKeywords(profile, experiences, projects, educations)
        val topSkills = poolKeywords.take(4).ifEmpty { listOf("Problem Çözme", "Analiz", "Proje Yönetimi") }
        val preferredMode = WorkPreference.fromCode(profile.workPreference).labelTr
        val cityHint = profile.city.ifBlank { "İstanbul / Uzaktan" }

        val fromFeed = openFeedJobs.take(4).mapIndexed { index, feed ->
            val matchedTags = feed.tags.filter { tag ->
                poolKeywords.any { kw -> kw.contains(tag, ignoreCase = true) || tag.contains(kw, ignoreCase = true) }
            }
            val missingTag = feed.tags.firstOrNull { tag ->
                poolKeywords.none { kw -> kw.equals(tag, ignoreCase = true) }
            } ?: topSkills.lastOrNull().orEmpty()

            val reason = if (matchedTags.isNotEmpty()) {
                "Deneyim havuzunuzdaki ${matchedTags.take(3).joinToString(", ")} yetkinlikleriyle doğrudan örtüşüyor."
            } else {
                "Profilinizdeki ${topSkills.take(2).joinToString(" ve ")} deneyiminizle uyumlu açık ilan."
            }

            JobRecommendation(
                userId = userId,
                title = feed.title,
                companyOrSource = "${feed.company} • ${feed.sourceName}",
                workMode = feed.workMode,
                location = feed.location,
                matchScore = (86 - index * 4).coerceIn(60, 96).toLong(),
                matchReason = reason,
                missingKeywordHint = if (missingTag.isNotBlank()) {
                    "Başvuruda '$missingTag' terimini ve ölçülebilir çıktıları vurgulayın."
                } else {
                    "İlandaki araç adlarını CV özetinizde öne çıkarın."
                },
                applyOrSearchUrl = OpenJobFeedClient.ensureSafeJobUrl(feed.url, feed.title)
            )
        }

        val roleSeeds = buildList {
            if (profile.headline.isNotBlank()) add(profile.headline.trim())
            experiences.forEach { if (it.roleTitle.isNotBlank()) add(it.roleTitle.trim()) }
            if (isEmpty()) add("Yazılım / Ürün Uzmanı")
        }.distinct().take(3)

        val fallbackRoles = roleSeeds.flatMapIndexed { idx, baseRole ->
            val modeA = if (preferredMode == "Fark Etmez") "Hibrit" else preferredMode
            val modeB = if (modeA == "Uzaktan") "Hibrit" else "Uzaktan"
            val expContext = experiences.firstOrNull()?.let { "${it.company} (${it.roleTitle})" }
                ?: projects.firstOrNull()?.name
                ?: "profil becerileriniz"

            listOf(
                JobRecommendation(
                    userId = userId,
                    title = baseRole,
                    companyOrSource = "LinkedIn Güncel İlanlar • $cityHint",
                    workMode = modeA,
                    location = if (modeA == "Uzaktan") "Uzaktan" else cityHint,
                    matchScore = (88 - idx * 5).coerceIn(65, 95).toLong(),
                    matchReason = "$expContext ve ${topSkills.take(3).joinToString(", ")} yetkinlikleriniz bu rolün temel gereksinimleriyle güçlü uyum gösteriyor.",
                    missingKeywordHint = "ATS uyumu için ölçülebilir başarı metrikleri ve 'CI/CD / Test / Performans' anahtar kelimelerini öne çıkarın.",
                    applyOrSearchUrl = OpenJobFeedClient.buildSafeLinkedInSearchUrl("$baseRole ${topSkills.firstOrNull().orEmpty()}")
                ),
                JobRecommendation(
                    userId = userId,
                    title = "Senior / Mid $baseRole",
                    companyOrSource = "Global & Yerel Ürün Ekipleri",
                    workMode = modeB,
                    location = if (modeB == "Uzaktan") "Uzaktan / Global" else cityHint,
                    matchScore = (81 - idx * 5).coerceIn(62, 90).toLong(),
                    matchReason = "Projeleriniz ve eğitim/sertifika geçmişinizdeki ${topSkills.take(2).joinToString(" & ")} odağı bu seviye roller için avantaj sağlar.",
                    missingKeywordHint = "Liderlik, sistem tasarımı veya ekip koordinasyonu ifadelerini deneyim maddelerinize ekleyin.",
                    applyOrSearchUrl = OpenJobFeedClient.buildSafeLinkedInSearchUrl("$baseRole remote")
                )
            )
        }

        return (fromFeed + fallbackRoles)
            .distinctBy { "${it.title.lowercase()}|${it.workMode.lowercase()}" }
            .take(6)
    }
}
