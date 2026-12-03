package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CvVersionSummary
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.ProjectItem
import com.example.data.model.TextEncodingUtil
import com.example.data.model.UserProfile
import com.example.data.repository.ProfileRepository
import com.example.util.firebase.UiState
import com.example.util.firebase.toUserFriendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: ProfileRepository,
    private val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String
) : ViewModel() {

    companion object {
        private const val TAG = "ProfileViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(
                userId = currentUserId,
                defaultName = initialDisplayName,
                defaultEmail = initialEmail
            )
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(errorFallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, errorFallback, rootError)
                emit(UiState.Error(rootError.toUserFriendlyFirestoreMessage()))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map { it ?: UserProfile(userId = currentUserId, fullName = initialDisplayName, email = initialEmail) }
        .toUiStateFlow("Profil yüklenemedi")

    val experiencesState: StateFlow<UiState<List<ExperienceItem>>> =
        repository.observeExperiences(currentUserId).toUiStateFlow("Deneyimler yüklenemedi")

    val projectsState: StateFlow<UiState<List<ProjectItem>>> =
        repository.observeProjects(currentUserId).toUiStateFlow("Projeler yüklenemedi")

    val educationsState: StateFlow<UiState<List<EducationItem>>> =
        repository.observeEducations(currentUserId).toUiStateFlow("Eğitim bilgileri yüklenemedi")

    val cvVersionsState: StateFlow<UiState<List<CvVersionSummary>>> =
        repository.observeCvVersions(currentUserId).toUiStateFlow("CV geçmişi yüklenemedi")

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun consumeActionMessage() {
        _actionMessage.value = null
    }

    fun updateUserProfile(profile: UserProfile, onSuccess: () -> Unit = {}) {
        if (!TextEncodingUtil.isValidLinkedInUrl(profile.linkedinUrl)) {
            _actionMessage.value = "LinkedIn URL'si https://linkedin.com/... biçiminde olmalıdır."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateUserProfile(profile.copy(userId = currentUserId))
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "Kişisel bilgileriniz kaydedildi."
                    onSuccess()
                },
                onFailure = { err ->
                    _actionMessage.value = err.toUserFriendlyFirestoreMessage()
                }
            )
        }
    }

    fun toggleAsciiMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAsciiMode(currentUserId, enabled).onFailure {
                _actionMessage.value = it.toUserFriendlyFirestoreMessage()
            }
        }
    }

    fun saveExperience(item: ExperienceItem, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveExperience(currentUserId, item)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "İş deneyimi kaydedildi."
                    onSuccess()
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "İş deneyimi kaydedilemedi."
                }
            )
        }
    }

    fun deleteExperience(id: String) {
        viewModelScope.launch {
            repository.deleteExperience(currentUserId, id).fold(
                onSuccess = { _actionMessage.value = "Deneyim kaydı silindi." },
                onFailure = { _actionMessage.value = it.toUserFriendlyFirestoreMessage() }
            )
        }
    }

    fun saveProject(item: ProjectItem, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProject(currentUserId, item)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "Proje kaydedildi."
                    onSuccess()
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Proje kaydedilemedi."
                }
            )
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, id).fold(
                onSuccess = { _actionMessage.value = "Proje silindi." },
                onFailure = { _actionMessage.value = it.toUserFriendlyFirestoreMessage() }
            )
        }
    }

    fun saveEducation(item: EducationItem, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveEducation(currentUserId, item)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "Eğitim / sertifika kaydedildi."
                    onSuccess()
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Kayıt tamamlanamadı."
                }
            )
        }
    }

    fun deleteEducation(id: String) {
        viewModelScope.launch {
            repository.deleteEducation(currentUserId, id).fold(
                onSuccess = { _actionMessage.value = "Eğitim / sertifika silindi." },
                onFailure = { _actionMessage.value = it.toUserFriendlyFirestoreMessage() }
            )
        }
    }

    fun deleteCvVersion(id: String) {
        viewModelScope.launch {
            repository.deleteCvVersion(currentUserId, id).fold(
                onSuccess = { _actionMessage.value = "CV versiyonu silindi." },
                onFailure = { _actionMessage.value = it.toUserFriendlyFirestoreMessage() }
            )
        }
    }

    fun clearAllUserData(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.clearAllUserData(currentUserId)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _actionMessage.value = "Tüm deneyim havuzu verileriniz temizlendi."
                    onSuccess()
                },
                onFailure = { err ->
                    _actionMessage.value = err.toUserFriendlyFirestoreMessage()
                }
            )
        }
    }
}
