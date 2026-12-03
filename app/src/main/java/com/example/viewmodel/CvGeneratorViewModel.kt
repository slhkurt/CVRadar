package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AtsScoreBreakdown
import com.example.data.model.CvDraft
import com.example.data.model.CvGenerationResult
import com.example.data.model.CvLanguage
import com.example.data.model.CvVersionSummary
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.FocusMode
import com.example.data.model.InterviewPrepTip
import com.example.data.model.JobFitCheck
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.repository.AiRepository
import com.example.data.repository.ProfileRepository
import com.example.util.pdf.AtsPdfGenerator
import com.example.util.pdf.PdfExportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

sealed interface FitCheckUiState {
    data object Idle : FitCheckUiState
    data object Loading : FitCheckUiState
    data class Success(val check: JobFitCheck) : FitCheckUiState
    data class Error(val message: String) : FitCheckUiState
}

sealed interface CvGenUiState {
    data object Idle : CvGenUiState
    data object Generating : CvGenUiState
    data class Success(val result: CvGenerationResult) : CvGenUiState
    data class Error(val message: String) : CvGenUiState
}

sealed interface PdfExportUiState {
    data object Idle : PdfExportUiState
    data object WaitingForAd : PdfExportUiState
    data object GeneratingPdf : PdfExportUiState
    data class Saved(val export: PdfExportResult) : PdfExportUiState
    data class InfoOrError(val message: String) : PdfExportUiState
}

