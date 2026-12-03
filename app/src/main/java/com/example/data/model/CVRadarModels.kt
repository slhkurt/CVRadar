package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.serialization.Serializable

enum class WorkPreference(val code: String, val labelTr: String) {
    REMOTE("REMOTE", "Uzaktan"),
    HYBRID("HYBRID", "Hibrit"),
    FULL_TIME("FULL_TIME", "Tam Zamanlı"),
    PART_TIME("PART_TIME", "Yarı Zamanlı"),
    ANY("ANY", "Fark Etmez");

    companion object {
        fun fromCode(raw: String?): WorkPreference =
            entries.firstOrNull { it.name == raw } ?: HYBRID
    }
}

enum class CvLanguage(
    val code: String,
    val label: String,
    val summaryHeading: String,
    val experienceHeading: String,
    val projectsHeading: String,
    val educationHeading: String,
    val skillsHeading: String
) {
    TURKISH("tr", "Türkçe", "PROFESYONEL ÖZET", "İŞ DENEYİMİ", "PROJELER", "EĞİTİM VE SERTİFİKALAR", "YETKİNLİKLER VE ARAÇLAR"),
    ENGLISH("en", "English", "PROFESSIONAL SUMMARY", "WORK EXPERIENCE", "PROJECTS", "EDUCATION & CERTIFICATIONS", "SKILLS & TOOLS"),
    GERMAN("de", "Deutsch", "BERUFSPROFIL", "BERUFSERFAHRUNG", "PROJEKTE", "AUSBILDUNG & ZERTIFIKATE", "KENNTNISSE & TOOLS"),
    FRENCH("fr", "Français", "PROFIL PROFESSIONNEL", "EXPÉRIENCE PROFESSIONNELLE", "PROJETS", "FORMATION & CERTIFICATIONS", "COMPÉTENCES & OUTILS"),
    SPANISH("es", "Español", "RESUMEN PROFESIONAL", "EXPERIENCIA LABORAL", "PROYECTOS", "EDUCACIÓN Y CERTIFICACIONES", "HABILIDADES Y HERRAMIENTAS"),
    CUSTOM("custom", "Özel Dil", "SUMMARY", "EXPERIENCE", "PROJECTS", "EDUCATION", "SKILLS");

    companion object {
        fun fromCode(code: String?): CvLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TURKISH
    }
}

enum class FocusMode(val code: String, val labelTr: String, val descriptionTr: String) {
    BALANCED("BALANCED", "Dengeli", "Deneyim, teknik beceri ve etkiyi dengeli vurgular."),
    TECHNICAL("TECHNICAL", "Teknik & Araç Odaklı", "Teknoloji yığını, mimari ve araçları öne çıkarır."),
    IMPACT("IMPACT", "Etki & Sonuç Odaklı", "Ölçülebilir başarılar, metrikler ve iş çıktısına odaklanır."),
    LEADERSHIP("LEADERSHIP", "Yönetim & Süreç Odaklı", "Ekip liderliği, koordinasyon ve süreç yönetimini vurgular.");

