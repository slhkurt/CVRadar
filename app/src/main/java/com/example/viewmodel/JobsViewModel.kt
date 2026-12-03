package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.JobRecommendation
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.repository.JobsRepository
import com.example.util.firebase.UiState
import com.example.util.firebase.toUserFriendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JobsViewModel(
    private val jobsRepository: JobsRepository,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "JobsViewModel"
    }

    val jobsState: StateFlow<UiState<List<JobRecommendation>>> =
        jobsRepository.observeRecommendedJobs(currentUserId)
            .map<List<JobRecommendation>, UiState<List<JobRecommendation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Failed to observe jobs", root)
                emit(UiState.Error(root.toUserFriendlyFirestoreMessage()))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _selectedFilter = MutableStateFlow("Tümü")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _sourceSummary = MutableStateFlow<String?>(null)
    val sourceSummary: StateFlow<String?> = _sourceSummary.asStateFlow()

    private val _localJobsFallback = MutableStateFlow<List<JobRecommendation>>(emptyList())
    val localJobsFallback: StateFlow<List<JobRecommendation>> = _localJobsFallback.asStateFlow()

    private var hasAttemptedAutoLoad = false

    fun setFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun notifyStatus(message: String) {
        _statusMessage.value = message
    }

    fun ensureInitialLoadIfNeeded(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        existingJobsCount: Int
    ) {
        if (hasAttemptedAutoLoad || existingJobsCount > 0 || _isRefreshing.value) return
        val hasPoolData = experiences.isNotEmpty() || projects.isNotEmpty() ||
            educations.isNotEmpty() || profile.skills.isNotEmpty() || profile.headline.isNotBlank()
        if (!hasPoolData) return

        hasAttemptedAutoLoad = true
        refreshJobsInternal(
            profile = profile,
            experiences = experiences,
            projects = projects,
            educations = educations,
            forceRefresh = false,
            announceOnSuccess = false
        )
    }

    fun refreshJobs(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>
    ) {
        val hasPoolData = experiences.isNotEmpty() || projects.isNotEmpty() ||
            educations.isNotEmpty() || profile.skills.isNotEmpty() || profile.headline.isNotBlank()
        if (!hasPoolData) {
            _statusMessage.value = "İş önerileri için önce Deneyim Havuzunuza beceri, deneyim veya unvan ekleyin."
            return
        }
        refreshJobsInternal(
            profile = profile,
            experiences = experiences,
            projects = projects,
            educations = educations,
            forceRefresh = true,
            announceOnSuccess = true
        )
    }

    private fun refreshJobsInternal(
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        forceRefresh: Boolean,
        announceOnSuccess: Boolean
    ) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = jobsRepository.refreshRecommendations(
                userId = currentUserId,
                profile = profile,
                experiences = experiences,
                projects = projects,
                educations = educations,
                forceRefresh = forceRefresh
            )
            _isRefreshing.value = false
            res.fold(
                onSuccess = { outcome ->
                    _localJobsFallback.value = outcome.jobs
                    _sourceSummary.value = outcome.sourceSummary
                    if (announceOnSuccess) {
                        _statusMessage.value = if (outcome.fromCache) {
                            outcome.sourceSummary
                        } else {
                            "${outcome.jobs.size} iş önerisi güncellendi (${outcome.sourceSummary})."
                        }
                    }
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "İş önerileri yenilenemedi."
                }
            )
        }
    }
}
