package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AtsScoreBreakdown
import com.example.data.model.CareerNote
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSender
import com.example.data.model.CvDraft
import com.example.data.model.CvGenerationResult
import com.example.data.model.CvLanguage
import com.example.data.model.EducationItem
import com.example.data.model.EducationItemType
import com.example.data.model.ExperienceItem
import com.example.data.model.FocusMode
import com.example.data.model.ImportedCvData
import com.example.data.model.ImportedEducationDraft
import com.example.data.model.ImportedExperienceDraft
import com.example.data.model.ImportedProjectDraft
import com.example.data.model.InterviewPrepTip
import com.example.data.model.JobFitCheck
import com.example.data.model.JobRecommendation
import com.example.data.model.ProjectItem
import com.example.data.model.TextEncodingUtil
import com.example.data.model.UserProfile
import com.example.data.remote.OpenFeedJob
import com.example.data.remote.OpenJobFeedClient
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class AiRepository {

    companion object {
        private const val TAG = "AiRepository"
        private const val MODEL_PRIMARY = "gemini-3.8-flash"
        private const val MODEL_FAST = "gemini-3.5-flash-lite"
        private const val TIMEOUT_MS = 60_000L
        private const val MIN_REQUEST_INTERVAL_MS = 1_500L
    }

    @Volatile
    private var lastRequestAtMs: Long = 0L

    private fun checkClientThrottle() {
        val now = System.currentTimeMillis()
        if (now - lastRequestAtMs < MIN_REQUEST_INTERVAL_MS) {
            throw IllegalStateException("Lütfen bir sonraki yapay zeka isteği için kısa bir an bekleyin.")
        }
        lastRequestAtMs = now
    }

    private val importSchema = Schema.obj(
        properties = mapOf(
            "fullName" to Schema.string(),
            "email" to Schema.string(),
            "phone" to Schema.string(),
            "city" to Schema.string(),
            "headline" to Schema.string(),
            "linkedinUrl" to Schema.string(),
            "portfolioUrl" to Schema.string(),
            "githubUrl" to Schema.string(),
            "summaryNote" to Schema.string(),
            "skills" to Schema.array(Schema.string()),
            "experiences" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "roleTitle" to Schema.string(),
                        "company" to Schema.string(),
                        "dateRange" to Schema.string(),
                        "location" to Schema.string(),
                        "responsibilities" to Schema.string(),
                        "tools" to Schema.array(Schema.string()),
                        "metrics" to Schema.string()
                    )
                )
            ),
            "projects" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "role" to Schema.string(),
                        "dateRange" to Schema.string(),
                        "description" to Schema.string(),
                        "technologies" to Schema.array(Schema.string()),
                        "impact" to Schema.string(),
                        "linkUrl" to Schema.string()
                    )
                )
            ),
            "educations" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "institution" to Schema.string(),
                        "degreeOrCertificate" to Schema.string(),
                        "fieldOfStudy" to Schema.string(),
                        "dateRange" to Schema.string(),
                        "itemType" to Schema.enumeration(listOf("EDUCATION", "CERTIFICATE")),
                        "details" to Schema.string()
                    )
                )
            )
        )
    )

    private val importModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_PRIMARY,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = importSchema
            }
        )
    }

    private val fitCheckSchema = Schema.obj(
        properties = mapOf(
            "fitScore" to Schema.integer(description = "0 to 100 initial job fit score"),
            "fitSummary" to Schema.string(description = "Short Turkish compatibility summary"),
            "matchingAreas" to Schema.array(Schema.string()),
            "missingCriticalRequirements" to Schema.array(Schema.string())
        )
    )

    private val fitCheckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FAST,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = fitCheckSchema
            }
        )
    }

    private val cvGenerationSchema = Schema.obj(
        properties = mapOf(
            "overallScore" to Schema.integer(),
            "keywordMatchScore" to Schema.integer(),
            "parsabilityStructureScore" to Schema.integer(),
            "roleClarityScore" to Schema.integer(),
            "completenessRecencyScore" to Schema.integer(),
            "matchedKeywords" to Schema.array(Schema.string()),
            "missingKeywords" to Schema.array(Schema.string()),
            "improvementTips" to Schema.array(Schema.string()),
            "cvText" to Schema.string(),
            "coverMessage" to Schema.string(),
            "interviewTips" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(),
                        "answerHint" to Schema.string()
                    )
                )
            )
        )
    )

    private val cvGenerationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_PRIMARY,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = cvGenerationSchema
            }
        )
    }

    private val jobsSchema = Schema.obj(
        properties = mapOf(
            "jobs" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "companyOrSource" to Schema.string(),
                        "workMode" to Schema.string(),
                        "location" to Schema.string(),
                        "matchScore" to Schema.integer(),
                        "matchReason" to Schema.string(),
                        "missingKeywordHint" to Schema.string(),
                        "searchQuery" to Schema.string(),
                        "sourceUrl" to Schema.string()
                    )
                )
            )
        )
    )

    private val jobsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_PRIMARY,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = jobsSchema
            }
        )
    }

    private val advisorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_PRIMARY,
            systemInstruction = content {
                text(
                    "Sen CVRadar'ın samimi, net, stratejik ve gerçekçi Yapay Zeka Kariyer & Eğitim Danışmanısın. " +
                        "Kullanıcının deneyim havuzu, becerileri ve kişisel kariyer notları bağlamında somut iş/rol önerileri, " +
                        "başvuru stratejisi, beceri açığı analizi, eğitim/sertifika tavsiyeleri ve portfolyo proje fikirleri sunarsın. " +
                        "Asla uydurma deneyim önerme. Türkçe (veya kullanıcının yazdığı dilde) doğal ve tam UTF-8 karakterlerle yaz. " +
                        "Yanıtlarını okunaklı paragraflar ve kısa madde işaretleriyle düzenle."
                )
            }
        )
    }

    suspend fun parseCvOrLinkedIn(
        rawText: String,
        pageBitmaps: List<Bitmap> = emptyList()
    ): Result<ImportedCvData> {
        return try {
            checkClientThrottle()
            val promptText = buildString {
                appendLine("Aşağıdaki CV veya LinkedIn profil verisini dikkatle ayrıştır ve yapılandırılmış JSON alanlarına dağıt.")
                appendLine("KURALLAR:")
                appendLine("1. Tüm metinleri tam UTF-8 karakterleriyle (ğ, ü, ş, ı, İ, ö, ç, ä, ö, ü, ß, é, ñ vb.) koru; ASCII'ye çevirme.")
                appendLine("2. Belgede bulunmayan hiçbir deneyim, şirket, tarih, metrik veya sertifika uydurma; bulunmayan alanları boş string bırak.")
                appendLine("3. Teknik ve profesyonel becerileri 'skills' dizisinde tekil başlıklar olarak çıkar.")
                appendLine("4. Eğitim ve sertifikaları 'itemType' olarak EDUCATION veya CERTIFICATE şeklinde ayır.")
                if (rawText.isNotBlank()) {
                    appendLine("\n--- ÇIKARILAN HAM METİN ---\n")
                    appendLine(rawText.take(18000))
                }
            }

            val response = withTimeout(TIMEOUT_MS) {
                if (pageBitmaps.isNotEmpty()) {
                    importModel.generateContent(
                        content {
                            text(promptText)
                            pageBitmaps.take(4).forEach { bmp -> image(bmp) }
                        }
                    )
                } else {
                    importModel.generateContent(promptText)
                }
            }

            val jsonText = response.text ?: throw IllegalStateException("Yapay zeka boş yanıt döndürdü.")
            val root = JSONObject(jsonText)

            val experiences = parseJsonArray(root.optJSONArray("experiences")) { obj ->
                ImportedExperienceDraft(
                    roleTitle = obj.optString("roleTitle"),
                    company = obj.optString("company"),
                    dateRange = obj.optString("dateRange"),
                    location = obj.optString("location"),
                    responsibilities = obj.optString("responsibilities"),
                    tools = parseStringList(obj.optJSONArray("tools")),
                    metrics = obj.optString("metrics")
                )
            }

            val projects = parseJsonArray(root.optJSONArray("projects")) { obj ->
                ImportedProjectDraft(
                    name = obj.optString("name"),
                    role = obj.optString("role"),
                    dateRange = obj.optString("dateRange"),
                    description = obj.optString("description"),
                    technologies = parseStringList(obj.optJSONArray("technologies")),
                    impact = obj.optString("impact"),
                    linkUrl = obj.optString("linkUrl")
                )
            }

            val educations = parseJsonArray(root.optJSONArray("educations")) { obj ->
                ImportedEducationDraft(
                    institution = obj.optString("institution"),
                    degreeOrCertificate = obj.optString("degreeOrCertificate"),
                    fieldOfStudy = obj.optString("fieldOfStudy"),
                    dateRange = obj.optString("dateRange"),
                    itemType = EducationItemType.fromCode(obj.optString("itemType")),
                    details = obj.optString("details")
                )
            }

            Result.success(
                ImportedCvData(
                    fullName = root.optString("fullName"),
                    email = root.optString("email"),
                    phone = root.optString("phone"),
                    city = root.optString("city"),
                    headline = root.optString("headline"),
                    linkedinUrl = root.optString("linkedinUrl"),
                    portfolioUrl = root.optString("portfolioUrl"),
                    githubUrl = root.optString("githubUrl"),
                    summaryNote = root.optString("summaryNote"),
                    skills = parseStringList(root.optJSONArray("skills")),
                    experiences = experiences,
                    projects = projects,
                    educations = educations
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "parseCvOrLinkedIn timed out", e)
            Result.failure(Exception("CV ayrıştırma zaman aşımına uğradı. Lütfen tekrar deneyin."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "parseCvOrLinkedIn failed", e)
            Result.failure(Exception(toFriendlyAiError(e)))
        }
    }

    suspend fun quickJobFitCheck(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        jobPostingText: String,
        targetRole: String
    ): Result<JobFitCheck> {
        return try {
            checkClientThrottle()
            val poolContext = buildExperiencePoolContext(profile, experiences, projects, educations)
            val prompt = buildString {
                appendLine("Kullanıcının deneyim havuzu ile hedef iş ilanını hızlıca kıyasla.")
                appendLine("Yanıt dili Türkçe ve tam UTF-8 olmalıdır.")
                appendLine("Hedef Rol: $targetRole")
                appendLine("\n--- DENEYİM HAVUZU ---\n$poolContext")
                appendLine("\n--- İŞ İLANI ---\n${jobPostingText.take(6000)}")
            }

            val response = withTimeout(TIMEOUT_MS) {
                fitCheckModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("Ön uygunluk kontrolü boş yanıt döndürdü.")
            val root = JSONObject(jsonText)
            Result.success(
                JobFitCheck(
                    fitScore = root.optInt("fitScore", 65).coerceIn(0, 100),
                    fitSummary = root.optString("fitSummary"),
                    matchingAreas = parseStringList(root.optJSONArray("matchingAreas")),
                    missingCriticalRequirements = parseStringList(root.optJSONArray("missingCriticalRequirements"))
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "quickJobFitCheck timed out", e)
            Result.failure(Exception("Ön uygunluk kontrolü zaman aşımına uğradı."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "quickJobFitCheck failed", e)
            Result.failure(Exception(toFriendlyAiError(e)))
        }
    }

    suspend fun generateAtsCv(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        draft: CvDraft
    ): Result<CvGenerationResult> {
        return try {
            checkClientThrottle()
            val languageName = if (draft.language == CvLanguage.CUSTOM) {
                draft.customLanguageName.trim().ifBlank { "English" }
            } else {
                draft.language.label
            }
            val languageCode = if (draft.language == CvLanguage.CUSTOM) {
                languageName.lowercase().take(12)
            } else {
                draft.language.code
            }
            val poolContext = buildExperiencePoolContext(profile, experiences, projects, educations)
            val asciiFlag = draft.plainAsciiMode

            val prompt = buildString {
                appendLine("Sen uzman bir ATS (Applicant Tracking System) CV stratejisti ve kariyer koçusun.")
                appendLine("Aşağıdaki GERÇEK deneyim havuzu kayıtlarını hedef ilanla hizalayarak ATS uyumlu, tek sütunlu bir CV ve 0-100 ATS analizi üret.")
                appendLine()
                appendLine("ZORUNLU KURALLAR:")
                appendLine("1. DİL VE UTF-8 BÜTÜNLÜĞÜ: 'cvText', 'coverMessage' ve 'interviewTips' kesinlikle '$languageName' dilinde olmalıdır. Tüm aksanlı ve özel harfleri (ğ, ü, ş, ı, İ, ö, ç, ä, ß, é, ñ vb.) tam UTF-8 olarak koru.")
                appendLine("2. SIFIR UYDURMA BİLGİ: Kullanıcının havuzunda olmayan hiçbir şirket, tarih, pozisyon, sertifika, diploma veya sayısal metrik uydurma. Yalnızca mevcut deneyimleri hedef pozisyon ve '${draft.focusMode.labelTr}' odağına göre yeniden ifade et ve vurgula.")
                appendLine("3. TEK SÜTUNLU ATS FORMATI ('cvText'):")
                appendLine("   - İlk satır: Adayın tam adı")
                appendLine("   - İkinci satır: Şehir | E-posta | Telefon | LinkedIn | GitHub (yalnızca dolu olanlar)")
                appendLine("   - Standart BÜYÜK HARF bölüm başlıkları (seçilen '$languageName' diline uygun; örn: ${draft.language.summaryHeading}, ${draft.language.experienceHeading}, ${draft.language.projectsHeading}, ${draft.language.educationHeading}, ${draft.language.skillsHeading})")
                appendLine("   - Deneyim/proje başlıkları 'Rol | Şirket | Tarih' formatında ve altında '• ' ile başlayan etki odaklı maddeler.")
                appendLine("4. ATS ANALİZİ: 'matchedKeywords', 'missingKeywords' ve 'improvementTips' alanlarını net ve uygulanabilir doldur (analiz ipuçları Türkçe olsun).")
                appendLine("5. KISA BAŞVURU MESAJI ('coverMessage'): Seçilen '$languageName' dilinde 3-4 cümlelik doğrudan gönderilebilir kısa ön yazı.")
                appendLine("6. MÜLAKAT HAZIRLIĞI ('interviewTips'): Seçilen '$languageName' dilinde 3 adet CV'ye dayalı mülakat sorusu ve yanıt ipucu.")
                appendLine()
                appendLine("Hedef Pozisyon: ${draft.targetRole}")
                appendLine("Hedef Seviye: ${draft.targetLevel}")
                appendLine("Odak Modu: ${draft.focusMode.labelTr} (${draft.focusMode.descriptionTr})")
                appendLine("\n--- KİŞİSEL BİLGİLER & DENEYİM HAVUZU ---\n$poolContext")
                appendLine("\n--- HEDEF İŞ İLANI ---\n${draft.jobPostingText.take(7000)}")
            }

            val response = withTimeout(TIMEOUT_MS) {
                cvGenerationModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("CV üretimi boş yanıt döndürdü.")
            val root = JSONObject(jsonText)

            val rawCvText = root.optString("cvText")
            val rawCover = root.optString("coverMessage")
            val formattedCv = TextEncodingUtil.formatOutput(rawCvText, asciiFlag)
            val formattedCover = TextEncodingUtil.formatOutput(rawCover, asciiFlag)

            val interviewTips = parseJsonArray(root.optJSONArray("interviewTips")) { obj ->
                InterviewPrepTip(
                    question = TextEncodingUtil.formatOutput(obj.optString("question"), asciiFlag),
                    answerHint = TextEncodingUtil.formatOutput(obj.optString("answerHint"), asciiFlag)
                )
            }

            val breakdown = AtsScoreBreakdown(
                overallScore = root.optInt("overallScore", 75).coerceIn(0, 100),
                keywordMatchScore = root.optInt("keywordMatchScore", 75).coerceIn(0, 100),
                parsabilityStructureScore = root.optInt("parsabilityStructureScore", 88).coerceIn(0, 100),
                roleClarityScore = root.optInt("roleClarityScore", 76).coerceIn(0, 100),
                completenessRecencyScore = root.optInt("completenessRecencyScore", 78).coerceIn(0, 100)
            )

            Result.success(
                CvGenerationResult(
                    targetRole = draft.targetRole,
                    targetLevel = draft.targetLevel,
                    languageCode = languageCode,
                    languageLabel = languageName,
                    focusMode = draft.focusMode,
                    breakdown = breakdown,
                    matchedKeywords = parseStringList(root.optJSONArray("matchedKeywords")),
                    missingKeywords = parseStringList(root.optJSONArray("missingKeywords")),
                    improvementTips = parseStringList(root.optJSONArray("improvementTips")),
                    cvText = formattedCv,
                    coverMessage = formattedCover,
                    interviewTips = interviewTips,
                    jobPostingSnippet = draft.jobPostingText.trim().take(280)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "generateAtsCv timed out", e)
            Result.failure(Exception("ATS CV üretimi zaman aşımına uğradı. Lütfen tekrar deneyin."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateAtsCv failed", e)
            Result.failure(Exception(toFriendlyAiError(e)))
        }
    }

    suspend fun recommendJobs(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        openFeedJobs: List<OpenFeedJob> = emptyList()
    ): Result<List<JobRecommendation>> {
        return try {
            checkClientThrottle()
            val poolContext = buildExperiencePoolContext(profile, experiences, projects, educations)
            val openFeedContext = if (openFeedJobs.isEmpty()) {
                "Şu anda canlı açık besleme ilanı alınamadı; kullanıcının deneyim havuzuna göre gerçekçi rol önerileri ve arama sorguları üret."
            } else {
                buildString {
                    appendLine("Aşağıda açık/ücretsiz iş beslemelerinden (Remotive / Arbeitnow) çekilen güncel ilanlar var.")
                    appendLine("En uygun olanları önceliklendir ve 'sourceUrl' alanına doğrudan bu ilanların URL'sini yaz; diğerleri için 'searchQuery' üret.")
                    openFeedJobs.forEachIndexed { idx, job ->
                        appendLine("${idx + 1}. ${job.title} @ ${job.company} [${job.sourceName}] | ${job.workMode} | ${job.location} | Etiketler: ${job.tags.joinToString(", ")} | URL: ${job.url}")
                    }
                }
            }

            val prompt = buildString {
                appendLine("Kullanıcının deneyim havuzu, becerileri, şehri (${profile.city}) ve çalışma tercihine (${profile.workPreference}) göre en uygun 6 iş rolü/ilanı önerisi üret.")
                appendLine("Her öneride:")
                appendLine("- 'title': Somut pozisyon başlığı")
                appendLine("- 'companyOrSource': Kurum adı veya sektör/kaynak (örn. 'Şirket Adı • Remotive' veya 'Finans & Ürün Ekipleri • LinkedIn')")
                appendLine("- 'workMode': Çalışma şekli (Uzaktan / Hibrit / Tam Zamanlı / Yarı Zamanlı)")
                appendLine("- 'location': Şehir, bölge veya Uzaktan")
                appendLine("- 'matchScore': 0-100 uyum puanı")
                appendLine("- 'matchReason': Deneyim havuzundaki hangi beceri, proje veya deneyimle neden örtüştüğünü açıklayan kısa, net Türkçe gerekçe")
                appendLine("- 'missingKeywordHint': Başvuru öncesi CV'de güçlendirilmesi gereken 1-2 kritik eksik anahtar kelime ipucu")
                appendLine("- 'searchQuery': LinkedIn/kariyer araması için anahtar kelimeler")
                appendLine("- 'sourceUrl': Açık beslemeden seçildiyse birebir ilan URL'si (aksi halde boş bırak)")
                appendLine("\n--- DENEYİM HAVUZU ---\n$poolContext")
                appendLine("\n--- AÇIK İŞ BESLEMESİ ---\n$openFeedContext")
            }

            val response = withTimeout(TIMEOUT_MS) {
                jobsModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("İş önerileri alınamadı.")
            val root = JSONObject(jsonText)
            val jobs = parseJsonArray(root.optJSONArray("jobs")) { obj ->
                val title = obj.optString("title").trim()
                val searchQuery = obj.optString("searchQuery").ifBlank { title }
                val rawSourceUrl = obj.optString("sourceUrl").trim()
                val safeUrl = OpenJobFeedClient.ensureSafeJobUrl(rawSourceUrl, searchQuery)
                JobRecommendation(
                    userId = profile.userId,
                    title = title.take(150),
                    companyOrSource = obj.optString("companyOrSource").ifBlank { "LinkedIn İş Arama" }.take(120),
                    workMode = obj.optString("workMode").ifBlank { "Hibrit" }.take(60),
                    location = obj.optString("location").ifBlank { profile.city.ifBlank { "Türkiye / Uzaktan" } }.take(100),
                    matchScore = obj.optInt("matchScore", 75).coerceIn(0, 100).toLong(),
                    matchReason = obj.optString("matchReason").take(1000),
                    missingKeywordHint = obj.optString("missingKeywordHint").take(500),
                    applyOrSearchUrl = safeUrl.take(500)
                )
            }
            Result.success(jobs)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "recommendJobs timed out", e)
            Result.failure(Exception("İş önerileri alınırken zaman aşımı oluştu."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "recommendJobs failed", e)
            Result.failure(Exception(toFriendlyAiError(e)))
        }
    }

    fun streamCareerAdvice(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        notes: List<CareerNote>,
        history: List<ChatMessage>,
        userMessage: String
    ): Flow<String> = flow {
        checkClientThrottle()
        val poolContext = buildExperiencePoolContext(profile, experiences, projects, educations)
        val notesContext = if (notes.isEmpty()) {
            "Henüz kişisel kariyer notu yok."
        } else {
            notes.joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        }

        val chatHistory = buildList {
            add(
                content("user") {
                    text(
                        "Kullanıcı bağlamım (Deneyim Havuzu ve Notlarım):\n" +
                            "$poolContext\n\nKişisel Notlarım:\n$notesContext"
                    )
                }
            )
            add(
                content("model") {
                    text("Deneyim havuzunu ve kariyer notlarını inceledim. Sorularına göre sana özel strateji ve eğitim önerileri sunmaya hazırım.")
                }
            )
            history.takeLast(12).forEach { msg ->
                val role = if (ChatSender.fromCode(msg.sender) == ChatSender.USER) "user" else "model"
                add(content(role) { text(msg.text) })
            }
        }

        val chat = advisorModel.startChat(history = chatHistory)
        val accumulated = StringBuilder()
        withTimeout(TIMEOUT_MS) {
            chat.sendMessageStream(userMessage).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Danışmandan yanıt alınamadı.")
        }
    }

    private fun buildExperiencePoolContext(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>
    ): String = buildString {
        appendLine("Ad Soyad: ${profile.fullName}")
        if (profile.headline.isNotBlank()) appendLine("Unvan/Meslek: ${profile.headline}")
        if (profile.city.isNotBlank()) appendLine("Şehir: ${profile.city}")
        if (profile.email.isNotBlank()) appendLine("E-posta: ${profile.email}")
        if (profile.phone.isNotBlank()) appendLine("Telefon: ${profile.phone}")
        if (profile.linkedinUrl.isNotBlank()) appendLine("LinkedIn: ${profile.linkedinUrl}")
        if (profile.githubUrl.isNotBlank()) appendLine("GitHub: ${profile.githubUrl}")
        if (profile.portfolioUrl.isNotBlank()) appendLine("Portfolyo: ${profile.portfolioUrl}")
        appendLine("Çalışma Tercihi: ${profile.workPreference}")
        if (profile.summaryNote.isNotBlank()) appendLine("Özet Not: ${profile.summaryNote}")
        if (profile.skills.isNotEmpty()) appendLine("Beceriler & Araçlar: ${profile.skills.joinToString(", ")}")

        appendLine("\nİş Deneyimleri (${experiences.size}):")
        if (experiences.isEmpty()) {
            appendLine("- Henüz iş deneyimi eklenmedi.")
        } else {
            experiences.forEach { exp ->
                appendLine("- ${exp.roleTitle} @ ${exp.company} (${exp.dateRange}) [${exp.location}]")
                if (exp.responsibilities.isNotBlank()) appendLine("  Sorumluluklar: ${exp.responsibilities}")
                if (exp.tools.isNotEmpty()) appendLine("  Araçlar: ${exp.tools.joinToString(", ")}")
                if (exp.metrics.isNotBlank()) appendLine("  Çıktılar/Metrikler: ${exp.metrics}")
            }
        }

        appendLine("\nProjeler (${projects.size}):")
        projects.forEach { proj ->
            appendLine("- ${proj.name} (${proj.role}, ${proj.dateRange})")
            if (proj.description.isNotBlank()) appendLine("  Açıklama: ${proj.description}")
            if (proj.technologies.isNotEmpty()) appendLine("  Teknolojiler: ${proj.technologies.joinToString(", ")}")
            if (proj.impact.isNotBlank()) appendLine("  Etki: ${proj.impact}")
        }

        appendLine("\nEğitim & Sertifikalar (${educations.size}):")
        educations.forEach { edu ->
            appendLine("- [${edu.itemType}] ${edu.degreeOrCertificate} - ${edu.institution} (${edu.dateRange}) ${edu.fieldOfStudy}")
            if (edu.details.isNotBlank()) appendLine("  Detay: ${edu.details}")
        }
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length())
            .mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
    }

    private inline fun <T> parseJsonArray(arr: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        val result = mutableListOf<T>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(mapper(obj))
        }
        return result
    }

    fun toFriendlyAiError(e: Throwable): String {
        val raw = e.localizedMessage ?: e.toString()
        return when {
            raw.contains("403") || raw.contains("AppCheck", ignoreCase = true) ->
                "AI servis doğrulaması tamamlanamadı. Lütfen internet bağlantınızı kontrol edip tekrar deneyin."
            raw.contains("quota", ignoreCase = true) || raw.contains("429") ->
                "AI ücretsiz kullanım yoğunluğu nedeniyle kısa bir bekleme gerekiyor. Birkaç saniye sonra tekrar deneyin."
            else -> raw
        }
    }
}