class CvGeneratorViewModel(
    private val aiRepository: AiRepository,
    private val profileRepository: ProfileRepository,
    private val currentUserId: String
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _draft = MutableStateFlow(CvDraft())
    val draft: StateFlow<CvDraft> = _draft.asStateFlow()

    private val _fitCheckState = MutableStateFlow<FitCheckUiState>(FitCheckUiState.Idle)
    val fitCheckState: StateFlow<FitCheckUiState> = _fitCheckState.asStateFlow()

    private val _genState = MutableStateFlow<CvGenUiState>(CvGenUiState.Idle)
    val genState: StateFlow<CvGenUiState> = _genState.asStateFlow()

    private val _pdfExportState = MutableStateFlow<PdfExportUiState>(PdfExportUiState.Idle)
    val pdfExportState: StateFlow<PdfExportUiState> = _pdfExportState.asStateFlow()

    fun updateTargetRole(role: String) {
        _draft.update { it.copy(targetRole = role) }
    }

    fun updateTargetLevel(level: String) {
        _draft.update { it.copy(targetLevel = level) }
    }

    fun updateJobPostingText(text: String) {
        _draft.update { it.copy(jobPostingText = text) }
    }

    fun updateLanguage(language: CvLanguage) {
        _draft.update { it.copy(language = language) }
    }

    fun updateCustomLanguage(name: String) {
        _draft.update { it.copy(customLanguageName = name) }
    }

    fun updateFocusMode(mode: FocusMode) {
        _draft.update { it.copy(focusMode = mode) }
    }

    fun updatePlainAsciiMode(enabled: Boolean) {
        _draft.update { it.copy(plainAsciiMode = enabled) }
    }

    fun runQuickFitCheck(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>
    ) {
        val currentDraft = _draft.value
        if (currentDraft.jobPostingText.trim().length < 20) {
            _fitCheckState.value = FitCheckUiState.Error("Ön uygunluk kontrolü için iş ilanı metnini yapıştırın.")
            return
        }
        viewModelScope.launch {
            _fitCheckState.value = FitCheckUiState.Loading
            val res = aiRepository.quickJobFitCheck(
                profile = profile,
                experiences = experiences,
                projects = projects,
                educations = educations,
                jobPostingText = currentDraft.jobPostingText,
                targetRole = currentDraft.targetRole.ifBlank { profile.headline.ifBlank { "Hedef Pozisyon" } }
            )
            res.fold(
                onSuccess = { _fitCheckState.value = FitCheckUiState.Success(it) },
                onFailure = { _fitCheckState.value = FitCheckUiState.Error(it.localizedMessage ?: "Kontrol başarısız.") }
            )
        }
    }

    fun generateAtsCv(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        onGenerated: () -> Unit
    ) {
        val currentDraft = _draft.value
        if (currentDraft.targetRole.isBlank()) {
            _genState.value = CvGenUiState.Error("Lütfen hedef pozisyon adını girin.")
            return
        }
        if (currentDraft.jobPostingText.trim().length < 20) {
            _genState.value = CvGenUiState.Error("Lütfen eşleştirme yapılacak iş ilanı metnini yapıştırın.")
            return
        }
        if (experiences.isEmpty() && projects.isEmpty() && educations.isEmpty() && profile.skills.isEmpty()) {
            _genState.value = CvGenUiState.Error("CV üretmek için önce Deneyim Havuzunuza en az bir deneyim, proje, eğitim veya beceri ekleyin.")
            return
        }

        viewModelScope.launch {
            _genState.value = CvGenUiState.Generating
            _pdfExportState.value = PdfExportUiState.Idle
            val finalDraft = currentDraft.copy(plainAsciiMode = currentDraft.plainAsciiMode || profile.asciiModeEnabled)
            val result = aiRepository.generateAtsCv(
                profile = profile,
                experiences = experiences,
                projects = projects,
                educations = educations,
                draft = finalDraft
            )
            result.fold(
                onSuccess = { generated ->
                    val savedId = profileRepository.saveCvVersion(currentUserId, generated).getOrDefault("")
                    _genState.value = CvGenUiState.Success(generated.copy(versionId = savedId))
                    onGenerated()
                },
                onFailure = { err ->
                    _genState.value = CvGenUiState.Error(err.localizedMessage ?: "ATS CV üretilemedi.")
                }
            )
        }
    }

    fun openSavedVersion(version: CvVersionSummary) {
        val tips = runCatching {
            json.decodeFromString<List<InterviewPrepTip>>(version.interviewTipsJson)
        }.getOrDefault(emptyList())

        val result = CvGenerationResult(
            versionId = version.id,
            targetRole = version.targetRole,
            targetLevel = version.targetLevel,
            languageCode = version.languageCode,
            languageLabel = version.languageLabel,
            focusMode = FocusMode.fromCode(version.focusMode),
            breakdown = AtsScoreBreakdown(
                overallScore = version.atsScore.toInt(),
                keywordMatchScore = version.keywordScore.toInt(),
                parsabilityStructureScore = version.structureScore.toInt(),
                roleClarityScore = version.roleClarityScore.toInt(),
                completenessRecencyScore = version.completenessScore.toInt()
            ),
            matchedKeywords = version.matchedKeywords,
            missingKeywords = version.missingKeywords,
            improvementTips = version.improvementTips,
            cvText = version.cvText,
            coverMessage = version.coverMessage,
            interviewTips = tips,
            jobPostingSnippet = version.jobPostingSnippet
        )
        _pdfExportState.value = PdfExportUiState.Idle
        _genState.value = CvGenUiState.Success(result)
    }

    fun setWaitingForAd() {
        _pdfExportState.value = PdfExportUiState.WaitingForAd
    }

    fun setPdfAdCancelled() {
        _pdfExportState.value = PdfExportUiState.InfoOrError(
            "Reklam sonuna kadar izlenmediği için PDF indirme başlatılmadı."
        )
    }

    fun setPdfError(message: String) {
        _pdfExportState.value = PdfExportUiState.InfoOrError(message)
    }

    fun clearPdfInfoMessage() {
        if (_pdfExportState.value is PdfExportUiState.InfoOrError) {
            _pdfExportState.value = PdfExportUiState.Idle
        }
    }

    fun exportPdfNow(generator: AtsPdfGenerator, candidateName: String) {
        val currentResult = (_genState.value as? CvGenUiState.Success)?.result ?: return
        viewModelScope.launch {
            _pdfExportState.value = PdfExportUiState.GeneratingPdf
            val exportRes = generator.generateAndSaveToDownloads(
                cvText = currentResult.cvText,
                candidateName = candidateName,
                targetRole = currentResult.targetRole
            )
            exportRes.fold(
                onSuccess = { exported ->
                    _pdfExportState.value = PdfExportUiState.Saved(exported)
                },
                onFailure = { err ->
                    _pdfExportState.value = PdfExportUiState.InfoOrError(
                        err.localizedMessage ?: "PDF oluşturulurken bir hata oluştu."
                    )
                }
            )
        }
    }
}
