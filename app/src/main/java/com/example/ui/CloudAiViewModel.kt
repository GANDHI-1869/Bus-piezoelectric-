package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.AiInsightDoc
import com.example.data.ChatMessageDoc
import com.example.data.DiagnosticReport
import com.example.data.FirestoreRepository
import com.example.data.SavedAlertDoc
import com.example.data.SmartMatchResult
import com.example.model.AlertLogEntry
import com.example.model.RouteStop
import com.example.model.TelemetryPacket
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "CloudAiVM"

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

class CloudAiViewModel(
    private val firestoreRepository: FirestoreRepository?,
    private val aiRepository: AiAssistantRepository = AiAssistantRepository()
) : ViewModel() {

    val isGuestMode: Boolean get() = firestoreRepository == null

    private val _guestChatMessages = MutableStateFlow<List<ChatMessageDoc>>(emptyList())
    private val _guestInsights = MutableStateFlow<List<AiInsightDoc>>(emptyList())

    val savedAlertsState: StateFlow<CloudUiState<List<SavedAlertDoc>>> =
        if (firestoreRepository != null) {
            firestoreRepository.observeSavedAlerts()
                .map<List<SavedAlertDoc>, CloudUiState<List<SavedAlertDoc>>> { CloudUiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(CloudUiState.Error((fsError ?: error).message ?: "Failed to load saved alerts"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)
        } else {
            MutableStateFlow(CloudUiState.Success(emptyList()))
        }

    val chatMessagesState: StateFlow<CloudUiState<List<ChatMessageDoc>>> =
        if (firestoreRepository != null) {
            firestoreRepository.observeChatMessages()
                .map<List<ChatMessageDoc>, CloudUiState<List<ChatMessageDoc>>> { CloudUiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(CloudUiState.Error((fsError ?: error).message ?: "Failed to load chat history"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)
        } else {
            _guestChatMessages
                .map<List<ChatMessageDoc>, CloudUiState<List<ChatMessageDoc>>> { CloudUiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Success(emptyList()))
        }

    val aiInsightsState: StateFlow<CloudUiState<List<AiInsightDoc>>> =
        if (firestoreRepository != null) {
            firestoreRepository.observeAiInsights()
                .map<List<AiInsightDoc>, CloudUiState<List<AiInsightDoc>>> { CloudUiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(CloudUiState.Error((fsError ?: error).message ?: "Failed to load AI insights"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)
        } else {
            _guestInsights
                .map<List<AiInsightDoc>, CloudUiState<List<AiInsightDoc>>> { CloudUiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Success(emptyList()))
        }

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _fastMode = MutableStateFlow(false)
    val fastMode: StateFlow<Boolean> = _fastMode.asStateFlow()

    private val _diagnosticState = MutableStateFlow<AiTaskState<DiagnosticReport>>(AiTaskState.Idle)
    val diagnosticState: StateFlow<AiTaskState<DiagnosticReport>> = _diagnosticState.asStateFlow()

    private val _translationState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val translationState: StateFlow<AiTaskState<String>> = _translationState.asStateFlow()

    private val _smartMatchState = MutableStateFlow<AiTaskState<List<SmartMatchResult>>>(AiTaskState.Idle)
    val smartMatchState: StateFlow<AiTaskState<List<SmartMatchResult>>> = _smartMatchState.asStateFlow()

    private val _cloudFeedback = MutableStateFlow<String?>(null)
    val cloudFeedback: StateFlow<String?> = _cloudFeedback.asStateFlow()

    fun toggleFastMode() {
        _fastMode.value = !_fastMode.value
    }

    fun clearFeedback() {
        _cloudFeedback.value = null
    }

    fun saveAlertToCloud(entry: AlertLogEntry) {
        val repo = firestoreRepository
        if (repo == null) {
            _cloudFeedback.value = "Sign in with Google to save alerts to the cloud."
            return
        }
        viewModelScope.launch {
            val res = repo.saveAlert(entry)
            _cloudFeedback.value = if (res.isSuccess) {
                "Alert saved to cloud history"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save alert"
            }
        }
    }

    fun deleteSavedAlert(alertId: String) {
        val repo = firestoreRepository ?: return
        viewModelScope.launch {
            val res = repo.deleteSavedAlert(alertId)
            if (res.isFailure) {
                _cloudFeedback.value = res.exceptionOrNull()?.localizedMessage ?: "Delete failed"
            }
        }
    }

    fun sendChatMessage(message: String, packet: TelemetryPacket) {
        val trimmed = message.trim()
        if (trimmed.isEmpty() || _isChatStreaming.value) return

        val historyPairs = (chatMessagesState.value as? CloudUiState.Success)?.data
            ?.map { it.role to it.text }
            ?: emptyList()

        viewModelScope.launch {
            _chatError.value = null
            _streamingReply.value = ""
            _isChatStreaming.value = true

            val repo = firestoreRepository
            if (repo != null) {
                val saveUser = repo.addChatMessage(role = "user", text = trimmed)
                if (saveUser.isFailure) {
                    Log.w(TAG, "Failed to persist user chat message: ${saveUser.exceptionOrNull()?.message}")
                }
            } else {
                _guestChatMessages.value = _guestChatMessages.value + ChatMessageDoc(
                    id = "guest_u_${System.nanoTime()}",
                    role = "user",
                    text = trimmed
                )
            }

            try {
                val (reply, usedModel) = aiRepository.streamChatReply(
                    history = historyPairs,
                    userMessage = trimmed,
                    packet = packet,
                    fastMode = _fastMode.value,
                    onPartial = { partial ->
                        _streamingReply.value = partial
                    }
                )
                if (reply.isNotBlank()) {
                    if (repo != null) {
                        repo.addChatMessage(
                            role = "model",
                            text = reply,
                            modelName = usedModel
                        )
                    } else {
                        _guestChatMessages.value = _guestChatMessages.value + ChatMessageDoc(
                            id = "guest_m_${System.nanoTime()}",
                            role = "model",
                            text = reply,
                            modelName = usedModel
                        )
                    }
                } else {
                    _chatError.value = "Model returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat request timed out", e)
                _chatError.value = "Request timed out. Try Fast Mode or retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatError.value = e.localizedMessage ?: "AI assistant error. Check connectivity & App Check."
            } finally {
                _streamingReply.value = ""
                _isChatStreaming.value = false
            }
        }
    }

    fun runDiagnostics(packet: TelemetryPacket, recentAlerts: List<AlertLogEntry>) {
        viewModelScope.launch {
            _diagnosticState.value = AiTaskState.Loading
            try {
                val report = aiRepository.runDiagnostics(packet, recentAlerts)
                _diagnosticState.value = AiTaskState.Success(report)
                val repo = firestoreRepository
                if (repo != null) {
                    val saved = repo.saveAiInsight(
                        riskLevel = report.riskLevel,
                        summary = report.summary,
                        actions = report.actions,
                        energyTip = report.energyTip
                    )
                    if (saved.isSuccess) {
                        _cloudFeedback.value = "Diagnostic report saved to cloud"
                    }
                } else {
                    _guestInsights.value = listOf(
                        AiInsightDoc(
                            id = "guest_ins_${System.nanoTime()}",
                            riskLevel = report.riskLevel,
                            summary = report.summary,
                            actions = report.actions,
                            energyTip = report.energyTip
                        )
                    ) + _guestInsights.value
                    _cloudFeedback.value = "Diagnostic report saved locally (guest session)"
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Diagnostics timed out", e)
                _diagnosticState.value = AiTaskState.Error("Diagnostics timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagnostics failed", e)
                _diagnosticState.value = AiTaskState.Error(e.localizedMessage ?: "Diagnostics failed.")
            }
        }
    }

    fun translateAlert(sourceText: String, targetLanguage: String) {
        val text = sourceText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            _translationState.value = AiTaskState.Loading
            try {
                val translated = aiRepository.translateText(text, targetLanguage)
                if (translated.isNotBlank()) {
                    _translationState.value = AiTaskState.Success(translated)
                } else {
                    _translationState.value = AiTaskState.Error("Empty translation returned.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out", e)
                _translationState.value = AiTaskState.Error("Translation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _translationState.value = AiTaskState.Error(e.localizedMessage ?: "Translation failed.")
            }
        }
    }

    fun runSmartMatch(query: String, alerts: List<AlertLogEntry>, stops: List<RouteStop>) {
        val q = query.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _smartMatchState.value = AiTaskState.Loading
            try {
                val results = aiRepository.smartMatch(q, alerts, stops)
                _smartMatchState.value = AiTaskState.Success(results)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart match timed out", e)
                _smartMatchState.value = AiTaskState.Error("Smart search timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart match failed", e)
                _smartMatchState.value = AiTaskState.Error(e.localizedMessage ?: "Smart search failed.")
            }
        }
    }
}
