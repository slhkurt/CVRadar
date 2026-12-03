package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CareerNote
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSender
import com.example.data.model.ChatSessionQuota
import com.example.data.model.EducationItem
import com.example.data.model.ExperienceItem
import com.example.data.model.ProjectItem
import com.example.data.model.UserProfile
import com.example.data.repository.AiRepository
import com.example.data.repository.ProfileRepository
import com.example.util.ads.RewardedAdManager
import com.example.util.firebase.UiState
import com.example.util.firebase.toUserFriendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CareerAdvisorViewModel(
    private val aiRepository: AiRepository,
    private val profileRepository: ProfileRepository,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "CareerAdvisorVM"
        private const val FREE_TRIAL_MESSAGES = RewardedAdManager.AdConfig.FREE_AI_TRIAL_MESSAGES
        const val CHAT_SESSION_DURATION_MS = 1800000L // 30 minutes (1800000ms)
        private const val REQUIRED_ADS_FOR_CHAT = RewardedAdManager.AdConfig.REQUIRED_ADS_FOR_CHAT
    }

    private val nowFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        profileRepository.observeChatMessages(currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Failed to observe messages", root)
                emit(UiState.Error(root.toUserFriendlyFirestoreMessage()))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notesState: StateFlow<UiState<List<CareerNote>>> =
        profileRepository.observeCareerNotes(currentUserId)
            .map<List<CareerNote>, UiState<List<CareerNote>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Failed to observe notes", root)
                emit(UiState.Error(root.toUserFriendlyFirestoreMessage()))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val quotaState: StateFlow<ChatSessionQuota> = combine(
        profileRepository.observeUserProfile(currentUserId),
        nowFlow
    ) { profile, nowMs ->
        val used = (profile?.freeAiMessagesUsed ?: 0L).toInt()
        val expiresAt = profile?.chatUnlockExpiresAtEpochMs ?: 0L
        val remainingSec = ((expiresAt - nowMs) / 1000L).coerceAtLeast(0L)
        val adProgress = (profile?.adProgressCount ?: 0L).toInt().coerceIn(0, REQUIRED_ADS_FOR_CHAT)
        ChatSessionQuota(
            freeMessagesTotal = FREE_TRIAL_MESSAGES,
            freeMessagesUsed = used,
            unlockExpiresAtEpochMs = expiresAt,
            adProgressCount = adProgress,
            remainingSeconds = remainingSec,
            requiredAdsForChat = REQUIRED_ADS_FOR_CHAT
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ChatSessionQuota()
    )

    private val _streamingResponse = MutableStateFlow<String?>(null)
    val streamingResponse: StateFlow<String?> = _streamingResponse.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun sendMessage(
        text: String,
        profile: UserProfile,
        experiences: List<ExperienceItem>,
        projects: List<ProjectItem>,
        educations: List<EducationItem>,
        notes: List<CareerNote>,
        history: List<ChatMessage>
    ) {
        val clean = text.trim()
        if (clean.isEmpty() || _isSending.value) return

        val quota = quotaState.value
        if (!quota.canSendMessage) {
            _statusMessage.value = "Ücretsiz deneme hakkınız doldu. 2 reklam izleyerek 30 dakika sohbet süresi kazanabilirsiniz."
            return
        }

        viewModelScope.launch {
            _isSending.value = true
            _streamingResponse.value = ""

            // Persist user message immediately
            profileRepository.saveChatMessage(currentUserId, ChatSender.USER, clean)

            // Increment free message counter if not currently in 30-min ad unlock window
            if (!quota.isTimedUnlockActive) {
                profileRepository.updateChatQuota(
                    userId = currentUserId,
                    freeAiMessagesUsed = (profile.freeAiMessagesUsed + 1L).coerceAtMost(1000L),
                    chatUnlockExpiresAtEpochMs = profile.chatUnlockExpiresAtEpochMs,
                    adProgressCount = profile.adProgressCount
                )
            }

            try {
                var finalAnswer = ""
                aiRepository.streamCareerAdvice(
                    profile = profile,
                    experiences = experiences,
                    projects = projects,
                    educations = educations,
                    notes = notes,
                    history = history,
                    userMessage = clean
                ).collect { partial ->
                    finalAnswer = partial
                    _streamingResponse.value = partial
                }
                _streamingResponse.value = null
                if (finalAnswer.isNotBlank()) {
                    profileRepository.saveChatMessage(currentUserId, ChatSender.ASSISTANT, finalAnswer)
                }
            } catch (e: CancellationException) {
                _streamingResponse.value = null
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "streamCareerAdvice failed", e)
                _streamingResponse.value = null
                _statusMessage.value = aiRepository.toFriendlyAiError(e)
            } finally {
                _isSending.value = false
            }
        }
    }

    fun onRewardedAdStepCompleted(profile: UserProfile) {
        viewModelScope.launch {
            val currentProgress = maxOf(profile.adProgressCount.toInt(), quotaState.value.adProgressCount)
                .coerceIn(0, REQUIRED_ADS_FOR_CHAT - 1)
            val nextCount = currentProgress + 1
            if (nextCount >= REQUIRED_ADS_FOR_CHAT) {
                val newExpiry = System.currentTimeMillis() + CHAT_SESSION_DURATION_MS
                profileRepository.updateChatQuota(
                    userId = currentUserId,
                    freeAiMessagesUsed = profile.freeAiMessagesUsed,
                    chatUnlockExpiresAtEpochMs = newExpiry,
                    adProgressCount = 0L
                ).fold(
                    onSuccess = {
                        _statusMessage.value = "Harika! 2/2 reklam tamamlandı — 30 dakika kesintisiz AI sohbet süresi aktif."
                    },
                    onFailure = { _statusMessage.value = it.toUserFriendlyFirestoreMessage() }
                )
            } else {
                profileRepository.updateChatQuota(
                    userId = currentUserId,
                    freeAiMessagesUsed = profile.freeAiMessagesUsed,
                    chatUnlockExpiresAtEpochMs = profile.chatUnlockExpiresAtEpochMs,
                    adProgressCount = nextCount.toLong()
                ).fold(
                    onSuccess = {
                        _statusMessage.value = "$nextCount/$REQUIRED_ADS_FOR_CHAT reklam tamamlandı. 30 dakika sohbet açmak için 1 reklam daha izleyin."
                    },
                    onFailure = { _statusMessage.value = it.toUserFriendlyFirestoreMessage() }
                )
            }
        }
    }

    fun notifyAdClosedEarly() {
        _statusMessage.value = "Reklam sonuna kadar izlenmediği için hak tanımlanmadı."
    }

    fun notifyAdFailed(message: String) {
        _statusMessage.value = message
    }

    fun saveCareerNote(note: CareerNote, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            profileRepository.saveCareerNote(currentUserId, note).fold(
                onSuccess = {
                    _statusMessage.value = "Kariyer notunuz kaydedildi."
                    onDone()
                },
                onFailure = { _statusMessage.value = it.localizedMessage ?: "Not kaydedilemedi." }
            )
        }
    }

    fun deleteCareerNote(noteId: String) {
        viewModelScope.launch {
            profileRepository.deleteCareerNote(currentUserId, noteId).fold(
                onSuccess = { _statusMessage.value = "Not silindi." },
                onFailure = { _statusMessage.value = it.toUserFriendlyFirestoreMessage() }
            )
        }
    }
}
