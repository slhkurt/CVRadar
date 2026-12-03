package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ImportedCvData
import com.example.data.model.UserProfile
import com.example.data.repository.AiRepository
import com.example.data.repository.ProfileRepository
import com.example.util.parser.DocumentTextExtractor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data class Parsing(val sourceLabel: String) : ImportUiState
    data class Preview(val data: ImportedCvData, val sourceLabel: String) : ImportUiState
    data object Saving : ImportUiState
    data object ImportedSuccess : ImportUiState
    data class Error(val message: String) : ImportUiState
}

class ImportCvViewModel(
    private val aiRepository: AiRepository,
    private val profileRepository: ProfileRepository,
    private val extractor: DocumentTextExtractor,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    private val _pastedText = MutableStateFlow("")
    val pastedText: StateFlow<String> = _pastedText.asStateFlow()

    fun updatePastedText(text: String) {
        _pastedText.value = text
    }

    fun resetState() {
        _uiState.value = ImportUiState.Idle
    }

    fun importFromDocumentUri(uri: Uri, sourceHint: String = "Belge") {
        viewModelScope.launch {
            _uiState.value = ImportUiState.Parsing("$sourceHint okunuyor ve yapay zeka ile ayrıştırılıyor...")
            val extracted = extractor.extractFromUri(uri)
            extracted.fold(
                onSuccess = { doc ->
                    val aiResult = aiRepository.parseCvOrLinkedIn(
                        rawText = doc.extractedText,
                        pageBitmaps = doc.pageBitmaps
                    )
                    aiResult.fold(
                        onSuccess = { parsed ->
                            _uiState.value = ImportUiState.Preview(parsed, doc.fileName)
                        },
                        onFailure = { err ->
                            _uiState.value = ImportUiState.Error(
                                err.localizedMessage ?: "Belge yapay zeka ile ayrıştırılamadı."
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.value = ImportUiState.Error(
                        err.localizedMessage ?: "Dosya açılamadı veya okunamadı."
                    )
                }
            )
        }
    }

    fun parsePastedLinkedInOrCvText() {
        val raw = _pastedText.value.trim()
        if (raw.length < 30) {
            _uiState.value = ImportUiState.Error("Lütfen ayrıştırmak için en az birkaç satır CV veya LinkedIn profil metni yapıştırın.")
            return
        }
        viewModelScope.launch {
            _uiState.value = ImportUiState.Parsing("Yapıştırılan profil/CV metni ayrıştırılıyor...")
            val aiResult = aiRepository.parseCvOrLinkedIn(rawText = raw)
            aiResult.fold(
                onSuccess = { parsed ->
                    _uiState.value = ImportUiState.Preview(parsed, "Yapıştırılan Metin")
                },
                onFailure = { err ->
                    _uiState.value = ImportUiState.Error(
                        err.localizedMessage ?: "Metin ayrıştırılamadı."
                    )
                }
            )
        }
    }

    fun updatePreviewData(updated: ImportedCvData) {
        val current = _uiState.value
        if (current is ImportUiState.Preview) {
            _uiState.value = current.copy(data = updated)
        }
    }

    fun commitToExperiencePool(currentProfile: UserProfile?, onComplete: () -> Unit) {
        val current = _uiState.value as? ImportUiState.Preview ?: return
        viewModelScope.launch {
            _uiState.value = ImportUiState.Saving
            val result = profileRepository.importExtractedDataToPool(
                userId = currentUserId,
                currentProfile = currentProfile,
                imported = current.data
            )
            result.fold(
                onSuccess = {
                    _uiState.value = ImportUiState.ImportedSuccess
                    onComplete()
                },
                onFailure = { err ->
                    _uiState.value = ImportUiState.Error(
                        err.localizedMessage ?: "Veriler deneyim havuzuna kaydedilemedi."
                    )
                }
            )
        }
    }
}