    companion object {
        fun fromCode(raw: String?): FocusMode =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class EducationItemType(val labelTr: String) {
    EDUCATION("Eğitim"),
    CERTIFICATE("Sertifika");

    companion object {
        fun fromCode(raw: String?): EducationItemType =
            entries.firstOrNull { it.name == raw } ?: EDUCATION
    }
}

enum class CareerNoteCategory(val labelTr: String) {
    APPLICATION("Başvuru"),
    LEARNING("Eğitim"),
    GOAL("Hedef"),
    GENERAL("Genel");

    companion object {
        fun fromCode(raw: String?): CareerNoteCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class ChatSender {
    USER,
    ASSISTANT;

    companion object {
        fun fromCode(raw: String?): ChatSender =
            entries.firstOrNull { it.name == raw } ?: ASSISTANT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val documentId: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val city: String = "",
    val headline: String = "",
    val workPreference: String = WorkPreference.HYBRID.name,
    val linkedinUrl: String = "",
    val portfolioUrl: String = "",
    val githubUrl: String = "",
    val summaryNote: String = "",
    val skills: List<String> = emptyList(),
    val asciiModeEnabled: Boolean = false,
    val freeAiMessagesUsed: Long = 0L,
    val chatUnlockExpiresAtEpochMs: Long = 0L,
    val adProgressCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExperienceItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roleTitle: String = "",
    val company: String = "",
    val dateRange: String = "",
    val location: String = "",
    val responsibilities: String = "",
    val tools: List<String> = emptyList(),
    val metrics: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val role: String = "",
    val dateRange: String = "",
    val description: String = "",
    val technologies: List<String> = emptyList(),
    val impact: String = "",
    val linkUrl: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EducationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val institution: String = "",
    val degreeOrCertificate: String = "",
    val fieldOfStudy: String = "",
    val dateRange: String = "",
    val itemType: String = EducationItemType.EDUCATION.name,
    val details: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareerNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = CareerNoteCategory.GENERAL.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = ChatSender.ASSISTANT.name,
    val text: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobRecommendation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val companyOrSource: String = "",
    val workMode: String = "",
    val location: String = "",
    val matchScore: Long = 0L,
    val matchReason: String = "",
    val missingKeywordHint: String = "",
    val applyOrSearchUrl: String = "",
    val createdAt: Timestamp? = null
)

@Serializable
data class InterviewPrepTip(
    val question: String = "",
    val answerHint: String = ""
)

@Serializable
data class AtsScoreBreakdown(
    val overallScore: Int = 0,
    val keywordMatchScore: Int = 0,
    val parsabilityStructureScore: Int = 0,
    val roleClarityScore: Int = 0,
    val completenessRecencyScore: Int = 0
)

data class CvDraft(
    val targetRole: String = "",
    val targetLevel: String = "Mid / Senior",
    val jobPostingText: String = "",
    val language: CvLanguage = CvLanguage.TURKISH,
    val customLanguageName: String = "",
    val focusMode: FocusMode = FocusMode.BALANCED,
    val plainAsciiMode: Boolean = false
)

data class JobFitCheck(
    val fitScore: Int = 0,
    val fitSummary: String = "",
    val matchingAreas: List<String> = emptyList(),
    val missingCriticalRequirements: List<String> = emptyList()
)

data class CvGenerationResult(
    val versionId: String = "",
    val targetRole: String = "",
    val targetLevel: String = "",
    val languageCode: String = "tr",
    val languageLabel: String = "Türkçe",
    val focusMode: FocusMode = FocusMode.BALANCED,
    val breakdown: AtsScoreBreakdown = AtsScoreBreakdown(),
    val matchedKeywords: List<String> = emptyList(),
    val missingKeywords: List<String> = emptyList(),
    val improvementTips: List<String> = emptyList(),
    val cvText: String = "",
    val coverMessage: String = "",
    val interviewTips: List<InterviewPrepTip> = emptyList(),
    val jobPostingSnippet: String = ""
)

@Keep
@IgnoreExtraProperties
data class CvVersionSummary(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetRole: String = "",
    val targetLevel: String = "",
    val languageCode: String = "tr",
    val languageLabel: String = "Türkçe",
    val focusMode: String = FocusMode.BALANCED.name,
    val atsScore: Long = 0L,
    val keywordScore: Long = 0L,
    val structureScore: Long = 0L,
    val roleClarityScore: Long = 0L,
    val completenessScore: Long = 0L,
    val cvText: String = "",
    val coverMessage: String = "",
    val matchedKeywords: List<String> = emptyList(),
    val missingKeywords: List<String> = emptyList(),
    val improvementTips: List<String> = emptyList(),
    val interviewTipsJson: String = "[]",
    val jobPostingSnippet: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class ChatSessionQuota(
    val freeMessagesTotal: Int = FREE_MESSAGES_DEFAULT,
    val freeMessagesUsed: Int = 0,
    val unlockExpiresAtEpochMs: Long = 0L,
    val adProgressCount: Int = 0,
    val remainingSeconds: Long = 0L,
    val requiredAdsForChat: Int = REQUIRED_ADS_FOR_CHAT
) {
    companion object {
        const val FREE_MESSAGES_DEFAULT = 5
        const val REQUIRED_ADS_FOR_CHAT = 2
        const val CHAT_UNLOCK_DURATION_MS = 1_800_000L // 30 minutes
        const val CHAT_UNLOCK_DURATION_SECONDS = 1_800L // 30 minutes
    }

    val freeMessagesRemaining: Int
        get() = (freeMessagesTotal - freeMessagesUsed).coerceAtLeast(0)

    val isTimedUnlockActive: Boolean
        get() = remainingSeconds > 0L

    val canSendMessage: Boolean
        get() = isTimedUnlockActive || freeMessagesRemaining > 0

    val adsRemainingForUnlock: Int
        get() = (requiredAdsForChat - adProgressCount).coerceIn(0, requiredAdsForChat)

    val formattedRemainingTime: String
        get() {
            val safeSeconds = remainingSeconds.coerceAtLeast(0L)
            val minutes = safeSeconds / 60L
            val seconds = safeSeconds % 60L
            return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
        }
}

data class ImportedExperienceDraft(
    val roleTitle: String = "",
    val company: String = "",
    val dateRange: String = "",
    val location: String = "",
    val responsibilities: String = "",
    val tools: List<String> = emptyList(),
    val metrics: String = ""
)

data class ImportedProjectDraft(
    val name: String = "",
    val role: String = "",
    val dateRange: String = "",
    val description: String = "",
    val technologies: List<String> = emptyList(),
    val impact: String = "",
    val linkUrl: String = ""
)

data class ImportedEducationDraft(
    val institution: String = "",
    val degreeOrCertificate: String = "",
    val fieldOfStudy: String = "",
    val dateRange: String = "",
    val itemType: EducationItemType = EducationItemType.EDUCATION,
    val details: String = ""
)

data class ImportedCvData(
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val city: String = "",
    val headline: String = "",
    val linkedinUrl: String = "",
    val portfolioUrl: String = "",
    val githubUrl: String = "",
    val summaryNote: String = "",
    val skills: List<String> = emptyList(),
    val experiences: List<ImportedExperienceDraft> = emptyList(),
    val projects: List<ImportedProjectDraft> = emptyList(),
    val educations: List<ImportedEducationDraft> = emptyList()
)

object TextEncodingUtil {
    private val asciiMap = mapOf(
        'ç' to 'c', 'Ç' to 'C',
        'ğ' to 'g', 'Ğ' to 'G',
        'ı' to 'i', 'İ' to 'I',
        'ö' to 'o', 'Ö' to 'O',
        'ş' to 's', 'Ş' to 'S',
        'ü' to 'u', 'Ü' to 'U',
        'ä' to 'a', 'Ä' to 'A',
        'ß' to 's',
        'é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e',
        'É' to 'E', 'È' to 'E', 'Ê' to 'E',
        'à' to 'a', 'á' to 'a', 'â' to 'a', 'Á' to 'A', 'À' to 'A',
        'ñ' to 'n', 'Ñ' to 'N',
        'í' to 'i', 'Í' to 'I',
        'ó' to 'o', 'Ó' to 'O',
        'ú' to 'u', 'Ú' to 'U'
    )

    fun formatOutput(text: String, plainAsciiMode: Boolean): String {
        if (!plainAsciiMode) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(asciiMap[ch] ?: ch)
        }
        return sb.toString()
    }

    fun normalizeLinkedInUrl(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            lower.contains("linkedin.com/") -> "https://$trimmed"
            else -> trimmed
        }
    }

    fun isValidLinkedInUrl(url: String): Boolean {
        val normalized = normalizeLinkedInUrl(url)
        if (normalized.isEmpty()) return true
        val lower = normalized.lowercase()
        return (lower.startsWith("https://") || lower.startsWith("http://")) &&
            lower.contains("linkedin.com/")
    }
}
