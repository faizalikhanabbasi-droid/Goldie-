package com.example.ui

import android.app.Application
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import com.example.data.AppThemeStyle
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.AsyncResultState
import com.example.data.CalculationResult
import com.example.data.ConnectorDescriptor
import com.example.data.ConnectorId
import com.example.data.DeepResearchResult
import com.example.data.DeviceTtsVoiceInfo
import com.example.data.EngineMode
import com.example.data.GitHubRepoResult
import com.example.data.ImageCreationResult
import com.example.data.LaunchableApp
import com.example.data.LiveCoderUiState
import com.example.data.LiveCoderViewMode
import com.example.data.MainTab
import com.example.data.SubScreen
import com.example.data.VoiceListenState
import com.example.data.VoiceTone
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GeneratedProjectEntity
import com.example.data.local.GoldyDatabase
import com.example.data.local.SkillEntity
import com.example.data.repository.GitHubSkillRepository
import com.example.data.repository.GoldyRepository
import com.example.data.repository.SettingsRepository
import com.example.engine.AdaptiveAgentEngine
import com.example.engine.AdaptiveAgentUiState
import com.example.engine.AgentRunSnapshot
import com.example.engine.AgentStep
import com.example.engine.AgentStepStatus
import com.example.engine.AutomationActionType
import com.example.engine.AutomationEngine
import com.example.engine.AutomationMatchMode
import com.example.engine.AutomationRule
import com.example.engine.AutomationRunLog
import com.example.engine.DataPackManager
import com.example.engine.DataPackStatus
import com.example.engine.ExternalLinkEngine
import com.example.engine.FreeImageGenerator
import com.example.engine.GeminiAiService
import com.example.engine.GoldyFloatingOverlayService
import com.example.engine.GoldyMediaProjectionService
import com.example.engine.GoldyScreenService
import com.example.engine.GoldyVoiceController
import com.example.engine.InternetExplorerService
import com.example.engine.LocalAssistantEngine
import com.example.engine.LogicalThinkingEngine
import com.example.engine.UltraPackInfo
import com.example.engine.UltraPackManager
import com.example.engine.PhoneAction
import com.example.engine.PhoneActionType
import com.example.engine.PhoneAgentStepLog
import com.example.engine.PhoneConnectorManager
import com.example.engine.PhoneUseParser
import com.example.engine.PhoneUseSafetyGuard
import com.example.engine.PhoneUseUiState
import com.example.engine.ProCodingEngine
import com.example.engine.VoiceEchoGuard
import android.graphics.Bitmap
import android.net.Uri
import com.example.engine.AttachmentHelper
import com.example.engine.AttachmentKind
import com.example.engine.PendingAttachment
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.engine.AiSquadManager
import com.example.engine.LiveScreenShareState
import com.example.engine.SquadAgentId
import com.example.engine.SquadUiState
import com.example.engine.VisionSeverity
import com.example.engine.VoiceCallbacks
import com.example.ui.screens.generateStandaloneApkProjectSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GoldyViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val database = GoldyDatabase.getInstance(context)
    private val repository = GoldyRepository(database)
    private val settingsRepo = SettingsRepository(context)
    private val githubRepo = GitHubSkillRepository()
    private val connectorManager = PhoneConnectorManager(context)
    private val localEngine = LocalAssistantEngine(connectorManager)
    private val geminiService = GeminiAiService(context)
    private val dataPackManager = DataPackManager(context)
    private val automationEngine = AutomationEngine(context, connectorManager)
    private val adaptiveAgentEngine = AdaptiveAgentEngine(context, connectorManager, dataPackManager)

    val settings: StateFlow<AssistantSettings> = settingsRepo.settings

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skills: StateFlow<List<SkillEntity>> = repository.skills
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<GeneratedProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _connectorConfigMap = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _torchRefreshTick = MutableStateFlow(0)

    val connectors: StateFlow<List<ConnectorDescriptor>> = combine(
        _connectorConfigMap,
        _torchRefreshTick
    ) { cfg, _ ->
        connectorManager.buildConnectorCatalog(cfg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), connectorManager.buildConnectorCatalog(emptyMap()))

    private val _activeTab = MutableStateFlow(MainTab.VOICE)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _subScreen = MutableStateFlow<SubScreen?>(null)
    val subScreen: StateFlow<SubScreen?> = _subScreen.asStateFlow()

    private val _voiceState = MutableStateFlow<VoiceListenState>(VoiceListenState.Idle)
    val voiceState: StateFlow<VoiceListenState> = _voiceState.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _unlockRequestTick = MutableStateFlow(0)
    val unlockRequestTick: StateFlow<Int> = _unlockRequestTick.asStateFlow()

    private val _showAssistantOverlay = MutableStateFlow(false)
    val showAssistantOverlay: StateFlow<Boolean> = _showAssistantOverlay.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _batterySummary = MutableStateFlow(connectorManager.getBatterySummary())
    val batterySummary: StateFlow<String> = _batterySummary.asStateFlow()

    private val _storageSummary = MutableStateFlow(connectorManager.getStorageSummary())
    val storageSummary: StateFlow<String> = _storageSummary.asStateFlow()

    private val _launchableApps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    val launchableApps: StateFlow<List<LaunchableApp>> = _launchableApps.asStateFlow()

    // App Maker / Website Maker states
    private val _appMakerState = MutableStateFlow<AsyncResultState<GeneratedProjectEntity>>(AsyncResultState.Idle)
    val appMakerState: StateFlow<AsyncResultState<GeneratedProjectEntity>> = _appMakerState.asStateFlow()

    private val _websiteMakerState = MutableStateFlow<AsyncResultState<GeneratedProjectEntity>>(AsyncResultState.Idle)
    val websiteMakerState: StateFlow<AsyncResultState<GeneratedProjectEntity>> = _websiteMakerState.asStateFlow()

    // Coding Studio states
    private val _codingStudioState = MutableStateFlow<AsyncResultState<GeneratedProjectEntity>>(AsyncResultState.Idle)
    val codingStudioState: StateFlow<AsyncResultState<GeneratedProjectEntity>> = _codingStudioState.asStateFlow()

    // Calculator & Math Studio states
    private val _calculatorState = MutableStateFlow<AsyncResultState<CalculationResult>>(AsyncResultState.Idle)
    val calculatorState: StateFlow<AsyncResultState<CalculationResult>> = _calculatorState.asStateFlow()

    // Deep Research Studio states
    private val _deepResearchState = MutableStateFlow<AsyncResultState<DeepResearchResult>>(AsyncResultState.Idle)
    val deepResearchState: StateFlow<AsyncResultState<DeepResearchResult>> = _deepResearchState.asStateFlow()

    // AI Image Creator Studio states
    private val _imageCreatorState = MutableStateFlow<AsyncResultState<ImageCreationResult>>(AsyncResultState.Idle)
    val imageCreatorState: StateFlow<AsyncResultState<ImageCreationResult>> = _imageCreatorState.asStateFlow()

    // GitHub Skill Search & Import states
    private val _githubSearchState = MutableStateFlow<AsyncResultState<List<GitHubRepoResult>>>(AsyncResultState.Idle)
    val githubSearchState: StateFlow<AsyncResultState<List<GitHubRepoResult>>> = _githubSearchState.asStateFlow()

    private val _githubImportState = MutableStateFlow<AsyncResultState<SkillEntity>>(AsyncResultState.Idle)
    val githubImportState: StateFlow<AsyncResultState<SkillEntity>> = _githubImportState.asStateFlow()

    // Chat attachment & AI Style Remix states
    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _styleRemixState = MutableStateFlow<AsyncResultState<Bitmap>>(AsyncResultState.Idle)
    val styleRemixState: StateFlow<AsyncResultState<Bitmap>> = _styleRemixState.asStateFlow()

    // External Data Pack / OBB / Local Knowledge state
    private val _dataPackStatus = MutableStateFlow(DataPackStatus())
    val dataPackStatus: StateFlow<DataPackStatus> = _dataPackStatus.asStateFlow()

    // Deterministic Rule-Based AI Automation state
    private val _automationRules = MutableStateFlow<List<AutomationRule>>(emptyList())
    val automationRules: StateFlow<List<AutomationRule>> = _automationRules.asStateFlow()

    private val _automationLogs = MutableStateFlow<List<AutomationRunLog>>(emptyList())
    val automationLogs: StateFlow<List<AutomationRunLog>> = _automationLogs.asStateFlow()

    // Adaptive Autonomous AI Agent state
    private val _adaptiveAgentState = MutableStateFlow(AdaptiveAgentUiState())
    val adaptiveAgentState: StateFlow<AdaptiveAgentUiState> = _adaptiveAgentState.asStateFlow()

    // Real-time Phone-Use Agent (Observe -> Plan -> Act -> Verify) state
    private val _phoneUseState = MutableStateFlow(PhoneUseUiState(serviceEnabled = GoldyScreenService.isConnected))
    val phoneUseState: StateFlow<PhoneUseUiState> = _phoneUseState.asStateFlow()
    private var phoneUseJob: Job? = null

    // Skydive Live IDE streaming state
    private val _liveCoderState = MutableStateFlow(LiveCoderUiState())
    val liveCoderState: StateFlow<LiveCoderUiState> = _liveCoderState.asStateFlow()
    private var liveCoderJob: Job? = null

    // Goldy AI Squad Manager (JARVIS, FRIDAY, ULTRON, VISION) & Continuous Live Screen Share
    private val _squadState = MutableStateFlow(SquadUiState())
    val squadState: StateFlow<SquadUiState> = _squadState.asStateFlow()

    private val _screenShareState = MutableStateFlow(LiveScreenShareState())
    val screenShareState: StateFlow<LiveScreenShareState> = _screenShareState.asStateFlow()
    private val _requestMediaProjectionTick = MutableStateFlow(0)
    val requestMediaProjectionTick: StateFlow<Int> = _requestMediaProjectionTick.asStateFlow()
    private var screenShareJob: Job? = null

    // Goldy Ultra Pack state
    private val _ultraPackInfo = MutableStateFlow<UltraPackInfo?>(null)
    val ultraPackInfo: StateFlow<UltraPackInfo?> = _ultraPackInfo.asStateFlow()

    private val _ultraPackProgress = MutableStateFlow<Int?>(null)
    val ultraPackProgress: StateFlow<Int?> = _ultraPackProgress.asStateFlow()

    private var awaitingCommandAfterWake = false
    private var awaitingCommandRetries = 0
    private val _overlayAutoVoice = MutableStateFlow(true)
    val overlayAutoVoice: StateFlow<Boolean> = _overlayAutoVoice.asStateFlow()
    private val _liveSpeakingCaption = MutableStateFlow("")
    val liveSpeakingCaption: StateFlow<String> = _liveSpeakingCaption.asStateFlow()
    private val _deviceTtsVoices = MutableStateFlow<List<DeviceTtsVoiceInfo>>(emptyList())
    val deviceTtsVoices: StateFlow<List<DeviceTtsVoiceInfo>> = _deviceTtsVoices.asStateFlow()
    private var liveSubtitleJob: Job? = null
    private var userPausedOverlayMic = false
    private var overlayAutoListenPending = false
    private var overlayActiveErrors = 0
    private var cloudSpeakJob: Job? = null
    private var voiceController: GoldyVoiceController? = null

    private val overlayAutoListenRunnable = Runnable {
        overlayAutoListenPending = false
        if (_showAssistantOverlay.value &&
            _overlayAutoVoice.value &&
            !userPausedOverlayMic &&
            hasMicPermissionInternal() &&
            !VoiceEchoGuard.isSpeakingNow &&
            _voiceState.value !is VoiceListenState.Speaking &&
            _voiceState.value !is VoiceListenState.Processing &&
            voiceController?.isCurrentlyListening() != true
        ) {
            voiceController?.startListening(settings.value.language, wakeMode = false)
        }
    }

    private fun scheduleOverlayAutoListen(delayMs: Long) {
        if (!_showAssistantOverlay.value || !_overlayAutoVoice.value || userPausedOverlayMic) return
        if (!hasMicPermissionInternal()) return
        if (overlayAutoListenPending) mainHandler.removeCallbacks(overlayAutoListenRunnable)
        overlayAutoListenPending = true
        mainHandler.postDelayed(overlayAutoListenRunnable, delayMs)
    }

    private fun cancelOverlayAutoListen() {
        mainHandler.removeCallbacks(overlayAutoListenRunnable)
        overlayAutoListenPending = false
    }

    fun toggleOverlayAutoVoice() {
        val next = !_overlayAutoVoice.value
        _overlayAutoVoice.value = next
        if (next) {
            userPausedOverlayMic = false
            _toastMessage.value = "Auto-Voice ON — Goldy waits & listens automatically!"
            if (_showAssistantOverlay.value &&
                hasMicPermissionInternal() &&
                _voiceState.value !is VoiceListenState.Speaking &&
                _voiceState.value !is VoiceListenState.Processing
            ) {
                voiceController?.startListening(settings.value.language, wakeMode = false)
            }
        } else {
            userPausedOverlayMic = true
            cancelOverlayAutoListen()
            _toastMessage.value = "Auto-Voice OFF — tap Mic to speak."
        }
    }

    private val voiceCallbacks = object : VoiceCallbacks {
        override fun onRmsChanged(rmsDb: Float) {
            _rmsLevel.value = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onPartialText(text: String) {
            _partialTranscript.value = text
            if (_voiceState.value is VoiceListenState.WakeListening) {
                val (hasWakePartial, _) = localEngine.stripWakeWord(text, settings.value.wakeWord)
                if (hasWakePartial && !_showAssistantOverlay.value) {
                    _showAssistantOverlay.value = true
                }
            }
        }

        override fun onFinalText(text: String, wasWakeMode: Boolean) {
            _partialTranscript.value = ""
            _rmsLevel.value = 0f
            handleSpokenTranscript(text, wasWakeMode)
        }

        override fun onListeningStarted(isWakeMode: Boolean) {
            _voiceState.value = if (isWakeMode) {
                VoiceListenState.WakeListening
            } else {
                VoiceListenState.ActiveListening
            }
        }

        override fun onListeningError(message: String, shouldRestartWake: Boolean) {
            onListeningErrorCode(-1, message, shouldRestartWake)
        }

        override fun onListeningErrorCode(errorCode: Int, message: String, shouldRestartWake: Boolean) {
            _partialTranscript.value = ""
            _rmsLevel.value = 0f
            val fatalMic = errorCode == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                errorCode == android.speech.SpeechRecognizer.ERROR_AUDIO
            // Inside the floating overlay with Auto-Voice ON, never drop the mic on silence/timeout/busy!
            if (!fatalMic &&
                _showAssistantOverlay.value &&
                _overlayAutoVoice.value &&
                !userPausedOverlayMic &&
                hasMicPermissionInternal() &&
                _voiceState.value !is VoiceListenState.Speaking
            ) {
                overlayActiveErrors = (overlayActiveErrors + 1).coerceAtMost(6)
                _voiceState.value = VoiceListenState.ActiveListening
                val delayMs = when (errorCode) {
                    android.speech.SpeechRecognizer.ERROR_NO_MATCH,
                    android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 420L
                    android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    android.speech.SpeechRecognizer.ERROR_CLIENT -> 1050L
                    else -> (950L * overlayActiveErrors).coerceAtMost(3200L)
                }
                scheduleOverlayAutoListen(delayMs)
                return
            }
            // If Sir just woke Goldy once and there was brief silence/mic-busy, retry ActiveListening smoothly before returning to wake
            if (!fatalMic && awaitingCommandRetries > 0 && hasMicPermissionInternal() && !VoiceEchoGuard.isSpeakingNow) {
                awaitingCommandRetries -= 1
                _voiceState.value = VoiceListenState.ActiveListening
                mainHandler.postDelayed({
                    if (!VoiceEchoGuard.isSpeakingNow && _voiceState.value !is VoiceListenState.Speaking) {
                        voiceController?.startListening(settings.value.language, wakeMode = false)
                    }
                }, 650L)
                return
            }
            if (!fatalMic && settings.value.wakeWordEnabled) {
                _voiceState.value = VoiceListenState.WakeListening
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled && !VoiceEchoGuard.isSpeakingNow && _voiceState.value !is VoiceListenState.Speaking) {
                        voiceController?.startListening(settings.value.language, wakeMode = true)
                    }
                }, 900L)
            } else {
                _voiceState.value = VoiceListenState.Error(message)
            }
        }

        override fun onSpeakingStateChanged(speaking: Boolean) {
            if (speaking) {
                cancelOverlayAutoListen()
                _voiceState.value = VoiceListenState.Speaking
            } else {
                liveSubtitleJob?.cancel()
                _liveSpeakingCaption.value = ""
                _speakingMessageId.value = null
                overlayActiveErrors = 0
                if (awaitingCommandAfterWake) {
                    awaitingCommandAfterWake = false
                    awaitingCommandRetries = 2
                    userPausedOverlayMic = false
                    _voiceState.value = VoiceListenState.ActiveListening
                    mainHandler.postDelayed({
                        if (!VoiceEchoGuard.isSpeakingNow) {
                            voiceController?.startListening(settings.value.language, wakeMode = false)
                        }
                    }, 950L)
                } else if (_showAssistantOverlay.value &&
                    _overlayAutoVoice.value &&
                    !userPausedOverlayMic &&
                    hasMicPermissionInternal()
                ) {
                    // Hands-free Gemini Live loop inside floating overlay: wait 1.25s echo cooldown after speaking!
                    _voiceState.value = VoiceListenState.ActiveListening
                    scheduleOverlayAutoListen(1250L)
                } else if (_voiceState.value is VoiceListenState.Speaking) {
                    if (settings.value.wakeWordEnabled) {
                        _voiceState.value = VoiceListenState.WakeListening
                        mainHandler.postDelayed({
                            if (settings.value.wakeWordEnabled && !VoiceEchoGuard.isSpeakingNow) {
                                voiceController?.startListening(settings.value.language, wakeMode = true)
                            }
                        }, 1250L)
                    } else {
                        _voiceState.value = VoiceListenState.Idle
                    }
                }
            }
        }
    }

    init {
        voiceController = GoldyVoiceController(context, voiceCallbacks).apply {
            onVoicesLoaded = { voices ->
                _deviceTtsVoices.value = voices
            }
        }
        val initial = settings.value
        voiceController?.updateVoiceSettings(
            language = initial.language,
            rate = initial.speechRate,
            pitch = initial.speechPitch,
            tone = initial.voiceTone,
            systemVoiceName = initial.preferredSystemVoice
        )

        viewModelScope.launch {
            repository.seedBuiltInSkillsIfNeeded()
        }
        viewModelScope.launch {
            repository.connectorConfigs.collect { list ->
                _connectorConfigMap.value = list.associate { it.connectorKey to it.isEnabled }
            }
        }
        viewModelScope.launch {
            refreshSystemTelemetry()
        }
        _automationRules.value = automationEngine.loadRules()
        _adaptiveAgentState.value = AdaptiveAgentUiState(
            autoPilot = adaptiveAgentEngine.loadAutoPilot(),
            memoryLessons = adaptiveAgentEngine.loadLessons(),
            toolScores = adaptiveAgentEngine.loadToolScores()
        )
        GoldyScreenService.onUserInterruptListener = {
            stopPhoneUseAgent("Paused due to system interrupt.")
        }
        viewModelScope.launch {
            GoldyMediaProjectionService.state.collect { proj ->
                if (proj.isActive) {
                    val accessibility = GoldyScreenService.instance
                    val visibleText = accessibility?.let {
                        runCatching { it.readVisibleScreenText(maxChars = 600) }.getOrNull()
                    }.orEmpty()
                    val cur = _screenShareState.value
                    _screenShareState.value = cur.copy(
                        isSharing = true,
                        durationSeconds = proj.durationSeconds,
                        lastFrameBitmap = proj.latestBitmap ?: cur.lastFrameBitmap,
                        framesCaptured = proj.framesCaptured,
                        lastScreenText = visibleText.ifBlank { cur.lastScreenText },
                        statusNote = "Live Screen Cast • ${proj.formattedDuration}",
                        captureMode = "MediaProjection Live Cast"
                    )
                } else if (_screenShareState.value.captureMode == "MediaProjection Live Cast" &&
                    _screenShareState.value.isSharing
                ) {
                    _screenShareState.value = LiveScreenShareState(
                        isSharing = false,
                        statusNote = "Screen share stopped"
                    )
                }
            }
        }
        if (initial.dataPackUri.isNotBlank()) {
            _dataPackStatus.value = DataPackStatus(
                uriString = initial.dataPackUri,
                displayName = initial.dataPackName.ifBlank { null },
                sizeBytes = initial.dataPackSizeBytes,
                mimeType = initial.dataPackMimeType,
                isVerifying = true,
                statusNote = "Reconnecting saved data pack…"
            )
            viewModelScope.launch {
                _dataPackStatus.value = dataPackManager.reverify(initial.dataPackUri)
            }
        }
        refreshUltraPack()
        if (initial.wakeWordEnabled && hasMicPermissionInternal()) {
            mainHandler.postDelayed({
                if (settings.value.wakeWordEnabled && !GoldyFloatingOverlayService.isRunning) {
                    voiceController?.startListening(settings.value.language, wakeMode = true)
                } else {
                    resumeWakeListenerIfNeeded()
                }
            }, 600L)
        }
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
        _subScreen.value = null
        if (tab == MainTab.CONNECTORS) {
            refreshSystemTelemetry()
        }
    }

    fun openSubScreen(screen: SubScreen) {
        _subScreen.value = screen
        if (screen is SubScreen.AppLauncher) {
            _launchableApps.value = connectorManager.getLaunchableApps()
        }
    }

    fun closeSubScreen() {
        _subScreen.value = null
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun openAssistantOverlay() {
        _showAssistantOverlay.value = true
        userPausedOverlayMic = false
        overlayActiveErrors = 0
        if (_overlayAutoVoice.value &&
            hasMicPermissionInternal() &&
            _voiceState.value !is VoiceListenState.Speaking &&
            _voiceState.value !is VoiceListenState.Processing &&
            _voiceState.value !is VoiceListenState.ActiveListening
        ) {
            scheduleOverlayAutoListen(280L)
        }
    }

    fun dismissAssistantOverlay() {
        _showAssistantOverlay.value = false
        cancelOverlayAutoListen()
        if (_voiceState.value is VoiceListenState.ActiveListening) {
            voiceController?.stopListening()
            if (settings.value.wakeWordEnabled && hasMicPermissionInternal()) {
                _voiceState.value = VoiceListenState.WakeListening
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled && !_showAssistantOverlay.value) {
                        voiceController?.startListening(settings.value.language, wakeMode = true)
                    }
                }, 400L)
            } else {
                _voiceState.value = VoiceListenState.Idle
            }
        }
    }

    fun refreshPermissionsState() {
        _torchRefreshTick.value += 1
    }

    private fun hasMicPermissionInternal(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun nowClockLabel(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    fun selectSquadAgent(agent: SquadAgentId) {
        val current = _squadState.value
        val updatedStatuses = current.agentStatuses.toMutableMap().apply {
            val prev = this[agent]
            if (prev != null) {
                this[agent] = prev.copy(
                    statusLabel = if (agent == SquadAgentId.GOLDY) "MANAGING" else "ACTIVE"
                )
            }
        }
        _squadState.value = current.copy(
            activeAgent = agent,
            managerNote = when (agent) {
                SquadAgentId.GOLDY -> "Goldy is coordinating all 4 specialist AI agents."
                SquadAgentId.JARVIS -> "Goldy assigned J.A.R.V.I.S. — App Builder, Website Builder & Coding."
                SquadAgentId.FRIDAY -> "Goldy assigned F.R.I.D.A.Y. — Emails, Chats & Live Screen Share."
                SquadAgentId.ULTRON -> "Goldy assigned U.L.T.R.O.N. — 3D Studio & Heavy Calculations."
                SquadAgentId.VISION -> "Goldy assigned V.I.S.I.O.N. — Watching all agents & reporting bugs."
            },
            agentStatuses = updatedStatuses
        )
    }

    private fun recordSquadTask(agent: SquadAgentId, taskText: String, statusText: String) {
        val current = _squadState.value
        val entry = AiSquadManager.buildTaskRecord(agent, taskText, statusText)
        val updatedStatuses = current.agentStatuses.toMutableMap().apply {
            val existing = this[agent]
            if (existing != null) {
                this[agent] = existing.copy(
                    statusLabel = statusText.uppercase().take(12),
                    activeTask = taskText.trim().take(68),
                    completedCount = existing.completedCount + 1
                )
            }
        }
        _squadState.value = current.copy(
            activeAgent = agent,
            taskFeed = (listOf(entry) + current.taskFeed).take(16),
            agentStatuses = updatedStatuses,
            managerNote = "Goldy routed task to ${agent.displayName}."
        )
    }

    fun runVisionAudit(lastError: String? = null) {
        val reports = AiSquadManager.runVisionAudit(
            isAccessibilityConnected = GoldyScreenService.isConnected,
            isNetworkAvailable = geminiService.isNetworkAvailable(),
            isScreenSharing = _screenShareState.value.isSharing,
            screenFramesCaptured = _screenShareState.value.framesCaptured,
            hasMicPermission = hasMicPermissionInternal(),
            savedProjectsCount = projects.value.size,
            lastError = lastError
        )
        val bugCount = reports.count { it.severity == VisionSeverity.BUG }
        val warnCount = reports.count { it.severity == VisionSeverity.WARN }
        val current = _squadState.value
        val updatedStatuses = current.agentStatuses.toMutableMap().apply {
            this[SquadAgentId.VISION]?.let {
                this[SquadAgentId.VISION] = it.copy(
                    statusLabel = if (bugCount > 0) "ALERT" else "WATCHING",
                    activeTask = "Reported $bugCount bug(s), $warnCount warn(s) to Goldy",
                    completedCount = it.completedCount + 1
                )
            }
        }
        _squadState.value = current.copy(
            visionReports = reports,
            visionBugCount = bugCount,
            visionWarningCount = warnCount,
            lastAuditTimestamp = nowClockLabel(),
            agentStatuses = updatedStatuses,
            managerNote = if (bugCount > 0) {
                "Vision reported $bugCount bug(s) to Goldy — review in Vision card."
            } else if (warnCount > 0) {
                "Vision reported $warnCount warning(s) to Goldy — squad operational."
            } else {
                "Vision confirmed all 4 agents are healthy and reported OK to Goldy."
            }
        )
    }

    fun toggleLiveScreenShare() {
        if (_screenShareState.value.isSharing || GoldyMediaProjectionService.state.value.isActive) {
            stopLiveScreenShare()
        } else {
            requestSystemScreenShare()
        }
    }

    fun requestSystemScreenShare() {
        _requestMediaProjectionTick.value += 1
    }

    fun onMediaProjectionGranted(resultCode: Int, data: Intent) {
        screenShareJob?.cancel()
        screenShareJob = null
        recordSquadTask(SquadAgentId.FRIDAY, "Live MediaProjection Screen Share", "BY GOLDY")
        GoldyMediaProjectionService.startWithConsent(context, resultCode, data)
        // Minimize overlay during screen share so floating orb shrinks to compact corner indicator
        _showAssistantOverlay.value = false
        _screenShareState.value = LiveScreenShareState(
            isSharing = true,
            durationSeconds = 0,
            lastFrameBitmap = _screenShareState.value.lastFrameBitmap,
            statusNote = "Live Screen Cast • 00:00",
            captureMode = "MediaProjection Live Cast"
        )
        showToast("Live Screen Share ON — Red timer bar upar active hai Sir!")
    }

    fun onMediaProjectionCancelled() {
        // Fallback smoothly to Accessibility screen share if available
        if (GoldyScreenService.isConnected) {
            startLiveScreenShare()
        } else {
            showToast("Screen share cancelled — tap Share again anytime Sir.")
        }
    }

    fun startLiveScreenShare() {
        if (_screenShareState.value.isSharing && screenShareJob?.isActive == true) return
        screenShareJob?.cancel()
        recordSquadTask(SquadAgentId.FRIDAY, "Continuous Screen Share", "BY GOLDY")
        _screenShareState.value = LiveScreenShareState(
            isSharing = true,
            durationSeconds = 0,
            lastFrameBitmap = _screenShareState.value.lastFrameBitmap,
            statusNote = if (GoldyScreenService.isConnected) {
                "Continuous live stream active (2.5s safe throttle)"
            } else {
                "Tap Share to allow system screen capture"
            },
            captureMode = if (GoldyScreenService.isConnected) {
                "Continuous Accessibility Stream"
            } else {
                "Session Ready — Tap Share"
            }
        )
        if (!GoldyScreenService.isConnected) {
            showToast("Allow 'Share screen' popup to cast entire screen or single app live!")
            runVisionAudit()
        } else {
            showToast("Live Screen Share started — stays ON until you tap Stop.")
        }

        screenShareJob = viewModelScope.launch(Dispatchers.IO) {
            var tick = 0
            var lastCaptureMs = 0L
            while (isActive) {
                if (GoldyMediaProjectionService.state.value.isActive) break
                val service = GoldyScreenService.instance
                val now = System.currentTimeMillis()
                if (service != null) {
                    val snapshot = runCatching { service.observeScreenSnapshot(maxElements = 40) }.getOrNull()
                    val visibleText = runCatching { service.readVisibleScreenText(maxChars = 600) }.getOrDefault("")
                    var newBitmap: Bitmap? = null
                    var noteUpdate: String? = null

                    // Throttle takeScreenshot() to >= 2.5s so Android API 30+ 1s rate limit never kills the stream
                    if (now - lastCaptureMs >= 2500L) {
                        lastCaptureMs = now
                        val capture = service.captureScreenshotWithStatus()
                        if (capture.bitmap != null) {
                            newBitmap = capture.bitmap
                            noteUpdate = "Streaming live frames smoothly"
                        } else if (capture.errorCode == 3) {
                            noteUpdate = "Holding last frame (OS throttle avoided)"
                        } else if (capture.errorCode == -1) {
                            noteUpdate = "Text/UI live mode (Android < 11)"
                        } else {
                            noteUpdate = "Accessibility live context active"
                        }
                    }

                    val cur = _screenShareState.value
                    if (!cur.isSharing) break
                    _screenShareState.value = cur.copy(
                        durationSeconds = tick,
                        lastFrameBitmap = newBitmap ?: cur.lastFrameBitmap,
                        lastPackageName = snapshot?.packageName ?: cur.lastPackageName,
                        lastNodeCount = snapshot?.elements?.size ?: cur.lastNodeCount,
                        lastScreenText = visibleText.ifBlank { cur.lastScreenText },
                        framesCaptured = if (newBitmap != null) cur.framesCaptured + 1 else cur.framesCaptured,
                        statusNote = noteUpdate ?: cur.statusNote,
                        captureMode = "Continuous Accessibility Stream"
                    )
                } else {
                    val cur = _screenShareState.value
                    if (!cur.isSharing) break
                    _screenShareState.value = cur.copy(
                        durationSeconds = tick,
                        statusNote = "Live timer running (${"%02d:%02d".format(tick / 60, tick % 60)})",
                        captureMode = "Session Active"
                    )
                }
                tick += 1
                delay(1000L)
            }
        }
    }

    fun stopLiveScreenShare() {
        screenShareJob?.cancel()
        screenShareJob = null
        GoldyMediaProjectionService.stop(context)
        val cur = _screenShareState.value
        _screenShareState.value = LiveScreenShareState(
            isSharing = false,
            durationSeconds = 0,
            lastFrameBitmap = null,
            statusNote = if (cur.durationSeconds > 0) {
                "Stopped after ${cur.formattedDuration} (${cur.framesCaptured} frames)"
            } else {
                "Screen share idle"
            }
        )
        runVisionAudit()
        showToast("Live Screen Share stopped.")
    }

    fun hasContactsPermission(): Boolean =
        com.example.engine.ContactLookupHelper.hasContactsPermission(context)

    fun hasCallPermissions(): Boolean =
        connectorManager.hasCallPhonePermission() && connectorManager.hasAnswerCallsPermission()

    fun refreshSystemTelemetry() {
        _batterySummary.value = connectorManager.getBatterySummary()
        _storageSummary.value = connectorManager.getStorageSummary()
        _launchableApps.value = connectorManager.getLaunchableApps()
        _torchRefreshTick.value += 1
    }

    fun startSingleVoiceCommand() {
        cloudSpeakJob?.cancel()
        cancelOverlayAutoListen()
        awaitingCommandAfterWake = false
        userPausedOverlayMic = false
        overlayActiveErrors = 0
        voiceController?.stopSpeaking()
        voiceController?.startListening(settings.value.language, wakeMode = false)
    }

    fun stopVoice() {
        cloudSpeakJob?.cancel()
        liveSubtitleJob?.cancel()
        cancelOverlayAutoListen()
        awaitingCommandAfterWake = false
        userPausedOverlayMic = true
        voiceController?.stopListening()
        voiceController?.stopSpeaking()
        _partialTranscript.value = ""
        _liveSpeakingCaption.value = ""
        _rmsLevel.value = 0f
        _voiceState.value = VoiceListenState.Idle
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        settingsRepo.update { it.copy(wakeWordEnabled = enabled) }
        GoldyFloatingOverlayService.notifyWakeSettingChanged(context)
        if (enabled) {
            if (!hasMicPermissionInternal()) {
                _toastMessage.value = "Allow Microphone permission to activate voice wake word."
                return
            }
            awaitingCommandAfterWake = false
            voiceController?.startListening(settings.value.language, wakeMode = true)
            _toastMessage.value = "Voice Activation ON • Say \"${settings.value.wakeWord}\", Jarvis, Friday, Ultron or Vision!"
        } else {
            stopVoice()
            _toastMessage.value = "Voice Activation turned OFF."
        }
    }

    fun resumeWakeListenerIfNeeded() {
        GoldyFloatingOverlayService.isAppInForeground = true
        GoldyFloatingOverlayService.pauseWakeForApp(context)
        val cfg = settings.value
        if (cfg.wakeWordEnabled && hasMicPermissionInternal()) {
            if (_voiceState.value !is VoiceListenState.ActiveListening &&
                _voiceState.value !is VoiceListenState.Speaking &&
                _voiceState.value !is VoiceListenState.Processing &&
                voiceController?.isCurrentlyListening() != true
            ) {
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled &&
                        GoldyFloatingOverlayService.isAppInForeground &&
                        voiceController?.isCurrentlyListening() != true
                    ) {
                        voiceController?.startListening(settings.value.language, wakeMode = true)
                    }
                }, 400L)
            }
        }
    }

    fun pauseWakeListenerForBackground() {
        GoldyFloatingOverlayService.isAppInForeground = false
        if (_voiceState.value is VoiceListenState.WakeListening) {
            voiceController?.stopListening()
            _voiceState.value = VoiceListenState.Idle
        }
        if (settings.value.wakeWordEnabled && settings.value.floatingOverlayEnabled &&
            GoldyFloatingOverlayService.isRunning
        ) {
            GoldyFloatingOverlayService.notifyWakeSettingChanged(context)
        }
    }

    private fun handleSpokenTranscript(text: String, wasWakeMode: Boolean) {
        val cfg = settings.value
        // Multi-layer anti-echo shield: silently drop Goldy's own TTS voice picked up by the mic
        if (VoiceEchoGuard.isSelfEcho(text)) {
            if (_showAssistantOverlay.value && _overlayAutoVoice.value && !userPausedOverlayMic) {
                scheduleOverlayAutoListen(550L)
            } else if (wasWakeMode && cfg.wakeWordEnabled) {
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled && !VoiceEchoGuard.isSpeakingNow) {
                        voiceController?.startListening(cfg.language, wakeMode = true)
                    }
                }, 550L)
            }
            return
        }
        val (hasWake, remainder) = localEngine.stripWakeWord(text, cfg.wakeWord)
        val wakeAgent = localEngine.detectWakeTargetAgent(text)

        if (wasWakeMode) {
            if (!hasWake) {
                // Keep looping in passive wake word mode silently
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled && !VoiceEchoGuard.isSpeakingNow && _voiceState.value !is VoiceListenState.Speaking) {
                        voiceController?.startListening(cfg.language, wakeMode = true)
                    }
                }, 400L)
                return
            }
            voiceController?.playWakeChime()
            if (wakeAgent != null && wakeAgent != _squadState.value.activeAgent) {
                selectSquadAgent(wakeAgent)
            }
            val currentSpeaker = wakeAgent ?: _squadState.value.activeAgent
            _showAssistantOverlay.value = true
            userPausedOverlayMic = false
            _overlayAutoVoice.value = true
            if (remainder.isBlank()) {
                val reply = if (currentSpeaker != SquadAgentId.GOLDY) {
                    "Ji ${cfg.userName} Sir! ${currentSpeaker.displayName} online hai, hukum karein."
                } else {
                    localEngine.wakeReply(cfg.userName, cfg.language, cfg.voiceTone)
                }
                viewModelScope.launch {
                    repository.addMessage("user", text, cfg.language.code, "LOCAL")
                    val savedId = repository.addMessage("goldy", reply, cfg.language.code, currentSpeaker.code, "Wake")
                    if (cfg.autoSpeakEnabled) {
                        awaitingCommandAfterWake = true
                        awaitingCommandRetries = 2
                        speakWithTone(reply, messageId = savedId)
                    } else {
                        awaitingCommandAfterWake = false
                        awaitingCommandRetries = 2
                        _voiceState.value = VoiceListenState.ActiveListening
                        voiceController?.startListening(cfg.language, wakeMode = false)
                    }
                }
                return
            }
            submitCommand(remainder, spokenTextDisplay = text)
            return
        }

        // Active command session (either tapped G button or follow-up after "Hey Goldy"):
        // Pop up Gemini overlay automatically whenever wake word ("Hey Goldy", etc.) is used!
        if (hasWake) {
            if (wakeAgent != null && wakeAgent != _squadState.value.activeAgent) selectSquadAgent(wakeAgent)
            _showAssistantOverlay.value = true
            userPausedOverlayMic = false
        }
        val cleanedQuery = if (hasWake && remainder.isNotBlank()) remainder else text
        submitCommand(cleanedQuery, spokenTextDisplay = text)
    }

    fun submitCommand(query: String, spokenTextDisplay: String? = null) {
        val attachment = _pendingAttachment.value
        val trimmed = query.trim()
        if (trimmed.isEmpty() && attachment == null) return
        val cfg = settings.value

        val effectiveUserText = if (trimmed.isNotEmpty()) trimmed else when (attachment?.kind) {
            AttachmentKind.IMAGE -> "Please describe and analyze this photo."
            AttachmentKind.VIDEO -> "Please describe what you see in this video."
            AttachmentKind.FILE -> "Please analyze this attached file."
            null -> ""
        }

        // If typed "Hey Goldy" alone without attachment, greet by name!
        val (hasWake, remainder) = localEngine.stripWakeWord(effectiveUserText, cfg.wakeWord)
        val effectiveQuery = if (attachment == null && hasWake && remainder.isBlank()) {
            _showAssistantOverlay.value = true
            val greet = localEngine.wakeReply(cfg.userName, cfg.language, cfg.voiceTone)
            viewModelScope.launch {
                repository.addMessage("user", spokenTextDisplay ?: effectiveUserText, cfg.language.code, "LOCAL")
                val savedId = repository.addMessage("goldy", greet, cfg.language.code, "LOCAL", "Wake Word")
                if (cfg.autoSpeakEnabled) speakWithTone(greet, messageId = savedId)
            }
            return
        } else if (attachment == null && hasWake) remainder else effectiveUserText

        // Immediate voice/text pause when Phone-Use Agent or Live IDE is active
        val normalizedStop = effectiveQuery.lowercase().trim(' ', '.', '!', '?')
        if ((_phoneUseState.value.isRunning || _phoneUseState.value.pausedForConfirmation) &&
            normalizedStop in listOf("stop", "cancel", "ruko", "band karo", "pause")
        ) {
            stopPhoneUseAgent("Stopped by voice command.")
            if (cfg.autoSpeakEnabled) speakShortPhoneLine("Stopped.")
            return
        }
        if (_liveCoderState.value.isStreaming && normalizedStop in listOf("stop", "cancel", "ruko", "band karo")) {
            stopLiveCoderStream()
            if (cfg.autoSpeakEnabled) speakShortPhoneLine("Stopped streaming.")
            return
        }
        // When Skydive Live IDE is open and user speaks a command, build/edit live right inside the IDE
        if (_subScreen.value is SubScreen.LiveCoder && spokenTextDisplay != null && attachment == null) {
            if (_liveCoderState.value.htmlCode.isBlank()) {
                startLiveCoderBuild(effectiveQuery, _liveCoderState.value.stylePreset)
            } else {
                applyLiveCoderEdit(effectiveQuery)
            }
            return
        }

        // Consume queued attachment immediately so preview clears in chat bar
        if (attachment != null) {
            _pendingAttachment.value = null
        }

        val displayUserBubble = if (attachment != null) {
            val meta = listOfNotNull(
                attachment.sizeLabel().takeIf { it.isNotBlank() },
                attachment.durationLabel()
            ).joinToString(" • ")
            val header = "[${attachment.kind.badge}] ${attachment.displayName}" +
                if (meta.isNotBlank()) " ($meta)" else ""
            if (trimmed.isNotEmpty()) "$header\n$trimmed" else header
        } else {
            spokenTextDisplay ?: trimmed
        }

        viewModelScope.launch {
            _voiceState.value = VoiceListenState.Processing
            repository.addMessage(
                role = "user",
                text = displayUserBubble,
                languageCode = cfg.language.code,
                engineBadge = "USER"
            )

            val enabledSkills = repository.getEnabledSkills()
            val explicitSwitch = AiSquadManager.detectExplicitDirectSwitch(effectiveQuery)
            if (explicitSwitch != null && explicitSwitch != _squadState.value.activeAgent) {
                selectSquadAgent(explicitSwitch)
            }
            // Single-Speaker Coordinator Rule: Only ONE speaker answers Sir at a time (Goldy by default).
            // Goldy delegates/instructs specialists quietly behind the scenes without hijacking the conversation!
            val speakerAgent = explicitSwitch ?: _squadState.value.activeAgent
            val delegateAgent = AiSquadManager.routeTask(effectiveQuery, speakerAgent)
            val coordinatorActionNote = if (speakerAgent == SquadAgentId.GOLDY && delegateAgent != SquadAgentId.GOLDY) {
                "Goldy → ${delegateAgent.displayName}"
            } else null
            val lowerCmd = effectiveQuery.lowercase()

            // Direct real-time external link & GitHub repository/skill handler!
            val detectedUrls = ExternalLinkEngine.extractUrls(effectiveQuery)
            if (detectedUrls.isNotEmpty() && attachment == null) {
                val targetUrl = detectedUrls.first()
                if (ExternalLinkEngine.isBrowserOpenOnlyIntent(effectiveQuery)) {
                    val opened = ExternalLinkEngine.openInBrowser(context, targetUrl)
                    val msg = if (opened) {
                        "Ji ${cfg.userName} Sir, link browser mein khol diya hai: $targetUrl"
                    } else {
                        "Sir, yeh link safe browser intent se nahi khul saka: $targetUrl"
                    }
                    val savedId = repository.addMessage("goldy", msg, cfg.language.code, speakerAgent.code, coordinatorActionNote ?: "Open Link")
                    if (cfg.autoSpeakEnabled) speakWithTone(msg, messageId = savedId)
                    else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    return@launch
                }

                if (!geminiService.isNetworkAvailable()) {
                    val offMsg = "Ji ${cfg.userName} Sir, link check aur download karne ke liye internet connection chahiye. Online aate hi dobara bhejein — main turant fetch kar doongi!"
                    val savedId = repository.addMessage("goldy", offMsg, cfg.language.code, speakerAgent.code, "Offline")
                    if (cfg.autoSpeakEnabled) speakWithTone(offMsg, messageId = savedId)
                    else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    return@launch
                }

                val isGh = ExternalLinkEngine.isGitHubUrl(targetUrl)
                val wantsDownloadOrImport = ExternalLinkEngine.isDownloadOrImportIntent(effectiveQuery)
                val wantsSaveFile = wantsDownloadOrImport &&
                    Regex("""\b(download|save|zip|file|le\s*lo|kar\s*lo|rakh\s*lo|clone)\b""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(effectiveQuery)
                val wantsSkillImport = (isGh && wantsDownloadOrImport) ||
                    Regex("""\b(import\s+skill|add\s+skill|download\s+skill|skill\s+download|skill\s+import)\b""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(effectiveQuery)

                val linkSpecialist = if (isGh) SquadAgentId.JARVIS else delegateAgent
                _streamingReply.value = if (isGh) {
                    "Ji ${cfg.userName} Sir, GitHub link khol kar repo check & download kar rahi hoon…"
                } else {
                    "Ji ${cfg.userName} Sir, external link check & read kar rahi hoon…"
                }

                val outcome = ExternalLinkEngine.inspectAndFetch(
                    context = context,
                    url = targetUrl,
                    saveFile = wantsSaveFile,
                    importAsSkill = wantsSkillImport,
                    githubRepo = githubRepo
                )

                var skillSavedName: String? = null
                outcome.importedSkill?.let { skill ->
                    repository.addSkill(skill)
                    skillSavedName = skill.name
                    showToast("Skill added: ${skill.name}")
                }
                if (outcome.downloadedFilePath != null) {
                    showToast("Downloaded (${outcome.sizeLabel()})")
                }

                var finalReply = outcome.summaryText
                if (outcome.success && geminiService.isCloudReady() && cfg.engineMode == EngineMode.HYBRID) {
                    val aiPrompt = buildString {
                        append("[Active Single Speaker]\n")
                        append(AiSquadManager.systemPromptPrefixForAgent(speakerAgent))
                        if (speakerAgent == SquadAgentId.GOLDY && linkSpecialist != SquadAgentId.GOLDY) {
                            append("\n[Coordinator Instruction: Goldy instructed ${linkSpecialist.displayName} behind the scenes. Reply ONLY as Goldy.]")
                        }
                        append("\n\n")
                        append(outcome.fetchedContentForAi)
                        append("\n\n[User Request from ${cfg.userName} Sir]\n")
                        append(effectiveQuery)
                        append("\n\nSummarize what was found and confirm clearly for Sir in Hinglish/user's language.")
                    }
                    val aiRes = geminiService.generateAssistantReply(
                        query = aiPrompt,
                        userName = cfg.userName,
                        language = cfg.language,
                        enabledSkills = enabledSkills,
                        voiceTone = cfg.voiceTone,
                        onPartial = { partial -> _streamingReply.value = partial }
                    )
                    aiRes.onSuccess { aiText ->
                        val statusLines = buildList {
                            if (skillSavedName != null) add("✅ Skill saved in Goldy → Skills: **$skillSavedName**")
                            if (outcome.downloadedFilePath != null) {
                                add("✅ Downloaded: **${java.io.File(outcome.downloadedFilePath).name}** (${outcome.sizeLabel()}) → Downloads/GoldyDownloads/")
                            }
                        }
                        finalReply = if (statusLines.isNotEmpty()) {
                            statusLines.joinToString("\n") + "\n\n" + aiText
                        } else aiText
                    }
                }
                _streamingReply.value = null
                recordSquadTask(linkSpecialist, targetUrl.take(72), if (outcome.success) outcome.badgeLabel else "FAILED")
                val savedId = repository.addMessage(
                    role = "goldy",
                    text = finalReply,
                    languageCode = cfg.language.code,
                    engineBadge = speakerAgent.code,
                    connectorAction = outcome.badgeLabel
                )
                if (cfg.autoSpeakEnabled) {
                    val speakText = when {
                        skillSavedName != null && outcome.downloadedFilePath != null ->
                            "Ji ${cfg.userName} Sir, GitHub skill $skillSavedName import kar di hai aur ZIP file download kar li hai."
                        skillSavedName != null ->
                            "Ji ${cfg.userName} Sir, GitHub skill $skillSavedName download karke Skills mein add kar di hai."
                        outcome.downloadedFilePath != null ->
                            "Ji ${cfg.userName} Sir, link check karke file download kar li hai."
                        outcome.success ->
                            "Ji ${cfg.userName} Sir, link check kar liya hai. ${outcome.title}."
                        else ->
                            "Sir, yeh link abhi fetch nahi ho paya."
                    }
                    speakWithTone(speakText, messageId = savedId)
                } else {
                    _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                }
                return@launch
            }

            if (attachment == null) {
                // Direct Goldy Manager commands: continuous live screen share, Vision audit & squad roster
                if (Regex("""\b(stop|band karo|end|close)\b""").containsMatchIn(lowerCmd) &&
                    lowerCmd.contains("screen")
                ) {
                    stopLiveScreenShare()
                    val msg = "${cfg.userName}, live screen share band kar diya hai."
                    val savedId = repository.addMessage("goldy", msg, cfg.language.code, "FRIDAY", "Screen Share Off")
                    recordSquadTask(SquadAgentId.FRIDAY, effectiveQuery, "STOPPED")
                    if (cfg.autoSpeakEnabled) speakWithTone(msg, messageId = savedId)
                    else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    return@launch
                }
                if (Regex("""\b(share screen|screen share|live screen|screen dikhao)\b""").containsMatchIn(lowerCmd)) {
                    requestSystemScreenShare()
                    _showAssistantOverlay.value = true
                    val msg = "Ji ${cfg.userName} Sir, screen share permission popup khol diya hai — 'Share entire screen' ya 'Share a single app' chunein, upar red live timer start ho jayega!"
                    val savedId = repository.addMessage("goldy", msg, cfg.language.code, "FRIDAY", "Live Screen")
                    recordSquadTask(SquadAgentId.FRIDAY, effectiveQuery, "LIVE")
                    if (cfg.autoSpeakEnabled) speakWithTone(msg, messageId = savedId)
                    else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    return@launch
                }
                if (Regex("""\b(vision audit|run audit|bug report|check bugs|scan bugs)\b""").containsMatchIn(lowerCmd)) {
                    runVisionAudit()
                    val bugs = _squadState.value.visionBugCount
                    val warns = _squadState.value.visionWarningCount
                    val summary = _squadState.value.visionReports.take(4).joinToString("\n") {
                        "• [${it.severity.label}] ${it.agent.code}: ${it.summary}"
                    }
                    val msg = "V.I.S.I.O.N. ne Goldy ko report bheji hai ($bugs bug, $warns warn):\n$summary"
                    val savedId = repository.addMessage("goldy", msg, cfg.language.code, "VISION", "Audit Report")
                    recordSquadTask(SquadAgentId.VISION, effectiveQuery, "REPORTED")
                    if (cfg.autoSpeakEnabled) speakWithTone("Vision ne report Goldy ko bhej di hai: $bugs bugs aur $warns warnings.", messageId = savedId)
                    else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    return@launch
                }
                if (AiSquadManager.isSquadOverviewQuery(lowerCmd)) {
                    val reply = AiSquadManager.buildSquadOverviewReply(cfg.userName)
                    val savedId = repository.addMessage("goldy", reply, cfg.language.code, "GOLDY", "AI Squad")
                    recordSquadTask(SquadAgentId.GOLDY, effectiveQuery, "MANAGING")
                    if (cfg.autoSpeakEnabled) speakWithTone(reply, messageId = savedId)
                    else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    return@launch
                }

                // Step 1: Strictly deterministic rule-based automation check (runs before any AI)
                val matchedRule = automationEngine.findMatchingRule(effectiveQuery, _automationRules.value)
                if (matchedRule != null) {
                    val autoOutcome = automationEngine.executeRule(matchedRule, effectiveQuery)
                    _torchRefreshTick.value += 1
                    _automationLogs.value = (listOf(autoOutcome.logEntry) + _automationLogs.value).take(20)
                    recordSquadTask(delegateAgent, effectiveQuery, "AUTO")
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = autoOutcome.reply,
                        languageCode = cfg.language.code,
                        engineBadge = "AUTO",
                        connectorAction = autoOutcome.actionLabel
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone(autoOutcome.reply, messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }

                val localOutcome = localEngine.tryExecuteLocalCommand(
                    rawQuery = effectiveQuery,
                    userName = cfg.userName,
                    language = cfg.language,
                    enabledConnectors = _connectorConfigMap.value,
                    enabledSkills = enabledSkills,
                    voiceTone = cfg.voiceTone
                )
                _torchRefreshTick.value += 1

                if (localOutcome.handled) {
                    when (localOutcome.openSubScreen) {
                        "TONE_NORMAL" -> updateVoiceTone(VoiceTone.NORMAL, announce = false)
                        "TONE_POLITE" -> updateVoiceTone(VoiceTone.POLITE, announce = false)
                        "TONE_FLIRTY" -> updateVoiceTone(VoiceTone.FLIRTY, announce = false)
                        "TONE_ANGRY" -> updateVoiceTone(VoiceTone.ANGRY, announce = false)
                        "ENABLE_VOICE_AUTOMATION" -> {
                            setWakeWordEnabled(true)
                            _overlayAutoVoice.value = true
                            userPausedOverlayMic = false
                        }
                    }
                    recordSquadTask(delegateAgent, effectiveQuery, if (speakerAgent == SquadAgentId.GOLDY && delegateAgent != SquadAgentId.GOLDY) "BY GOLDY" else "DONE")
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = localOutcome.reply,
                        languageCode = cfg.language.code,
                        engineBadge = speakerAgent.code,
                        connectorAction = coordinatorActionNote ?: localOutcome.actionLabel ?: localOutcome.engineBadge
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone(localOutcome.reply, messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    when (localOutcome.openSubScreen) {
                        "APP_MAKER" -> {
                            openSubScreen(SubScreen.AppMaker)
                            localOutcome.autoPrompt?.let { idea -> generateApp(idea, "Android Kotlin") }
                        }
                        "WEBSITE_MAKER" -> {
                            openSubScreen(SubScreen.WebsiteMaker)
                            localOutcome.autoPrompt?.let { idea -> generateWebsite(idea, "Modern Dark") }
                        }
                        "CODING_ASSISTANT" -> openSubScreen(SubScreen.CodingAssistant)
                        "CALCULATOR_STUDIO" -> openSubScreen(SubScreen.CalculatorStudio)
                        "DEEP_RESEARCH_STUDIO" -> openSubScreen(SubScreen.DeepResearchStudio)
                        "IMAGE_CREATOR_STUDIO" -> {
                            val prompt = localOutcome.autoPrompt.orEmpty()
                            openSubScreen(SubScreen.ImageCreatorStudio(prompt))
                            if (prompt.isNotBlank()) {
                                generateAiImage(prompt)
                            }
                        }
                        "THREE_D_STUDIO" -> {
                            openSubScreen(SubScreen.ThreeDStudio(localOutcome.autoPrompt.orEmpty()))
                        }
                        "MODEL_3D_STUDIO" -> {
                            val modelId = localOutcome.autoPrompt.orEmpty().ifBlank { "porsche" }
                            openSubScreen(SubScreen.Model3DStudio(modelId))
                        }
                        "AUTOMATION_STUDIO" -> openSubScreen(SubScreen.AutomationStudio)
                        "ADAPTIVE_AGENT_STUDIO" -> openSubScreen(SubScreen.AdaptiveAgentStudio)
                        "PHONE_USE_AGENT" -> {
                            refreshPhoneUseServiceState()
                            openSubScreen(SubScreen.PhoneUseAgent)
                        }
                        "LIVE_CODER" -> {
                            openSubScreen(SubScreen.LiveCoder)
                            localOutcome.autoPrompt?.let { idea ->
                                startLiveCoderBuild(idea, _liveCoderState.value.stylePreset)
                            }
                        }
                        "GITHUB_SKILLS" -> openSubScreen(SubScreen.GitHubSkills)
                        "APP_LAUNCHER" -> openSubScreen(SubScreen.AppLauncher)
                        "APK_CONVERTER" -> openSubScreen(SubScreen.ApkConverter)
                        "STYLE_REMIX" -> openSubScreen(SubScreen.StyleRemix)
                        "ACCESSIBILITY_SETTINGS" -> openAccessibilitySettings()
                        "DEFAULT_ASSISTANT" -> openDefaultAssistantSettings()
                        "UNLOCK_PHONE" -> _unlockRequestTick.value += 1
                        "SMART_CONNECT_HUB" -> openSubScreen(SubScreen.SmartConnectHub)
                        "TERMUX_TERMINAL" -> openSubScreen(SubScreen.TermuxTerminal)
                        "EXPANSION_PACK" -> openSubScreen(SubScreen.ExpansionPack)
                    }
                    return@launch
                }
            }

            // Use Real-Time Multi-Source Web Search (Goldy, Jarvis, Ultron, Friday, Vision) + Cloud Gemini AI
            val canUseCloud = cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()
            if (canUseCloud) {
                _streamingReply.value = ""
                var liveWebContext: String? = null
                var liveWebReadable: String? = null
                var liveWebSource: String? = null
                try {
                    val queryNeedsWeb = attachment == null &&
                        InternetExplorerService.shouldSearchWeb(effectiveQuery, delegateAgent)

                    if (queryNeedsWeb) {
                        val bundle = InternetExplorerService.searchLiveWebForAgent(
                            rawQuery = effectiveQuery,
                            agent = delegateAgent,
                            preferHindi = cfg.language == AssistantLanguage.HINDI,
                            maxResults = 5
                        )
                        if (!bundle.isEmpty) {
                            liveWebContext = bundle.toPromptContext()
                            liveWebReadable = bundle.toReadableReply(cfg.userName, maxItems = 4)
                            liveWebSource = bundle.badgeLabel
                        }
                    } else if (attachment != null) {
                        liveWebSource = "${attachment.kind.badge} • ${attachment.displayName.take(18)}"
                    }
                    val localMatches = if (attachment == null) {
                        dataPackManager.searchKnowledge(effectiveQuery, maxMatches = 3)
                    } else emptyList()
                    if (attachment == null && localMatches.isNotEmpty() && liveWebSource == null) {
                        liveWebSource = "Data • ${dataPackManager.cachedSourceLabel()}"
                    }
                    if (geminiService.isCloudReady()) {
                        val enrichedQuery = buildString {
                            append("[Active Single Speaker]\n")
                            append(AiSquadManager.systemPromptPrefixForAgent(speakerAgent))
                            if (speakerAgent == SquadAgentId.GOLDY && delegateAgent != SquadAgentId.GOLDY) {
                                append("\n[Internal Delegation: Goldy is commanding ${delegateAgent.displayName} behind the scenes for this task. Deliver ONE single unified answer ONLY as Goldy.]")
                            }
                            append("\n\n[User Request]\n")
                            append(effectiveQuery)
                            val share = _screenShareState.value
                            if (share.isSharing && share.lastScreenText.isNotBlank()) {
                                append("\n\n[Live Shared Screen (${share.lastPackageName}, ${share.formattedDuration})]\n")
                                append(share.lastScreenText.take(600))
                            }
                            if (attachment != null) {
                                append("\n\nAttached ${attachment.kind.badge}: ${attachment.displayName} (${attachment.mimeType}")
                                if (attachment.sizeLabel().isNotBlank()) append(", ${attachment.sizeLabel()}")
                                attachment.durationLabel()?.let { append(", duration $it") }
                                append(").")
                                if (attachment.kind == AttachmentKind.VIDEO && attachment.previewBitmap != null) {
                                    append(" A keyframe from the video is attached for visual analysis.")
                                }
                                attachment.textExcerpt?.takeIf { it.isNotBlank() }?.let { snippet ->
                                    append("\n\nFile contents:\n$snippet")
                                }
                            } else {
                                if (localMatches.isNotEmpty()) {
                                    append("\n\nRelevant excerpts from user's connected local data pack (${dataPackManager.cachedSourceLabel()}):\n")
                                    localMatches.forEachIndexed { idx, snippet ->
                                        append("[${idx + 1}] $snippet\n")
                                    }
                                }
                                if (liveWebContext != null) {
                                    append("\n\n")
                                    append(liveWebContext)
                                }
                            }
                        }
                        val result = geminiService.generateAssistantReply(
                            query = enrichedQuery,
                            userName = cfg.userName,
                            language = cfg.language,
                            enabledSkills = enabledSkills,
                            voiceTone = cfg.voiceTone,
                            attachedBitmap = attachment?.previewBitmap ?: _screenShareState.value.takeIf { it.isSharing }?.lastFrameBitmap,
                            onPartial = { partial -> _streamingReply.value = partial }
                        )
                        _streamingReply.value = null
                        result.onSuccess { reply ->
                            recordSquadTask(delegateAgent, effectiveQuery, if (speakerAgent == SquadAgentId.GOLDY && delegateAgent != SquadAgentId.GOLDY) "BY GOLDY" else "DONE")
                            val savedId = repository.addMessage(
                                role = "goldy",
                                text = reply,
                                languageCode = cfg.language.code,
                                engineBadge = speakerAgent.code,
                                connectorAction = liveWebSource ?: coordinatorActionNote ?: if (ProCodingEngine.isCodingQuery(effectiveQuery)) "Pro Code" else "Gemini"
                            )
                            if (cfg.autoSpeakEnabled) {
                                speakWithTone(reply, messageId = savedId)
                            } else {
                                _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                            }
                            return@launch
                        }.onFailure { err ->
                            android.util.Log.w("GoldyViewModel", "Gemini reply failed, reporting to Vision", err)
                            runVisionAudit(lastError = err.localizedMessage ?: "Cloud AI request failed")
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("GoldyViewModel", "Gemini exception, reporting to Vision", e)
                    runVisionAudit(lastError = e.localizedMessage ?: "Cloud AI exception")
                } finally {
                    _streamingReply.value = null
                }

                // If Gemini isn't configured or failed, still deliver real-time web results immediately!
                if (liveWebReadable != null) {
                    recordSquadTask(delegateAgent, effectiveQuery, "WEB LIVE")
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = liveWebReadable,
                        languageCode = cfg.language.code,
                        engineBadge = speakerAgent.code,
                        connectorAction = liveWebSource ?: coordinatorActionNote ?: "Live Web"
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone(liveWebReadable.take(360), messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }

                // Offline / fallback Pro Coding Engine for runnable code & Bug Doctor (delivered via active speaker)
                if (delegateAgent == SquadAgentId.JARVIS && ProCodingEngine.isCodingQuery(effectiveQuery)) {
                    val proCode = ProCodingEngine.tryGenerateOfflineProSolution(effectiveQuery, cfg.userName)
                    if (proCode != null) {
                        recordSquadTask(SquadAgentId.JARVIS, effectiveQuery, "PRO CODE")
                        val savedId = repository.addMessage(
                            role = "goldy",
                            text = proCode,
                            languageCode = cfg.language.code,
                            engineBadge = speakerAgent.code,
                            connectorAction = coordinatorActionNote ?: "Pro Code"
                        )
                        if (cfg.autoSpeakEnabled) {
                            speakWithTone("Ji ${cfg.userName} Sir, complete code ready kar diya hai.", messageId = savedId)
                        } else {
                            _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                        }
                        return@launch
                    }
                }

                // If logical reasoning query is asked offline/without Gemini key, deliver structured logical reasoning!
                LogicalThinkingEngine.tryReasonOffline(effectiveQuery, cfg.userName, cfg.language)?.let { logicReply ->
                    recordSquadTask(delegateAgent, effectiveQuery, "LOGIC")
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = logicReply,
                        languageCode = cfg.language.code,
                        engineBadge = speakerAgent.code,
                        connectorAction = coordinatorActionNote ?: "Logic Engine"
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone(logicReply, messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }

                // Surface missing cloud config honestly when neither Firebase nor Gemini API key is set
                if (!geminiService.isCloudReady()) {
                    val configMsg = "${cfg.userName}, live web search sabhi 5 agents (Goldy, Jarvis, Ultron, Friday, Vision) ke liye ready hai — 'news', 'weather', 'search ...' bolkar try karein! Full Gemini chat ke liye Settings mein Gemini API Key daal dein (ya Firebase google-services.json bundle karein)."
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = configMsg,
                        languageCode = cfg.language.code,
                        engineBadge = "CONFIG",
                        connectorAction = "Cloud Key Optional"
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone("${cfg.userName}, live web search ready hai. Full AI chat ke liye Settings mein Gemini API key save karein.", messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }
            }

            if (attachment != null) {
                val lowerName = attachment.displayName.lowercase()
                val apkHint = if (lowerName.endsWith(".html") || lowerName.endsWith(".htm") || lowerName.endsWith(".zip")) {
                    " You can also convert it to an APK inside Code / HTML / ZIP → APK Converter."
                } else ""
                val msg = if (cfg.engineMode == EngineMode.OFFLINE_ONLY) {
                    "${cfg.userName}, I received ${attachment.displayName} (${attachment.sizeLabel()}), but switch to Hybrid AI mode so I can inspect photos, videos, or documents.$apkHint"
                } else {
                    "${cfg.userName}, I received ${attachment.displayName} (${attachment.sizeLabel()}), but couldn't reach Gemini right now. Please try again with internet.$apkHint"
                }
                val savedId = repository.addMessage(
                    role = "goldy",
                    text = msg,
                    languageCode = cfg.language.code,
                    engineBadge = "LOCAL",
                    connectorAction = attachment.kind.badge
                )
                if (cfg.autoSpeakEnabled) {
                    speakWithTone(msg, messageId = savedId)
                } else {
                    _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                }
                return@launch
            }

            val offlineDataMatches = dataPackManager.searchKnowledge(effectiveQuery, maxMatches = 2)
            if (offlineDataMatches.isNotEmpty()) {
                val sourceName = dataPackManager.cachedSourceLabel()
                val packReply = "${cfg.userName}, found this in your connected data pack ($sourceName):\n\n" +
                    offlineDataMatches.joinToString("\n\n") { "• $it" }
                val savedId = repository.addMessage(
                    role = "goldy",
                    text = packReply,
                    languageCode = cfg.language.code,
                    engineBadge = "DATA",
                    connectorAction = "Data • $sourceName"
                )
                if (cfg.autoSpeakEnabled) {
                    speakWithTone(packReply, messageId = savedId)
                } else {
                    _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                }
                return@launch
            }

            // J.A.R.V.I.S. Pro Coding Engine works 100% offline too (delivered via Goldy or active speaker)!
            if (delegateAgent == SquadAgentId.JARVIS && ProCodingEngine.isCodingQuery(effectiveQuery)) {
                val proCode = ProCodingEngine.tryGenerateOfflineProSolution(effectiveQuery, cfg.userName)
                if (proCode != null) {
                    recordSquadTask(SquadAgentId.JARVIS, effectiveQuery, "PRO CODE")
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = proCode,
                        languageCode = cfg.language.code,
                        engineBadge = speakerAgent.code,
                        connectorAction = coordinatorActionNote ?: "Pro Code"
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone("Ji ${cfg.userName} Sir, code ready hai.", messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }
            }

            val isHybrid = cfg.engineMode == EngineMode.HYBRID
            val fallbackReply = localEngine.fallbackReply(
                userName = cfg.userName,
                query = effectiveQuery,
                language = cfg.language,
                isHybrid = isHybrid,
                voiceTone = cfg.voiceTone
            )
            val savedId = repository.addMessage(
                "goldy",
                fallbackReply,
                cfg.language.code,
                speakerAgent.code,
                coordinatorActionNote ?: if (LogicalThinkingEngine.isLogicalThinkingQuery(effectiveQuery)) "Logic Engine" else if (isHybrid) "Offline" else "Local"
            )
            if (cfg.autoSpeakEnabled) {
                speakWithTone(fallbackReply, messageId = savedId)
            } else {
                _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
            }
        }
    }

    /**
     * Uses Gemini 3.1 Flash TTS expressive female voice when enabled and online in Hybrid mode;
     * falls back smoothly to the tuned female Google TTS voice when offline or on timeout.
     */
    private fun startLiveSubtitleStream(text: String) {
        liveSubtitleJob?.cancel()
        if (!settings.value.subtitlesEnabled) {
            _liveSpeakingCaption.value = ""
            return
        }
        val clean = text.replace(Regex("[*_`#]"), "").trim()
        if (clean.isBlank()) {
            _liveSpeakingCaption.value = ""
            return
        }
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 16) {
            _liveSpeakingCaption.value = clean
            return
        }
        liveSubtitleJob = viewModelScope.launch {
            val chunkSize = 13
            var idx = 0
            while (idx < words.size && isActive) {
                val end = (idx + chunkSize).coerceAtMost(words.size)
                _liveSpeakingCaption.value = words.subList(idx, end).joinToString(" ")
                idx += chunkSize
                if (idx < words.size) delay(2400L)
            }
        }
    }

    private fun speakWithTone(text: String, messageId: Long? = null) {
        cloudSpeakJob?.cancel()
        voiceController?.stopSpeaking()
        // Lock echo shield immediately even while cloud TTS audio is still being fetched
        VoiceEchoGuard.markSpeakingStarted(text)
        _speakingMessageId.value = messageId
        startLiveSubtitleStream(text)
        val cfg = settings.value
        val useCloudVoice = cfg.useAiFemaleVoice &&
            cfg.engineMode == EngineMode.HYBRID &&
            geminiService.isNetworkAvailable()

        if (!useCloudVoice) {
            voiceController?.speak(text)
            return
        }

        cloudSpeakJob = viewModelScope.launch {
            _voiceState.value = VoiceListenState.Speaking
            val audioResult = withTimeoutOrNull(4200L) {
                geminiService.synthesizeFemaleVoice(
                    text = text,
                    tone = cfg.voiceTone,
                    language = cfg.language,
                    preferredVoiceName = cfg.preferredGeminiVoice
                )
            }
            if (audioResult != null && audioResult.isSuccess) {
                val (bytes, mimeType) = audioResult.getOrThrow()
                voiceController?.playGeneratedAudio(bytes, mimeType, fallbackText = text)
            } else {
                voiceController?.speak(text)
            }
        }
    }

    fun speakMessage(message: ChatMessageEntity) {
        if (_speakingMessageId.value == message.id) {
            stopVoice()
        } else {
            speakWithTone(message.text, messageId = message.id)
        }
    }

    fun toggleAutoSpeak() {
        val next = !settings.value.autoSpeakEnabled
        updateAutoSpeak(next)
        _toastMessage.value = if (next) "Speaker ON — replies will be read aloud" else "Speaker muted — text only"
    }

    fun attachUri(uri: Uri, kindHint: AttachmentKind? = null) {
        viewModelScope.launch {
            val loaded = AttachmentHelper.loadAttachment(context, uri, kindHint)
            if (loaded != null) {
                _pendingAttachment.value = loaded
                _toastMessage.value = "Attached ${loaded.kind.badge}: ${loaded.displayName}"
            } else {
                _toastMessage.value = "Could not attach selected item."
            }
        }
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    fun generateStyleRemix(sourceBitmap: Bitmap?, stylePreset: String, customPrompt: String) {
        viewModelScope.launch {
            _styleRemixState.value = AsyncResultState.Loading
            if (sourceBitmap != null) {
                val styled = runCatching { FreeImageGenerator.applyArtisticStyle(sourceBitmap, stylePreset) }
                styled.onSuccess { bmp ->
                    _styleRemixState.value = AsyncResultState.Success(bmp)
                }.onFailure { err ->
                    _styleRemixState.value = AsyncResultState.Error(err.localizedMessage ?: "Style filter failed.")
                }
            } else {
                if (!geminiService.isNetworkAvailable()) {
                    _styleRemixState.value = AsyncResultState.Error("Internet connection is required to generate a new image.")
                    return@launch
                }
                val prompt = buildString {
                    append("Artistic $stylePreset style artwork")
                    if (customPrompt.isNotBlank()) append(": ${customPrompt.trim()}")
                }
                FreeImageGenerator.generateImage(prompt)
                    .onSuccess { bmp -> _styleRemixState.value = AsyncResultState.Success(bmp) }
                    .onFailure { err -> _styleRemixState.value = AsyncResultState.Error(err.localizedMessage ?: "Image generation failed.") }
            }
        }
    }

    fun resetStyleRemix() {
        _styleRemixState.value = AsyncResultState.Idle
    }

    fun isScreenServiceEnabled(): Boolean = GoldyScreenService.isConnected

    fun openAccessibilitySettings() {
        runCatching {
            val intent = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            _toastMessage.value = "Could not open Accessibility settings."
        }
    }

    fun openDefaultAssistantSettings() {
        runCatching {
            val intent = android.content.Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val fallback = android.content.Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(fallback)
            }.onFailure {
                _toastMessage.value = "Open Phone Settings → Apps → Default apps → Digital assistant app."
            }
        }
    }

    fun openSmartLockSettings() {
        runCatching {
            val intent = android.content.Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            _toastMessage.value = "Open Phone Settings → Security → Smart Lock / Extend Unlock."
        }
    }

    fun openAppPermissionSettings() {
        runCatching {
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", context.packageName, null)
            ).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            _toastMessage.value = "Open Phone Settings → Apps → Goldy → Permissions."
        }
    }

    fun toggleConnector(id: ConnectorId, enabled: Boolean) {
        viewModelScope.launch {
            repository.setConnectorEnabled(id.key, enabled)
            _toastMessage.value = "${id.name.replace('_', ' ')} ${if (enabled) "enabled" else "disabled"}"
        }
    }

    fun runConnector(id: ConnectorId) {
        val cfg = settings.value
        val result = when (id) {
            ConnectorId.PHONE_DIALER -> connectorManager.openDialer()
            ConnectorId.CALL_MANAGER -> connectorManager.openCallLogs()
            ConnectorId.SMS_MESSAGES -> connectorManager.openSms()
            ConnectorId.WHATSAPP -> connectorManager.openWhatsApp("Hello from ${cfg.userName} via Goldy!")
            ConnectorId.INSTAGRAM -> connectorManager.openInstagramMessage()
            ConnectorId.EMAIL -> connectorManager.openEmail(subject = "Sent via Goldy")
            ConnectorId.ALARMS -> connectorManager.setAlarm(7, 0, "Good morning ${cfg.userName}")
            ConnectorId.CALENDAR -> connectorManager.openCalendarEvent("${cfg.userName}'s Event")
            ConnectorId.FLASHLIGHT -> connectorManager.setFlashlight(!connectorManager.isTorchOn())
            ConnectorId.BATTERY_INFO -> {
                refreshSystemTelemetry()
                val text = "${connectorManager.getBatterySummary()} ${connectorManager.getStorageSummary()}"
                _toastMessage.value = text
                if (cfg.autoSpeakEnabled) voiceController?.speak("${cfg.userName}, $text")
                null
            }
            ConnectorId.WIFI_SETTINGS -> connectorManager.openWifiSettings()
            ConnectorId.BLUETOOTH_SETTINGS -> connectorManager.openBluetoothSettings()
            ConnectorId.SYSTEM_SETTINGS -> connectorManager.openSystemSettings()
            ConnectorId.CAMERA -> connectorManager.openCamera()
            ConnectorId.MAPS -> connectorManager.openMaps()
            ConnectorId.YOUTUBE -> connectorManager.openYouTube()
            ConnectorId.WEB_SEARCH -> connectorManager.openWebSearch("Goldy AI assistant")
            ConnectorId.APP_LAUNCHER -> {
                openSubScreen(SubScreen.AppLauncher)
                null
            }
        }
        _torchRefreshTick.value += 1
        result?.let {
            _toastMessage.value = it.message
            viewModelScope.launch { repository.markConnectorUsed(id.key) }
        }
    }

    fun sendWhatsApp(recipient: String, message: String) {
        val res = connectorManager.sendWhatsAppMessage(recipient, message)
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.WHATSAPP.key) }
    }

    fun sendInstagramDm(username: String, message: String) {
        val res = connectorManager.openInstagramMessage(username, message)
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.INSTAGRAM.key) }
    }

    fun sendEmailDraft(to: String, subject: String, body: String) {
        val res = connectorManager.openEmail(subject = subject, body = body, toOrName = to)
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.EMAIL.key) }
    }

    fun placeDirectCall(target: String) {
        val res = connectorManager.placeCall(target)
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.CALL_MANAGER.key) }
    }

    fun answerIncomingCall() {
        val res = connectorManager.answerIncomingCall()
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.CALL_MANAGER.key) }
    }

    fun endCurrentCall() {
        val res = connectorManager.endCurrentCall()
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.CALL_MANAGER.key) }
    }

    fun openCallHistory() {
        val res = connectorManager.openCallLogs()
        _toastMessage.value = res.message
        _torchRefreshTick.value += 1
        viewModelScope.launch { repository.markConnectorUsed(ConnectorId.CALL_MANAGER.key) }
    }

    fun launchInstalledApp(app: LaunchableApp) {
        val res = connectorManager.launchAppPackage(app.packageName, app.label)
        _toastMessage.value = res.message
    }

    // App Maker
    fun generateApp(idea: String, framework: String) {
        val cleanIdea = idea.trim()
        if (cleanIdea.isEmpty()) {
            _appMakerState.value = AsyncResultState.Error("Please describe your app idea first.")
            return
        }
        val cfg = settings.value
        _appMakerState.value = AsyncResultState.Loading
        viewModelScope.launch {
            var engine = "LOCAL"
            val code = if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
                val aiRes = geminiService.generateAppCode(cleanIdea, framework, cfg.userName)
                if (aiRes.isSuccess) {
                    engine = "GEMINI"
                    aiRes.getOrThrow()
                } else {
                    _toastMessage.value = "AI unavailable; generated offline starter instead."
                    localEngine.generateAppOffline(cleanIdea, framework, cfg.userName)
                }
            } else {
                localEngine.generateAppOffline(cleanIdea, framework, cfg.userName)
            }

            val project = GeneratedProjectEntity(
                type = "APP",
                title = cleanIdea.take(40),
                prompt = cleanIdea,
                framework = framework,
                codeContent = code,
                engineBadge = engine
            )
            val id = repository.saveProject(project)
            _appMakerState.value = AsyncResultState.Success(project.copy(id = id))
        }
    }

    // Website Maker
    fun generateWebsite(idea: String, stylePreset: String) {
        val cleanIdea = idea.trim()
        if (cleanIdea.isEmpty()) {
            _websiteMakerState.value = AsyncResultState.Error("Please describe your website idea first.")
            return
        }
        val cfg = settings.value
        _websiteMakerState.value = AsyncResultState.Loading
        viewModelScope.launch {
            var engine = "LOCAL"
            val html = if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
                val aiRes = geminiService.generateWebsiteHtml(cleanIdea, stylePreset, cfg.userName)
                if (aiRes.isSuccess) {
                    engine = "GEMINI"
                    aiRes.getOrThrow()
                } else {
                    _toastMessage.value = "AI unavailable; generated offline responsive site instead."
                    localEngine.generateWebsiteOffline(cleanIdea, stylePreset, cfg.userName)
                }
            } else {
                localEngine.generateWebsiteOffline(cleanIdea, stylePreset, cfg.userName)
            }

            val project = GeneratedProjectEntity(
                type = "WEBSITE",
                title = cleanIdea.take(40),
                prompt = cleanIdea,
                framework = stylePreset,
                codeContent = html,
                engineBadge = engine
            )
            val id = repository.saveProject(project)
            _websiteMakerState.value = AsyncResultState.Success(project.copy(id = id))
        }
    }

    // Coding Studio (Generate, Debug & Fix, Explain, Refactor)
    fun runCodingTask(
        instruction: String,
        codeSnippet: String,
        targetLanguage: String,
        taskType: String
    ) {
        val cleanInstruction = instruction.trim()
        val cleanSnippet = codeSnippet.trim()
        if (cleanInstruction.isEmpty() && cleanSnippet.isEmpty()) {
            _codingStudioState.value = AsyncResultState.Error("Please enter an instruction or paste code to analyze.")
            return
        }
        val cfg = settings.value
        _codingStudioState.value = AsyncResultState.Loading
        viewModelScope.launch {
            var engine = "LOCAL"
            val output = if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
                val aiRes = geminiService.processCodingTask(
                    instruction = cleanInstruction,
                    codeSnippet = cleanSnippet,
                    targetLanguage = targetLanguage,
                    taskType = taskType,
                    userName = cfg.userName
                )
                if (aiRes.isSuccess) {
                    engine = "GEMINI"
                    aiRes.getOrThrow()
                } else {
                    _toastMessage.value = "AI offline; generated offline coding response instead."
                    localEngine.processCodingOffline(cleanInstruction, cleanSnippet, targetLanguage, taskType, cfg.userName)
                }
            } else {
                localEngine.processCodingOffline(cleanInstruction, cleanSnippet, targetLanguage, taskType, cfg.userName)
            }

            val titleDesc = if (cleanInstruction.isNotBlank()) cleanInstruction.take(40)
            else "${taskType.lowercase().replaceFirstChar { it.uppercase() }} $targetLanguage"

            val project = GeneratedProjectEntity(
                type = "CODE",
                title = titleDesc,
                prompt = listOfNotNull(
                    "[$taskType] $targetLanguage",
                    cleanInstruction.takeIf { it.isNotBlank() },
                    if (cleanSnippet.isNotBlank()) "(code snippet included)" else null
                ).joinToString(" • "),
                framework = targetLanguage,
                codeContent = output,
                engineBadge = engine
            )
            val id = repository.saveProject(project)
            _codingStudioState.value = AsyncResultState.Success(project.copy(id = id))
        }
    }

    fun resetCodingStudioState() {
        _codingStudioState.value = AsyncResultState.Idle
    }

    // GitHub Skills
    fun searchGitHubSkills(query: String, authToken: String? = null) {
        _githubSearchState.value = AsyncResultState.Loading
        viewModelScope.launch {
            val res = githubRepo.searchRepositories(query, authToken)
            res.onSuccess { list ->
                _githubSearchState.value = AsyncResultState.Success(list)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _githubSearchState.value = AsyncResultState.Error(err.localizedMessage ?: "GitHub search failed.")
            }
        }
    }

    fun importGitHubSkill(urlOrRepo: String, authToken: String? = null) {
        _githubImportState.value = AsyncResultState.Loading
        viewModelScope.launch {
            val res = githubRepo.importSkillFromUrl(urlOrRepo, authToken)
            res.onSuccess { skill ->
                val savedId = repository.addSkill(skill)
                val saved = skill.copy(id = savedId)
                _githubImportState.value = AsyncResultState.Success(saved)
                _toastMessage.value = "Installed skill '${saved.name}' for offline use!"
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _githubImportState.value = AsyncResultState.Error(err.localizedMessage ?: "Import failed.")
            }
        }
    }

    fun resetGitHubImportState() {
        _githubImportState.value = AsyncResultState.Idle
    }

    fun addCustomSkill(name: String, description: String, triggers: String, instructions: String) {
        if (name.isBlank() || instructions.isBlank()) {
            _toastMessage.value = "Name and instructions are required."
            return
        }
        viewModelScope.launch {
            repository.addSkill(
                SkillEntity(
                    name = name.trim(),
                    description = description.trim().ifBlank { "Custom local skill for ${settings.value.userName}" },
                    category = "CUSTOM",
                    triggerKeywords = triggers.trim().ifBlank { name.trim().lowercase() },
                    instructions = instructions.trim(),
                    isEnabled = true,
                    isBuiltIn = false
                )
            )
            _toastMessage.value = "Saved custom skill '$name' offline!"
        }
    }

    fun toggleSkillEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.setSkillEnabled(id, enabled) }
    }

    fun deleteCustomSkill(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomSkill(id)
            _toastMessage.value = "Skill removed."
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch {
            repository.deleteProject(id)
            if (_subScreen.value is SubScreen.ProjectViewer) {
                _subScreen.value = null
            }
            _toastMessage.value = "Project deleted."
        }
    }

    // Settings updates
    fun updateUserName(name: String) {
        settingsRepo.update { it.copy(userName = name) }
    }

    fun updateWakeWord(wakeWord: String) {
        settingsRepo.update { it.copy(wakeWord = wakeWord) }
    }

    fun updateLanguage(language: AssistantLanguage) {
        settingsRepo.update { it.copy(language = language) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(language, cfg.speechRate, cfg.speechPitch, cfg.voiceTone, cfg.preferredSystemVoice)
    }

    fun updateVoiceTone(tone: VoiceTone, announce: Boolean = true) {
        settingsRepo.update { it.copy(voiceTone = tone) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, cfg.speechRate, cfg.speechPitch, tone, cfg.preferredSystemVoice)
        if (announce) {
            _toastMessage.value = "Voice tone: ${tone.displayName}"
        }
    }

    fun cycleVoiceTone() {
        val tones = VoiceTone.entries
        val next = tones[(tones.indexOf(settings.value.voiceTone) + 1) % tones.size]
        updateVoiceTone(next, announce = true)
    }

    fun refreshDeviceVoices() {
        val list = voiceController?.getAvailableSystemVoices().orEmpty()
        _deviceTtsVoices.value = list
        _toastMessage.value = if (list.isEmpty()) {
            "Phone TTS voices loading… try again in a second."
        } else {
            "Found ${list.size} system voice(s) on your phone!"
        }
    }

    fun selectSystemVoice(voiceName: String) {
        val clean = voiceName.ifBlank { "Auto" }
        settingsRepo.update {
            it.copy(preferredSystemVoice = clean, useAiFemaleVoice = false)
        }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(
            language = cfg.language,
            rate = cfg.speechRate,
            pitch = cfg.speechPitch,
            tone = cfg.voiceTone,
            systemVoiceName = clean
        )
        val matched = _deviceTtsVoices.value.firstOrNull { it.voiceName == clean }
        val label = if (clean == "Auto") "Auto (Best Phone Offline Voice)"
        else matched?.let { "${it.languageLabel} • ${it.displayTitle}" } ?: clean
        _toastMessage.value = "Phone Voice set: $label"
        val sample = if (matched?.languageLabel?.startsWith("Hindi", ignoreCase = true) == true) {
            "नमस्ते ${cfg.userName} सर! अब मैं आपके फोन की इस आवाज़ में बात करूँगी।"
        } else {
            "Ji ${cfg.userName} Sir! Ab main aapke phone ki ye offline voice use kar rahi hoon."
        }
        speakWithTone(sample)
    }

    fun updateUseAiFemaleVoice(enabled: Boolean) {
        settingsRepo.update { it.copy(useAiFemaleVoice = enabled) }
        _toastMessage.value = if (enabled) {
            "Expressive AI Studio voice enabled"
        } else {
            "Using phone offline voice (zero API key needed)"
        }
    }

    fun updatePreferredGeminiVoice(voiceId: String) {
        val chosen = com.example.data.GeminiStudioVoice.fromId(voiceId)
        settingsRepo.update {
            it.copy(preferredGeminiVoice = chosen.voiceId, useAiFemaleVoice = true)
        }
        val cfg = settings.value
        _toastMessage.value = "Gemini Studio Voice: ${chosen.displayName}"
        speakWithTone("Ji ${cfg.userName} Sir! Ab main ${chosen.voiceId} Studio voice mein bol rahi hoon.")
    }

    fun updateEngineMode(mode: EngineMode) {
        settingsRepo.update { it.copy(engineMode = mode) }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        settingsRepo.update { it.copy(autoSpeakEnabled = enabled) }
    }

    fun toggleSubtitles() {
        val next = !settings.value.subtitlesEnabled
        updateSubtitlesEnabled(next)
        _toastMessage.value = if (next) "Live Subtitles (CC) ON" else "Live Subtitles OFF"
    }

    fun updateSubtitlesEnabled(enabled: Boolean) {
        settingsRepo.update { it.copy(subtitlesEnabled = enabled) }
        if (!enabled) {
            liveSubtitleJob?.cancel()
            _liveSpeakingCaption.value = ""
        }
    }

    fun updateSpeechRate(rate: Float) {
        settingsRepo.update { it.copy(speechRate = rate) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, rate, cfg.speechPitch, cfg.voiceTone, cfg.preferredSystemVoice)
    }

    fun updateSpeechPitch(pitch: Float) {
        settingsRepo.update { it.copy(speechPitch = pitch) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, cfg.speechRate, pitch, cfg.voiceTone, cfg.preferredSystemVoice)
    }

    fun updateDarkTheme(dark: Boolean) {
        val nextStyle = if (dark) AppThemeStyle.OBSIDIAN_DARK else AppThemeStyle.CLEAN_LIGHT
        settingsRepo.update { it.copy(darkTheme = dark, themeStyle = nextStyle) }
    }

    fun updateThemeStyle(style: AppThemeStyle) {
        settingsRepo.update {
            it.copy(themeStyle = style, darkTheme = style == AppThemeStyle.OBSIDIAN_DARK)
        }
        _toastMessage.value = "Theme: ${style.displayName}"
    }

    fun cycleThemeStyle() {
        val styles = AppThemeStyle.entries
        val next = styles[(styles.indexOf(settings.value.themeStyle) + 1) % styles.size]
        updateThemeStyle(next)
    }

    fun testVoiceGreeting() {
        val cfg = settings.value
        val msg = localEngine.sampleForTone(cfg.userName, cfg.language, cfg.voiceTone)
        speakWithTone(msg)
        _toastMessage.value = "${cfg.voiceTone.displayName} Tone: $msg"
    }

    fun openSystemTtsSettings() {
        GoldyVoiceController.openAndroidTtsSettings(context)
    }

    fun updateLocalAiEndpoint(endpoint: String) {
        settingsRepo.update { it.copy(localAiEndpoint = endpoint) }
    }

    fun updateGeminiApiKey(key: String) {
        settingsRepo.update { it.copy(geminiApiKey = key.trim()) }
    }

    fun testGeminiApiKey() {
        viewModelScope.launch {
            _toastMessage.value = "Testing Gemini API key…"
            val res = geminiService.testApiKey()
            _toastMessage.value = res.fold(
                onSuccess = { msg -> "✅ $msg" },
                onFailure = { err -> "❌ Key test failed: ${err.localizedMessage ?: "Invalid key"}" }
            )
        }
    }

    fun canDrawOverlay(): Boolean = GoldyFloatingOverlayService.canDrawOverlay(context)

    fun openOverlayPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            // Try direct Goldy overlay page first; if OEM hides/blocks it, fall back to full list / App Info
            runCatching {
                val intent = android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(intent)
                _toastMessage.value = "Option missing? Open App Info → ⋮ → Allow restricted settings."
            }.onFailure {
                openOverlayAppListSettings()
            }
        }
    }

    fun openOverlayAppListSettings() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            runCatching {
                val intent = android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(intent)
                _toastMessage.value = "List mein 'Goldy' dhundho aur Allow ON karo!"
            }.onFailure {
                openAppInfoSettings()
            }
        }
    }

    fun openAppInfoSettings() {
        runCatching {
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            _toastMessage.value = "Top-right ⋮ → Allow restricted settings → phir Display over other apps ON karo!"
        }.onFailure {
            _toastMessage.value = "Open Phone Settings → Apps → Goldy → Display over other apps."
        }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        if (enabled && !canDrawOverlay()) {
            _toastMessage.value = "First allow 'Display over other apps' for Goldy."
            openOverlayPermission()
            return
        }
        val autoWake = enabled && hasMicPermissionInternal()
        settingsRepo.update {
            it.copy(
                floatingOverlayEnabled = enabled,
                wakeWordEnabled = if (autoWake) true else it.wakeWordEnabled
            )
        }
        if (enabled) {
            GoldyFloatingOverlayService.start(context)
            GoldyFloatingOverlayService.notifyWakeSettingChanged(context)
            _toastMessage.value = "Gemini Floating Orb enabled — say \"${settings.value.wakeWord}\" anytime!"
        } else {
            GoldyFloatingOverlayService.stop(context)
            _toastMessage.value = "Floating Orb turned off."
        }
    }

    fun setAutoAnswerCallsEnabled(enabled: Boolean) {
        settingsRepo.update { it.copy(autoAnswerCalls = enabled) }
        _toastMessage.value = if (enabled) {
            "Auto-Answer Calls ON — ringing calls will be answered automatically."
        } else {
            "Auto-Answer Calls OFF."
        }
    }

    fun refreshUltraPack() {
        viewModelScope.launch(Dispatchers.IO) {
            _ultraPackInfo.value = UltraPackManager.info(context)
        }
    }

    fun downloadUltraPack() {
        viewModelScope.launch {
            _ultraPackProgress.value = 1
            val res = UltraPackManager.downloadAndInstall(
                context = context,
                url = UltraPackManager.defaultDownloadUrl
            ) { pct -> _ultraPackProgress.value = pct }
            _ultraPackProgress.value = null
            res.fold(
                onSuccess = { info ->
                    _ultraPackInfo.value = info
                    _toastMessage.value = "Ultra Pack installed (v${info.version}, ${info.totalFiles} files)!"
                },
                onFailure = { err ->
                    _toastMessage.value = "Ultra Pack download failed: ${err.localizedMessage ?: "Check internet"}"
                }
            )
        }
    }

    fun attachUltraPack(uri: Uri) {
        viewModelScope.launch {
            _ultraPackProgress.value = 20
            val res = UltraPackManager.attachFromUri(context, uri)
            _ultraPackProgress.value = null
            res.fold(
                onSuccess = { info ->
                    _ultraPackInfo.value = info
                    _toastMessage.value = "Attached Ultra Pack v${info.version} (${info.modelCount} 3D models, ${info.blueprintCount} blueprints)!"
                },
                onFailure = { err ->
                    _toastMessage.value = "Invalid Ultra Pack zip: ${err.localizedMessage}"
                }
            )
        }
    }

    fun exportUltraPack() {
        viewModelScope.launch(Dispatchers.IO) {
            val file = UltraPackManager.exportInstalledPack(context)
            if (file == null) {
                _toastMessage.value = "Install or attach an Ultra Pack first."
                return@launch
            }
            runCatching {
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(
                    android.content.Intent.createChooser(share, "Share Goldy Ultra Pack")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure {
                _toastMessage.value = "Export failed: ${it.localizedMessage}"
            }
        }
    }

    fun readHtmlOrZipFromUri(uri: Uri): Pair<String, String>? {
        return runCatching {
            var fileName = "imported_file"
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIdx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        val name = it.getString(nameIdx)
                        if (!name.isNullOrBlank()) fileName = name
                    }
                }
            }

            val isZip = fileName.endsWith(".zip", ignoreCase = true) ||
                context.contentResolver.getType(uri)?.contains("zip", ignoreCase = true) == true

            if (isZip) {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return null
                ZipInputStream(inputStream).use { zis ->
                    var entry = zis.nextEntry
                    var htmlFound: String? = null
                    var fallbackHtml: String? = null
                    while (entry != null) {
                        val entryName = entry.name.lowercase()
                        if (!entry.isDirectory && (entryName.endsWith(".html") || entryName.endsWith(".htm"))) {
                            val content = zis.bufferedReader(Charsets.UTF_8).readText()
                            if (entryName.endsWith("index.html") || entryName.endsWith("index.htm")) {
                                htmlFound = content
                                break
                            } else if (fallbackHtml == null) {
                                fallbackHtml = content
                            }
                        }
                        entry = zis.nextEntry
                    }
                    val resolvedHtml = htmlFound ?: fallbackHtml
                    if (resolvedHtml != null) {
                        Pair(fileName, resolvedHtml)
                    } else {
                        _toastMessage.value = "No HTML file found inside ZIP archive."
                        null
                    }
                }
            } else {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return null
                val content = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                Pair(fileName, content)
            }
        }.getOrElse { err ->
            _toastMessage.value = "Failed to read file: ${err.localizedMessage}"
            null
        }
    }

    fun saveThreeDProject(title: String, prompt: String, htmlContent: String) {
        viewModelScope.launch {
            repository.saveProject(
                GeneratedProjectEntity(
                    type = "3D_MODEL",
                    title = title,
                    prompt = prompt,
                    framework = "HTML5 Canvas 3D",
                    codeContent = htmlContent,
                    engineBadge = "3D"
                )
            )
            _toastMessage.value = "3D Model '$title' saved to builds!"
        }
    }

    fun saveConvertedApkProject(title: String, packageName: String, htmlCode: String) {
        viewModelScope.launch {
            val standaloneSource = generateStandaloneApkProjectSource(title, packageName, htmlCode)
            repository.saveProject(
                GeneratedProjectEntity(
                    type = "APK_CONVERTED",
                    title = title,
                    prompt = "Converted APK project for $packageName",
                    framework = "WebView APK",
                    codeContent = standaloneSource,
                    engineBadge = "LOCAL"
                )
            )
            _toastMessage.value = "APK project '$title' saved! View in Skills tab."
        }
    }

    fun deleteChatMessage(id: Long) {
        viewModelScope.launch {
            if (_speakingMessageId.value == id) {
                voiceController?.stopSpeaking()
                _speakingMessageId.value = null
            }
            repository.deleteMessage(id)
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChat()
            _toastMessage.value = "Chat history cleared."
        }
    }

    fun clearSavedProjects() {
        viewModelScope.launch {
            repository.clearProjects()
            _toastMessage.value = "Saved builds cleared."
        }
    }

    // ========================================================================
    // AI POWER STUDIOS: CALCULATOR, DEEP RESEARCH & IMAGE CREATOR
    // ========================================================================
    fun solveCalculation(expression: String) {
        viewModelScope.launch {
            _calculatorState.value = AsyncResultState.Loading
            val cfg = settings.value
            if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
                geminiService.solveMathCalculation(expression, cfg.userName)
                    .onSuccess { res -> _calculatorState.value = AsyncResultState.Success(res) }
                    .onFailure {
                        val offlineRes = localEngine.processMathCalculationOffline(expression, cfg.userName)
                        _calculatorState.value = AsyncResultState.Success(offlineRes)
                    }
            } else {
                val offlineRes = localEngine.processMathCalculationOffline(expression, cfg.userName)
                _calculatorState.value = AsyncResultState.Success(offlineRes)
            }
        }
    }

    fun resetCalculatorState() {
        _calculatorState.value = AsyncResultState.Idle
    }

    fun runDeepResearch(topic: String) {
        viewModelScope.launch {
            _deepResearchState.value = AsyncResultState.Loading
            val cfg = settings.value
            if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
                val web = InternetExplorerService.searchLiveWeb(topic, preferHindi = cfg.language == AssistantLanguage.HINDI)
                val webCtx = if (web != null) "${web.title}: ${web.summary}" else "Knowledge dossier on $topic"
                geminiService.conductDeepResearch(topic, webCtx, cfg.userName)
                    .onSuccess { res -> _deepResearchState.value = AsyncResultState.Success(res) }
                    .onFailure {
                        val offlineRes = localEngine.processDeepResearchOffline(topic, cfg.userName)
                        _deepResearchState.value = AsyncResultState.Success(offlineRes)
                    }
            } else {
                val offlineRes = localEngine.processDeepResearchOffline(topic, cfg.userName)
                _deepResearchState.value = AsyncResultState.Success(offlineRes)
            }
        }
    }

    fun resetDeepResearchState() {
        _deepResearchState.value = AsyncResultState.Idle
    }

    fun generateAiImage(prompt: String) {
        generateDirectedAiImage(
            rawPrompt = prompt,
            enhancedPrompt = prompt,
            width = 768,
            height = 768,
            seed = null,
            referenceBitmap = null
        )
    }

    fun generateDirectedAiImage(
        rawPrompt: String,
        enhancedPrompt: String,
        width: Int = 768,
        height: Int = 768,
        seed: Int? = null,
        referenceBitmap: android.graphics.Bitmap? = null
    ) {
        val cleanPrompt = enhancedPrompt.ifBlank { rawPrompt }.trim()
        if (cleanPrompt.isEmpty()) {
            _imageCreatorState.value = AsyncResultState.Error("Please enter a creative prompt first.")
            return
        }
        _imageCreatorState.value = AsyncResultState.Loading
        viewModelScope.launch {
            if (referenceBitmap != null) {
                val editedResult = if (geminiService.isNetworkAvailable() && geminiService.hasApiKey()) {
                    geminiService.editPhotoWithCloud(cleanPrompt, referenceBitmap)
                } else {
                    Result.success(
                        FreeImageGenerator.applyAnimeStyle(
                            referenceBitmap,
                            ghibli = cleanPrompt.contains("ghibli", ignoreCase = true) ||
                                cleanPrompt.contains("anime", ignoreCase = true)
                        )
                    )
                }
                editedResult
                    .onSuccess { bmp ->
                        _imageCreatorState.value = AsyncResultState.Success(ImageCreationResult(rawPrompt, bmp))
                    }
                    .onFailure {
                        val localStyled = FreeImageGenerator.applyAnimeStyle(referenceBitmap, ghibli = true)
                        _imageCreatorState.value = AsyncResultState.Success(ImageCreationResult(rawPrompt, localStyled))
                    }
                return@launch
            }

            if (!geminiService.isNetworkAvailable()) {
                val offlineArt = FreeImageGenerator.generateProceduralArtwork(cleanPrompt)
                _imageCreatorState.value = AsyncResultState.Success(ImageCreationResult(rawPrompt, offlineArt))
                return@launch
            }

            // Try Gemini Imagen/Nano Banana when cloud AI is configured, then FreeImageGenerator Flux/Horde
            if (settings.value.engineMode == EngineMode.HYBRID && geminiService.isCloudReady()) {
                val cloudBmp = geminiService.generateAiImage(cleanPrompt).getOrNull()
                if (cloudBmp != null) {
                    _imageCreatorState.value = AsyncResultState.Success(ImageCreationResult(rawPrompt, cloudBmp))
                    return@launch
                }
            }

            FreeImageGenerator.generateImage(cleanPrompt, width = width, height = height, seed = seed)
                .onSuccess { bmp ->
                    _imageCreatorState.value = AsyncResultState.Success(ImageCreationResult(rawPrompt, bmp))
                }
                .onFailure { err ->
                    _imageCreatorState.value = AsyncResultState.Error(err.localizedMessage ?: "Image generation failed.")
                }
        }
    }

    fun resetImageCreatorState() {
        _imageCreatorState.value = AsyncResultState.Idle
    }

    // ========================================================================
    // EXTERNAL DATA PACK (OBB / LOCAL KNOWLEDGE FILE) MANAGEMENT
    // ========================================================================
    fun connectDataPack(uri: Uri) {
        _dataPackStatus.value = _dataPackStatus.value.copy(
            isVerifying = true,
            statusNote = "Connecting and checking file…"
        )
        viewModelScope.launch {
            val status = dataPackManager.connectAndInspect(uri, takePermission = true)
            _dataPackStatus.value = status
            if (status.isConnected) {
                settingsRepo.update {
                    it.copy(
                        dataPackUri = status.uriString.orEmpty(),
                        dataPackName = status.displayName.orEmpty(),
                        dataPackSizeBytes = status.sizeBytes,
                        dataPackMimeType = status.mimeType
                    )
                }
                val label = status.displayName ?: "Data pack"
                showToast("Connected: $label (${status.formattedSize})")
            } else {
                showToast(status.error ?: "Could not access selected file.")
            }
        }
    }

    fun reverifyDataPack() {
        val currentUri = settings.value.dataPackUri
        if (currentUri.isBlank()) {
            _dataPackStatus.value = DataPackStatus()
            return
        }
        _dataPackStatus.value = _dataPackStatus.value.copy(
            isVerifying = true,
            statusNote = "Re-checking connected file…"
        )
        viewModelScope.launch {
            val status = dataPackManager.reverify(currentUri)
            _dataPackStatus.value = status
            if (status.isConnected) {
                settingsRepo.update {
                    it.copy(
                        dataPackName = status.displayName.orEmpty(),
                        dataPackSizeBytes = status.sizeBytes,
                        dataPackMimeType = status.mimeType
                    )
                }
                showToast("Verified: ${status.displayName ?: "Data pack"} (${status.formattedSize})")
            } else {
                showToast("Data file missing or inaccessible. Please select it again.")
            }
        }
    }

    fun disconnectDataPack() {
        val currentUri = settings.value.dataPackUri
        dataPackManager.disconnect(currentUri)
        settingsRepo.update {
            it.copy(
                dataPackUri = "",
                dataPackName = "",
                dataPackSizeBytes = 0L,
                dataPackMimeType = ""
            )
        }
        _dataPackStatus.value = DataPackStatus()
        showToast("External data pack disconnected.")
    }

    // ========================================================================
    // DETERMINISTIC RULE-BASED AI AUTOMATION
    // ========================================================================
    fun toggleAutomationRule(ruleId: String, enabled: Boolean) {
        val updated = _automationRules.value.map {
            if (it.id == ruleId) it.copy(isEnabled = enabled) else it
        }
        _automationRules.value = updated
        automationEngine.saveRules(updated)
    }

    fun runAutomationRule(rule: AutomationRule) {
        viewModelScope.launch {
            val outcome = automationEngine.executeRule(rule, rule.triggerPhrase)
            _torchRefreshTick.value += 1
            _automationLogs.value = (listOf(outcome.logEntry) + _automationLogs.value).take(20)
            val cfg = settings.value
            repository.addMessage(
                role = "goldy",
                text = outcome.reply,
                languageCode = cfg.language.code,
                engineBadge = "AUTO",
                connectorAction = outcome.actionLabel
            )
            showToast(outcome.reply.take(80))
            if (cfg.autoSpeakEnabled) {
                speakWithTone(outcome.reply)
            }
        }
    }

    fun addAutomationRule(
        title: String,
        triggerPhrase: String,
        matchMode: AutomationMatchMode,
        action: AutomationActionType,
        parameter: String,
        fixedReply: String
    ) {
        val newRule = AutomationRule(
            title = title.trim().ifBlank { triggerPhrase.trim() },
            triggerPhrase = triggerPhrase.trim().lowercase(),
            matchMode = matchMode,
            action = action,
            parameter = parameter.trim(),
            fixedReply = fixedReply.trim(),
            isEnabled = true,
            isBuiltIn = false
        )
        val updated = listOf(newRule) + _automationRules.value
        _automationRules.value = updated
        automationEngine.saveRules(updated)
        showToast("Added rule \"${newRule.title}\"")
    }

    fun deleteAutomationRule(ruleId: String) {
        val updated = _automationRules.value.filterNot { it.id == ruleId && !it.isBuiltIn }
        _automationRules.value = updated
        automationEngine.saveRules(updated)
        showToast("Automation rule deleted.")
    }

    fun resetAutomationDefaults() {
        val defaults = automationEngine.builtInRules()
        _automationRules.value = defaults
        automationEngine.saveRules(defaults)
        showToast("Default fixed rules restored.")
    }

    // ========================================================================
    // ADAPTIVE AUTONOMOUS AI AGENT (Plan -> Execute -> Reflect -> Adapt)
    // ========================================================================
    fun toggleAgentAutoPilot(enabled: Boolean) {
        adaptiveAgentEngine.saveAutoPilot(enabled)
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(autoPilot = enabled)
    }

    fun runAdaptiveAgentGoal(goal: String) {
        val cleanGoal = goal.trim()
        if (cleanGoal.isEmpty()) return
        val currentState = _adaptiveAgentState.value
        val cfg = settings.value
        val hasPack = _dataPackStatus.value.isConnected && _dataPackStatus.value.isTextKnowledge
        val packName = _dataPackStatus.value.displayName.takeIf { _dataPackStatus.value.isConnected }

        val initialRun = AgentRunSnapshot(goal = cleanGoal, isRunning = true)
        _adaptiveAgentState.value = currentState.copy(activeRun = initialRun)

        viewModelScope.launch {
            val lessonTexts = currentState.memoryLessons.take(8).map { it.text }
            val deviceCtx = adaptiveAgentEngine.buildDeviceContextSummary(packName)

            var usedCloud = false
            val plannedSteps: List<AgentStep> = if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
                val cloudRaw = geminiService.planAutonomousAgentGoal(
                    goal = cleanGoal,
                    deviceContext = deviceCtx,
                    learnedLessons = lessonTexts,
                    userName = cfg.userName
                ).getOrNull()
                val parsed = if (!cloudRaw.isNullOrBlank()) adaptiveAgentEngine.parseCloudPlan(cloudRaw) else emptyList()
                if (parsed.isNotEmpty()) {
                    usedCloud = true
                    parsed
                } else {
                    adaptiveAgentEngine.buildHeuristicPlan(cleanGoal, hasPack, currentState.toolScores)
                }
            } else {
                adaptiveAgentEngine.buildHeuristicPlan(cleanGoal, hasPack, currentState.toolScores)
            }

            val needsConfirm = !_adaptiveAgentState.value.autoPilot && plannedSteps.any { it.tool.isExternalOrHardware }
            val stagedRun = initialRun.copy(
                usedCloudPlanner = usedCloud,
                steps = plannedSteps,
                isRunning = !needsConfirm,
                awaitingConfirmation = needsConfirm
            )
            _adaptiveAgentState.value = _adaptiveAgentState.value.copy(activeRun = stagedRun)

            if (!needsConfirm) {
                executeStagedAgentPlan(stagedRun)
            }
        }
    }

    fun confirmPendingAgentPlan() {
        val run = _adaptiveAgentState.value.activeRun ?: return
        if (!run.awaitingConfirmation) return
        val resumed = run.copy(awaitingConfirmation = false, isRunning = true)
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(activeRun = resumed)
        viewModelScope.launch { executeStagedAgentPlan(resumed) }
    }

    fun cancelPendingAgentPlan() {
        val run = _adaptiveAgentState.value.activeRun ?: return
        val skipped = run.copy(
            awaitingConfirmation = false,
            isRunning = false,
            steps = run.steps.map { it.copy(status = AgentStepStatus.SKIPPED, observation = "Skipped by user") },
            finalAnswer = "Plan skipped. You can adjust the goal or turn on Auto-Pilot for autonomous execution."
        )
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(activeRun = skipped)
    }

    private suspend fun executeStagedAgentPlan(stagedRun: AgentRunSnapshot) {
        val cfg = settings.value
        val preferHindi = cfg.language == AssistantLanguage.HINDI
        var workingSteps = stagedRun.steps
        var scores = _adaptiveAgentState.value.toolScores
        val observationLines = mutableListOf<String>()

        for (i in workingSteps.indices) {
            workingSteps = workingSteps.mapIndexed { idx, s ->
                if (idx == i) s.copy(status = AgentStepStatus.RUNNING) else s
            }
            _adaptiveAgentState.value = _adaptiveAgentState.value.copy(
                activeRun = stagedRun.copy(steps = workingSteps, isRunning = true)
            )

            val step = workingSteps[i]
            val (ok, obs) = adaptiveAgentEngine.executeStep(step, preferHindi)
            scores = adaptiveAgentEngine.updateToolOutcome(scores, step.tool, success = ok)
            observationLines += "${step.tool.label}: $obs"

            workingSteps = workingSteps.mapIndexed { idx, s ->
                if (idx == i) s.copy(
                    status = if (ok) AgentStepStatus.DONE else AgentStepStatus.FAILED,
                    observation = obs
                ) else s
            }
            _adaptiveAgentState.value = _adaptiveAgentState.value.copy(
                toolScores = scores,
                activeRun = stagedRun.copy(steps = workingSteps, isRunning = true)
            )
            _torchRefreshTick.value += 1
        }

        val obsBlock = observationLines.joinToString("\n") { "- $it" }
        val lessonTexts = _adaptiveAgentState.value.memoryLessons.take(8).map { it.text }
        val (answer, newLesson) = if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()) {
            geminiService.synthesizeAutonomousAgentResult(
                goal = stagedRun.goal,
                observations = obsBlock,
                learnedLessons = lessonTexts,
                userName = cfg.userName,
                language = cfg.language
            ).getOrElse {
                val fallback = "Completed ${workingSteps.count { it.status == AgentStepStatus.DONE }}/${workingSteps.size} steps:\n" +
                    observationLines.joinToString("\n") { "• $it" }
                fallback to ""
            }
        } else {
            val fallback = "Completed ${workingSteps.count { it.status == AgentStepStatus.DONE }}/${workingSteps.size} autonomous steps:\n" +
                observationLines.joinToString("\n") { "• $it" }
            fallback to ""
        }

        var lessons = _adaptiveAgentState.value.memoryLessons
        if (newLesson.isNotBlank()) {
            lessons = adaptiveAgentEngine.recordLesson(lessons, newLesson, source = "Experience")
        }

        val finished = stagedRun.copy(
            steps = workingSteps,
            isRunning = false,
            finalAnswer = answer,
            learnedLesson = newLesson
        )
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(
            activeRun = finished,
            recentRuns = (listOf(finished) + _adaptiveAgentState.value.recentRuns).take(10),
            memoryLessons = lessons,
            toolScores = scores
        )
        repository.addMessage(
            role = "goldy",
            text = answer,
            languageCode = cfg.language.code,
            engineBadge = "AGENT",
            connectorAction = "Adaptive Agent • ${workingSteps.size} steps"
        )
        if (cfg.autoSpeakEnabled) {
            speakWithTone(answer.take(280))
        }
    }

    fun submitAgentFeedback(runId: String, helpful: Boolean, note: String) {
        val run = _adaptiveAgentState.value.activeRun?.takeIf { it.id == runId } ?: return
        var scores = _adaptiveAgentState.value.toolScores
        run.steps.forEach { step ->
            scores = adaptiveAgentEngine.updateToolOutcome(
                existing = scores,
                tool = step.tool,
                success = step.status == AgentStepStatus.DONE,
                helpfulDelta = if (helpful) 1 else 0,
                negativeDelta = if (!helpful) 1 else 0
            )
        }
        var lessons = _adaptiveAgentState.value.memoryLessons
        if (!helpful && note.isNotBlank()) {
            lessons = adaptiveAgentEngine.recordLesson(lessons, note, source = "Feedback")
        } else if (helpful && run.learnedLesson.isNotBlank()) {
            lessons = adaptiveAgentEngine.recordLesson(lessons, run.learnedLesson, source = "Feedback")
        }
        val updatedRun = run.copy(feedbackGiven = if (helpful) 1 else -1)
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(
            activeRun = updatedRun,
            memoryLessons = lessons,
            toolScores = scores
        )
        showToast(if (helpful) "Agent reinforced from your feedback!" else "Lesson saved — agent will adapt next time!")
    }

    fun addAgentLesson(text: String) {
        val updated = adaptiveAgentEngine.recordLesson(_adaptiveAgentState.value.memoryLessons, text, source = "Taught")
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(memoryLessons = updated)
        showToast("Lesson added to adaptive memory.")
    }

    fun deleteAgentLesson(id: String) {
        val updated = _adaptiveAgentState.value.memoryLessons.filterNot { it.id == id }
        adaptiveAgentEngine.saveLessons(updated)
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(memoryLessons = updated)
    }

    fun clearAgentMemory() {
        adaptiveAgentEngine.clearMemory()
        _adaptiveAgentState.value = _adaptiveAgentState.value.copy(
            memoryLessons = emptyList(),
            toolScores = emptyList()
        )
        showToast("Adaptive agent memory cleared.")
    }

    // Real-time Phone-Use Agent (OBSERVE -> PLAN -> ACT -> VERIFY)
    fun refreshPhoneUseServiceState() {
        _phoneUseState.value = _phoneUseState.value.copy(
            serviceEnabled = GoldyScreenService.isConnected
        )
    }

    private fun appendPhoneStep(stepNumber: Int, phase: String, summary: String, verified: Boolean = true) {
        val log = PhoneAgentStepLog(
            stepNumber = stepNumber,
            phase = phase,
            summary = summary,
            verified = verified
        )
        _phoneUseState.value = _phoneUseState.value.copy(
            steps = (listOf(log) + _phoneUseState.value.steps).take(30)
        )
    }

    private fun speakShortPhoneLine(text: String) {
        val clean = text.trim().take(140)
        if (clean.isNotBlank() && settings.value.autoSpeakEnabled) {
            voiceController?.speak(clean)
        }
    }

    fun observePhoneScreenNow() {
        val service = GoldyScreenService.instance
        if (service == null) {
            _phoneUseState.value = _phoneUseState.value.copy(
                serviceEnabled = false,
                statusLine = "Enable Goldy Accessibility service to observe your screen."
            )
            return
        }
        val snapshot = service.observeScreenSnapshot()
        _phoneUseState.value = _phoneUseState.value.copy(
            serviceEnabled = true,
            currentPackage = snapshot.packageName,
            elementCount = snapshot.elements.size,
            hasSpinner = snapshot.hasLoadingSpinner,
            hasKeyboard = snapshot.hasKeyboardVisible,
            hasPermissionDialog = snapshot.hasPermissionDialog,
            statusLine = if (snapshot.isLocked) {
                "Device is locked — unlock phone to continue."
            } else {
                "Observed ${snapshot.packageName} (${snapshot.elements.size} elements)."
            }
        )
        appendPhoneStep(
            stepNumber = (_phoneUseState.value.steps.maxOfOrNull { it.stepNumber } ?: 0) + 1,
            phase = "OBSERVE",
            summary = "${snapshot.packageName} • ${snapshot.elements.size} elements" +
                if (snapshot.hasLoadingSpinner) " • Loading" else "" +
                if (snapshot.hasPermissionDialog) " • Permission pop-up" else ""
        )
    }

    fun runPhoneUseGoal(goal: String) {
        val cleanGoal = goal.trim()
        if (cleanGoal.isEmpty()) {
            showToast("Enter a goal first.")
            return
        }
        val service = GoldyScreenService.instance
        if (service == null) {
            _phoneUseState.value = _phoneUseState.value.copy(
                serviceEnabled = false,
                statusLine = "Enable Goldy Accessibility service first."
            )
            showToast("Turn on Goldy Screen Control in Accessibility Settings.")
            return
        }

        phoneUseJob?.cancel()
        _phoneUseState.value = _phoneUseState.value.copy(
            serviceEnabled = true,
            isRunning = true,
            pausedForConfirmation = false,
            pendingAction = null,
            pendingGuardrailReason = "",
            activeGoal = cleanGoal,
            statusLine = "Starting loop…",
            steps = emptyList()
        )

        phoneUseJob = viewModelScope.launch {
            val cfg = settings.value
            val previousSummaries = mutableListOf<String>()
            var spinnerWaits = 0
            try {
                for (step in 1..6) {
                    if (service.isDeviceLocked()) {
                        appendPhoneStep(step, "GUARDRAIL", "Paused: phone is locked.", verified = false)
                        _phoneUseState.value = _phoneUseState.value.copy(
                            isRunning = false,
                            statusLine = "Paused — unlock your phone to continue."
                        )
                        speakShortPhoneLine("Paused because your phone is locked.")
                        return@launch
                    }

                    // 1. OBSERVE
                    val snapshot = service.observeScreenSnapshot()
                    _phoneUseState.value = _phoneUseState.value.copy(
                        currentPackage = snapshot.packageName,
                        elementCount = snapshot.elements.size,
                        hasSpinner = snapshot.hasLoadingSpinner,
                        hasKeyboard = snapshot.hasKeyboardVisible,
                        hasPermissionDialog = snapshot.hasPermissionDialog,
                        statusLine = "Step $step: Observing ${snapshot.packageName}…"
                    )
                    appendPhoneStep(step, "OBSERVE", "${snapshot.packageName} (${snapshot.elements.size} UI nodes)")

                    // Loading spinner edge case: wait 2s and re-check instead of tapping repeatedly
                    if (snapshot.hasLoadingSpinner && spinnerWaits < 2) {
                        spinnerWaits += 1
                        appendPhoneStep(step, "WAIT", "Spinner detected — waiting 2s to re-observe.")
                        _phoneUseState.value = _phoneUseState.value.copy(statusLine = "Still loading… checking again.")
                        delay(2_000L)
                        continue
                    }
                    spinnerWaits = 0

                    // Optional screenshot for multimodal planning (API 30+ only)
                    val useCloud = cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()
                    val screenshot = if (useCloud) service.captureScreenshotBitmap() else null

                    // 2. PLAN (strictly single-step)
                    _phoneUseState.value = _phoneUseState.value.copy(statusLine = "Step $step: Planning next action…")
                    val action = if (useCloud) {
                        val aiPlan = geminiService.planNextPhoneAction(
                            goal = cleanGoal,
                            screenTree = snapshot.toPromptTree(),
                            previousSteps = previousSummaries,
                            screenshot = screenshot,
                            userName = cfg.userName
                        )
                        if (aiPlan.isSuccess) {
                            PhoneUseParser.parseActionLine(aiPlan.getOrThrow())
                        } else {
                            PhoneUseParser.fallbackSingleStep(snapshot, cleanGoal)
                        }
                    } else {
                        PhoneUseParser.fallbackSingleStep(snapshot, cleanGoal)
                    }

                    // Recycle captured screenshot promptly to keep memory tight
                    if (screenshot != null && !screenshot.isRecycled) {
                        screenshot.recycle()
                    }

                    // Safety & permission guardrails
                    val guardrailReason = PhoneUseSafetyGuard.evaluateGuardrailReason(snapshot, action, cleanGoal)
                    if (guardrailReason != null) {
                        appendPhoneStep(step, "GUARDRAIL", guardrailReason, verified = false)
                        _phoneUseState.value = _phoneUseState.value.copy(
                            isRunning = false,
                            pausedForConfirmation = true,
                            pendingAction = action,
                            pendingGuardrailReason = guardrailReason,
                            statusLine = "Paused for your confirmation."
                        )
                        speakShortPhoneLine(guardrailReason)
                        return@launch
                    }

                    when (action.type) {
                        PhoneActionType.WAIT -> {
                            appendPhoneStep(step, "ACT", "Waiting 2s for screen load.")
                            _phoneUseState.value = _phoneUseState.value.copy(statusLine = action.shortSpeech.ifBlank { "Waiting…" })
                            previousSummaries.add("WAIT")
                            delay(2_000L)
                        }
                        PhoneActionType.GUIDE -> {
                            val hint = action.shortSpeech.ifBlank { action.target.ifBlank { "Check your screen for the next button." } }
                            appendPhoneStep(step, "GUIDE", hint)
                            _phoneUseState.value = _phoneUseState.value.copy(
                                isRunning = false,
                                statusLine = hint
                            )
                            speakShortPhoneLine(hint)
                            return@launch
                        }
                        PhoneActionType.DONE -> {
                            val doneText = action.shortSpeech.ifBlank { "Done." }
                            appendPhoneStep(step, "VERIFY", doneText)
                            _phoneUseState.value = _phoneUseState.value.copy(
                                isRunning = false,
                                statusLine = doneText
                            )
                            speakShortPhoneLine(doneText)
                            return@launch
                        }
                        else -> {
                            // 3. ACT (single gesture at a time)
                            val (ok, resultText) = PhoneUseParser.executeAction(service, action)
                            appendPhoneStep(step, "ACT", resultText, verified = ok)
                            previousSummaries.add("${action.type.name}(${action.target}) -> $resultText")
                            _phoneUseState.value = _phoneUseState.value.copy(statusLine = resultText)
                            if (action.shortSpeech.isNotBlank()) speakShortPhoneLine(action.shortSpeech)

                            // 4. VERIFY after brief animation wait
                            delay(900L)
                            val after = service.observeScreenSnapshot()
                            _phoneUseState.value = _phoneUseState.value.copy(
                                currentPackage = after.packageName,
                                elementCount = after.elements.size,
                                hasSpinner = after.hasLoadingSpinner,
                                hasKeyboard = after.hasKeyboardVisible,
                                hasPermissionDialog = after.hasPermissionDialog
                            )
                            appendPhoneStep(
                                step,
                                "VERIFY",
                                if (after.packageName != snapshot.packageName || after.elements.size != snapshot.elements.size) {
                                    "Screen updated: ${after.packageName}."
                                } else {
                                    "Screen checked (${after.packageName})."
                                },
                                verified = ok
                            )
                            if (!ok) {
                                _phoneUseState.value = _phoneUseState.value.copy(
                                    isRunning = false,
                                    statusLine = resultText
                                )
                                return@launch
                            }
                            if (!useCloud) {
                                _phoneUseState.value = _phoneUseState.value.copy(
                                    isRunning = false,
                                    statusLine = resultText
                                )
                                return@launch
                            }
                        }
                    }
                }
                _phoneUseState.value = _phoneUseState.value.copy(
                    isRunning = false,
                    statusLine = "Paused after 6 steps for safety. Tap Run Loop to continue."
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Exception) {
                _phoneUseState.value = _phoneUseState.value.copy(
                    isRunning = false,
                    statusLine = err.localizedMessage ?: "Agent stopped."
                )
            }
        }
    }

    fun confirmPendingPhoneAction() {
        val pending = _phoneUseState.value.pendingAction ?: return
        val service = GoldyScreenService.instance
        if (service == null) {
            cancelPendingPhoneAction()
            return
        }
        val nextStep = (_phoneUseState.value.steps.maxOfOrNull { it.stepNumber } ?: 0) + 1
        _phoneUseState.value = _phoneUseState.value.copy(
            pausedForConfirmation = false,
            pendingAction = null,
            pendingGuardrailReason = ""
        )
        if (pending.type == PhoneActionType.ASK_CONFIRM) {
            appendPhoneStep(nextStep, "GUIDE", "Confirmed — continue on screen or run next step.")
            _phoneUseState.value = _phoneUseState.value.copy(statusLine = "Confirmed. Ready for next command.")
            speakShortPhoneLine("Confirmed.")
            return
        }
        val (ok, resultText) = PhoneUseParser.executeAction(service, pending)
        appendPhoneStep(nextStep, "ACT", "Confirmed: $resultText", verified = ok)
        _phoneUseState.value = _phoneUseState.value.copy(statusLine = resultText)
        speakShortPhoneLine(if (ok) resultText else "Could not complete that action.")
    }

    fun cancelPendingPhoneAction() {
        val nextStep = (_phoneUseState.value.steps.maxOfOrNull { it.stepNumber } ?: 0) + 1
        _phoneUseState.value = _phoneUseState.value.copy(
            pausedForConfirmation = false,
            pendingAction = null,
            pendingGuardrailReason = "",
            statusLine = "Cancelled sensitive action."
        )
        appendPhoneStep(nextStep, "GUARDRAIL", "Cancelled by user.", verified = true)
        speakShortPhoneLine("Cancelled.")
    }

    fun stopPhoneUseAgent(reason: String = "Stopped.") {
        phoneUseJob?.cancel()
        phoneUseJob = null
        val wasActive = _phoneUseState.value.isRunning || _phoneUseState.value.pausedForConfirmation
        _phoneUseState.value = _phoneUseState.value.copy(
            isRunning = false,
            pausedForConfirmation = false,
            pendingAction = null,
            pendingGuardrailReason = "",
            statusLine = reason
        )
        if (wasActive) {
            val nextStep = (_phoneUseState.value.steps.maxOfOrNull { it.stepNumber } ?: 0) + 1
            appendPhoneStep(nextStep, "GUARDRAIL", reason, verified = false)
        }
    }

    // Skydive Live IDE (real-time voice + streaming HTML/CSS/JS code editor + live preview)
    fun setLiveCoderViewMode(mode: LiveCoderViewMode) {
        _liveCoderState.value = _liveCoderState.value.copy(viewMode = mode)
    }

    fun setLiveCoderStylePreset(preset: String) {
        _liveCoderState.value = _liveCoderState.value.copy(stylePreset = preset)
    }

    fun startLiveCoderBuild(prompt: String, stylePreset: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        runLiveCoderStream(prompt = clean, existingHtml = null, stylePreset = stylePreset)
    }

    fun applyLiveCoderEdit(instruction: String) {
        val clean = instruction.trim()
        if (clean.isEmpty()) return
        val existing = _liveCoderState.value.htmlCode.takeIf { it.isNotBlank() }
        runLiveCoderStream(prompt = clean, existingHtml = existing, stylePreset = _liveCoderState.value.stylePreset)
    }

    fun selectLiveCoderFile(filePath: String) {
        _liveCoderState.value = _liveCoderState.value.copy(selectedFilePath = filePath)
    }

    fun runLiveCoderAuditNow() {
        val current = _liveCoderState.value.htmlCode
        if (current.isBlank()) return
        val audit = com.example.engine.JarvisAgenticEngine.auditAndAutoFixHtml(current)
        val plan = com.example.engine.JarvisAgenticEngine.buildAgenticPlan(
            _liveCoderState.value.prompt.ifBlank { "Live Project" },
            null
        )
        val files = com.example.engine.JarvisAgenticEngine.buildWorkspaceFilesFromHtml(
            _liveCoderState.value.prompt.ifBlank { "Live Project" },
            audit.fixedHtml,
            plan
        )
        val updatedLogs = _liveCoderState.value.toolLogs
            .filterNot { it.toolName == "lint_audit" } +
            com.example.engine.JarvisAgenticEngine.JarvisToolLog(
                toolName = "lint_audit",
                detail = "${audit.passedChecks} checks passed, ${audit.issueCount} warnings",
                status = if (audit.issueCount == 0) "DONE" else "WARN"
            )
        _liveCoderState.value = _liveCoderState.value.copy(
            htmlCode = audit.fixedHtml,
            lineCount = audit.fixedHtml.count { it == '\n' } + 1,
            workspaceFiles = files,
            toolLogs = updatedLogs,
            auditDiagnostics = audit.diagnostics,
            auditIssueCount = audit.issueCount,
            statusMessage = audit.diagnostics.firstOrNull() ?: "Audit complete."
        )
        showToast("J.A.R.V.I.S. lint audit: ${audit.passedChecks} checks passed")
    }

    private fun runLiveCoderStream(prompt: String, existingHtml: String?, stylePreset: String) {
        liveCoderJob?.cancel()
        val cfg = settings.value
        val startedAt = System.currentTimeMillis()
        val plan = com.example.engine.JarvisAgenticEngine.buildAgenticPlan(prompt, existingHtml)
        val initialLogs = listOf(
            com.example.engine.JarvisAgenticEngine.JarvisToolLog(
                toolName = "think_architecture",
                detail = plan.architectureNote,
                status = "DONE"
            ),
            com.example.engine.JarvisAgenticEngine.JarvisToolLog(
                toolName = "calc_verify",
                detail = plan.verifiedCalculations.firstOrNull() ?: "Quantitative bounds checked",
                status = "DONE"
            ),
            com.example.engine.JarvisAgenticEngine.JarvisToolLog(
                toolName = "write_files",
                detail = "Streaming HTML/CSS/JS workspace…",
                status = "RUNNING"
            )
        )
        _liveCoderState.value = _liveCoderState.value.copy(
            prompt = if (existingHtml == null) prompt else _liveCoderState.value.prompt.ifBlank { prompt },
            stylePreset = stylePreset,
            htmlCode = if (existingHtml == null) "" else existingHtml,
            isStreaming = true,
            engineBadge = if (cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable() && geminiService.isFirebaseReady()) "CODEX • GEMINI" else "CODEX • R1",
            charsPerSec = 0,
            elapsedMs = 0L,
            lineCount = if (existingHtml == null) 0 else existingHtml.count { it == '\n' } + 1,
            viewMode = LiveCoderViewMode.CODE,
            statusMessage = if (existingHtml == null) "Thinking & streaming code live…" else "Applying surgical edit live…",
            errorMessage = null,
            savedProjectId = null,
            reasoningSteps = plan.reasoningSteps,
            verifiedCalculations = plan.verifiedCalculations,
            toolLogs = initialLogs,
            selectedFilePath = "index.html",
            auditDiagnostics = emptyList(),
            auditIssueCount = 0
        )

        liveCoderJob = viewModelScope.launch {
            try {
                val useCloud = cfg.engineMode == EngineMode.HYBRID &&
                    geminiService.isNetworkAvailable() &&
                    geminiService.isFirebaseReady()
                var cloudSuccess = false
                if (useCloud) {
                    val result = geminiService.streamWebsiteHtml(
                        idea = prompt,
                        existingHtml = existingHtml,
                        stylePreset = stylePreset,
                        userName = cfg.userName,
                        reasoningPlan = plan,
                        onPartial = { partial ->
                            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                            val cps = ((partial.length * 1000L) / elapsed).toInt()
                            _liveCoderState.value = _liveCoderState.value.copy(
                                htmlCode = partial,
                                lineCount = partial.count { it == '\n' } + 1,
                                charsPerSec = cps,
                                elapsedMs = elapsed,
                                engineBadge = "CODEX • GEMINI"
                            )
                        }
                    )
                    if (result.isSuccess) {
                        val rawFinalHtml = result.getOrThrow()
                        val audit = com.example.engine.JarvisAgenticEngine.auditAndAutoFixHtml(rawFinalHtml)
                        val workspaceFiles = com.example.engine.JarvisAgenticEngine.buildWorkspaceFilesFromHtml(prompt, audit.fixedHtml, plan)
                        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        val finalLogs = listOf(
                            com.example.engine.JarvisAgenticEngine.JarvisToolLog("think_architecture", plan.architectureNote, "DONE"),
                            com.example.engine.JarvisAgenticEngine.JarvisToolLog("calc_verify", plan.verifiedCalculations.firstOrNull() ?: "Verified", "DONE"),
                            com.example.engine.JarvisAgenticEngine.JarvisToolLog("write_files", "${workspaceFiles.size} workspace files built", "DONE"),
                            com.example.engine.JarvisAgenticEngine.JarvisToolLog(
                                "lint_audit",
                                "${audit.passedChecks} checks passed • ${audit.issueCount} warns",
                                if (audit.issueCount == 0) "DONE" else "WARN"
                            )
                        )
                        _liveCoderState.value = _liveCoderState.value.copy(
                            htmlCode = audit.fixedHtml,
                            isStreaming = false,
                            lineCount = audit.fixedHtml.count { it == '\n' } + 1,
                            charsPerSec = ((audit.fixedHtml.length * 1000L) / elapsed).toInt(),
                            elapsedMs = elapsed,
                            toolLogs = finalLogs,
                            workspaceFiles = workspaceFiles,
                            auditDiagnostics = audit.diagnostics,
                            auditIssueCount = audit.issueCount,
                            statusMessage = "Built & audited in ${String.format(java.util.Locale.US, "%.1f", elapsed / 1000f)}s — tap Preview or inspect files!"
                        )
                        cloudSuccess = true
                    } else {
                        _liveCoderState.value = _liveCoderState.value.copy(
                            errorMessage = "Cloud stream unavailable — streaming Codex offline full-stack build."
                        )
                    }
                }

                if (!cloudSuccess) {
                    val fullPrompt = if (existingHtml == null) prompt else "${_liveCoderState.value.prompt} — $prompt"
                    val generated = com.example.engine.JarvisAgenticEngine.generateOfflineSmartWebApp(fullPrompt, stylePreset)
                    val offlineHtml = generated.standaloneHtml
                    val chunkSize = 95
                    var idx = 0
                    while (idx < offlineHtml.length) {
                        idx = (idx + chunkSize).coerceAtMost(offlineHtml.length)
                        val partial = offlineHtml.substring(0, idx)
                        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        _liveCoderState.value = _liveCoderState.value.copy(
                            htmlCode = partial,
                            lineCount = partial.count { it == '\n' } + 1,
                            charsPerSec = ((partial.length * 1000L) / elapsed).toInt(),
                            elapsedMs = elapsed,
                            engineBadge = "CODEX • R1"
                        )
                        delay(14L)
                    }
                    val audit = com.example.engine.JarvisAgenticEngine.auditAndAutoFixHtml(offlineHtml)
                    val workspaceFiles = com.example.engine.JarvisAgenticEngine.buildWorkspaceFilesFromHtml(fullPrompt, audit.fixedHtml, plan)
                    val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                    val finalLogs = listOf(
                        com.example.engine.JarvisAgenticEngine.JarvisToolLog("think_architecture", plan.architectureNote, "DONE"),
                        com.example.engine.JarvisAgenticEngine.JarvisToolLog("calc_verify", plan.verifiedCalculations.firstOrNull() ?: "Verified", "DONE"),
                        com.example.engine.JarvisAgenticEngine.JarvisToolLog("write_files", "${workspaceFiles.size} workspace files built", "DONE"),
                        com.example.engine.JarvisAgenticEngine.JarvisToolLog(
                            "lint_audit",
                            "${audit.passedChecks} checks passed • ${audit.issueCount} warns",
                            if (audit.issueCount == 0) "DONE" else "WARN"
                        )
                    )
                    _liveCoderState.value = _liveCoderState.value.copy(
                        htmlCode = audit.fixedHtml,
                        isStreaming = false,
                        toolLogs = finalLogs,
                        workspaceFiles = workspaceFiles,
                        auditDiagnostics = audit.diagnostics,
                        auditIssueCount = audit.issueCount,
                        statusMessage = "Built '${generated.title}' in ${String.format(java.util.Locale.US, "%.1f", elapsed / 1000f)}s — Preview or Export ZIP ready!"
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _liveCoderState.value = _liveCoderState.value.copy(
                    isStreaming = false,
                    errorMessage = e.localizedMessage ?: "Live code stream failed.",
                    statusMessage = "Stopped."
                )
            }
        }
    }

    fun stopLiveCoderStream() {
        liveCoderJob?.cancel()
        liveCoderJob = null
        _liveCoderState.value = _liveCoderState.value.copy(
            isStreaming = false,
            statusMessage = "Stream paused — tap Live or Preview."
        )
    }

    fun saveLiveCoderProject() {
        val state = _liveCoderState.value
        if (state.htmlCode.isBlank()) return
        viewModelScope.launch {
            val project = GeneratedProjectEntity(
                type = "WEBSITE",
                title = state.prompt.ifBlank { "Skydive Live Site" }.take(40),
                prompt = state.prompt.ifBlank { "Skydive Live IDE build" },
                framework = state.stylePreset,
                codeContent = state.htmlCode,
                engineBadge = state.engineBadge
            )
            val id = repository.saveProject(project)
            _liveCoderState.value = _liveCoderState.value.copy(savedProjectId = id)
            showToast("Saved '${project.title}' to Saved Builds!")
        }
    }

    fun exportLiveCoderProjectZip() {
        val state = _liveCoderState.value
        val prompt = state.prompt.ifBlank { "Live Web App" }
        viewModelScope.launch {
            try {
                val project = com.example.engine.FullStackProjectGenerator.generate(prompt, state.stylePreset)
                val zipFile = com.example.engine.FullStackProjectGenerator.writeProjectZip(context, project)
                showToast("📦 Exported: ${zipFile.name} (${zipFile.length() / 1024} KB)")

                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    zipFile
                )
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    putExtra(android.content.Intent.EXTRA_SUBJECT, "${project.title} - Full-Stack Code Package")
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(
                    android.content.Intent.createChooser(shareIntent, "Save / Share Project ZIP")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                showToast("Failed to export ZIP: ${e.localizedMessage}")
            }
        }
    }

    fun shareModel3DObj(modelName: String, objContent: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dir = java.io.File(context.cacheDir, "models").apply { mkdirs() }
                val cleanName = modelName.replace(Regex("[^a-zA-Z0-9_]"), "_").lowercase()
                val file = java.io.File(dir, "${cleanName}_mesh.obj")
                file.writeText(objContent)

                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    putExtra(android.content.Intent.EXTRA_SUBJECT, "$modelName - 3D Model (.OBJ)")
                    putExtra(android.content.Intent.EXTRA_TEXT, "Exported 3D Wavefront model of $modelName from Goldy 3D Studio. Compatible with Blender, Three.js, and Unity.")
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(
                    android.content.Intent.createChooser(shareIntent, "Share / Export $modelName .OBJ")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                showToast("📦 Exported: ${file.name} (${file.length() / 1024} KB)")
            } catch (e: Exception) {
                showToast("Failed to share 3D Model: ${e.localizedMessage}")
            }
        }
    }

    fun analyzeVideoWithGemini(uri: Uri, callback: (Result<String>) -> Unit) {
        viewModelScope.launch {
            try {
                val retriever = android.media.MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                val bmp = retriever.getFrameAtTime(1_000_000L)
                retriever.release()
                if (bmp != null) {
                    val enabledSkills = repository.getEnabledSkills()
                    val res = geminiService.generateAssistantReply(
                        query = "Analyze this video frame and suggest professional video editing recommendations (color grade, trim, pacing, audio mood).",
                        userName = settings.value.userName,
                        language = settings.value.language,
                        enabledSkills = enabledSkills,
                        voiceTone = settings.value.voiceTone,
                        attachedBitmap = bmp
                    )
                    callback(res)
                } else {
                    callback(Result.failure(IllegalStateException("Could not extract frame from video")))
                }
            } catch (e: Exception) {
                callback(Result.failure(e))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        screenShareJob?.cancel()
        liveCoderJob?.cancel()
        phoneUseJob?.cancel()
        GoldyScreenService.onUserInterruptListener = null
        voiceController?.release()
        voiceController = null
    }
}
