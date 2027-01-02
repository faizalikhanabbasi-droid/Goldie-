package com.example.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.AsyncResultState
import com.example.data.CalculationResult
import com.example.data.ConnectorDescriptor
import com.example.data.ConnectorId
import com.example.data.DeepResearchResult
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
import com.example.engine.ConnectorExecutionResult
import com.example.engine.ConnectorIntentEngine
import com.example.engine.DataPackManager
import com.example.engine.DataPackStatus
import com.example.engine.FullStackProjectGenerator
import com.example.engine.FreeImageGenerator
import com.example.engine.ProjectExportHelper
import com.example.engine.AgentOrchestrator
import com.example.engine.AgentResult
import com.example.engine.AgentTask
import com.example.engine.UltraPackInfo
import com.example.engine.UltraPackManager
import com.example.engine.VideoStudioEngine
import com.example.engine.GeminiAiService
import com.example.engine.GoldyFloatingOverlayService
import com.example.engine.GoldyScreenService
import com.example.engine.GoldyVoiceController
import com.example.engine.InternetExplorerService
import com.example.engine.LocalAssistantEngine
import com.example.engine.LocalOpenAiService
import com.example.engine.PhoneAction
import com.example.engine.PhoneActionType
import com.example.engine.PhoneAgentStepLog
import com.example.engine.PhoneConnectorManager
import com.example.engine.PhoneUseParser
import com.example.engine.PhoneUseSafetyGuard
import com.example.engine.PhoneUseUiState
import com.example.engine.ScreenAgentEngine
import com.example.engine.ScreenSnapshot
import com.example.engine.SkydivePrompt
import com.example.engine.SmartAppTemplates
import com.example.engine.StudioBrainEngine
import android.graphics.Bitmap
import android.content.Intent
import android.net.Uri
import com.example.engine.AttachmentHelper
import com.example.engine.AttachmentKind
import com.example.engine.PendingAttachment
import com.example.engine.VoiceCallbacks
import com.example.ui.screens.generateStandaloneApkProjectSource
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    private val localOpenAi = LocalOpenAiService()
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
    // One-shot prompt handed to Image Studio from a chat/voice image command (auto-generates).
    private val _imageCreatorAutoPrompt = MutableStateFlow<String?>(null)
    val imageCreatorAutoPrompt: StateFlow<String?> = _imageCreatorAutoPrompt.asStateFlow()

    // Online AI Brain (Cloud Gemini) states
    private val _cloudAIReply = MutableStateFlow<String?>(null)
    val cloudAIReply: StateFlow<String?> = _cloudAIReply.asStateFlow()
    private val _cloudAIEnabled = MutableStateFlow(false)
    val cloudAIEnabled: StateFlow<Boolean> = _cloudAIEnabled.asStateFlow()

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

    // Ultra Pack (content pack: 3D models, app blueprints, style presets)
    private val _ultraPackInfo = MutableStateFlow<UltraPackInfo?>(UltraPackManager.info(context))
    val ultraPackInfo: StateFlow<UltraPackInfo?> = _ultraPackInfo.asStateFlow()
    private val _ultraPackProgress = MutableStateFlow<Int?>(null)
    val ultraPackProgress: StateFlow<Int?> = _ultraPackProgress.asStateFlow()

    // Multi-Agent Orchestrator state
    private val _agentResults = MutableStateFlow<MutableList<AgentResult>>(mutableListOf())
    val agentResults: StateFlow<MutableList<AgentResult>> = _agentResults.asStateFlow()
    private val _agentRunning = MutableStateFlow(false)
    val agentRunning: StateFlow<Boolean> = _agentRunning.asStateFlow()

    fun clearAgentResults() {
        _agentResults.value = mutableListOf()
    }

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

    private var awaitingCommandAfterWake = false
    private var cloudSpeakJob: Job? = null
    private var voiceController: GoldyVoiceController? = null
    private var voiceRestartRunnable: Runnable? = null
    private var wakeDuringSpeechRunnable: Runnable? = null
    private var bargeInActive = false

    private fun cancelVoiceRestart() {
        voiceRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        voiceRestartRunnable = null
        wakeDuringSpeechRunnable?.let { mainHandler.removeCallbacks(it) }
        wakeDuringSpeechRunnable = null
    }

    private fun scheduleVoiceRestart(delayMs: Long, wakeMode: Boolean) {
        cancelVoiceRestart()
        val runnable = Runnable {
            voiceRestartRunnable = null
            if (_voiceState.value !is VoiceListenState.Speaking) {
                voiceController?.startListening(settings.value.language, wakeMode = wakeMode)
            }
        }
        voiceRestartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private val voiceCallbacks = object : VoiceCallbacks {
        override fun onRmsChanged(rmsDb: Float) {
            _rmsLevel.value = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onPartialText(text: String) {
            _partialTranscript.value = text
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
            _partialTranscript.value = ""
            _rmsLevel.value = 0f
            val isPermError = message.contains("permission", ignoreCase = true)
            if (isPermError) {
                _voiceState.value = VoiceListenState.Error(message)
            } else if (shouldRestartWake && settings.value.wakeWordEnabled) {
                _voiceState.value = VoiceListenState.WakeListening
                scheduleVoiceRestart(900L, wakeMode = true)
            } else if (settings.value.wakeWordEnabled && !awaitingCommandAfterWake) {
                // Return smoothly to passive wake listening with a safe settle delay
                _voiceState.value = VoiceListenState.WakeListening
                scheduleVoiceRestart(900L, wakeMode = true)
            } else {
                _voiceState.value = VoiceListenState.Error(message)
            }
        }

        override fun onBargeInDetected() {
            bargeInActive = true
            cancelVoiceRestart()
            _partialTranscript.value = ""
            _voiceState.value = VoiceListenState.ActiveListening
            mainHandler.post { voiceController?.stopSpeaking() }
        }

        override fun onSpeakingStateChanged(speaking: Boolean) {
            if (speaking) {
                bargeInActive = false
                // Do NOT open SpeechRecognizer while TTS is playing — on Android/ColorOS it kills TTS
                // audio routing and causes Goldy's own speaker output to interrupt itself!
                cancelVoiceRestart()
                _voiceState.value = VoiceListenState.Speaking
            } else {
                _speakingMessageId.value = null
                if (bargeInActive) {
                    bargeInActive = false
                    return
                }
                cancelVoiceRestart()
                if (awaitingCommandAfterWake) {
                    awaitingCommandAfterWake = false
                    _voiceState.value = VoiceListenState.ActiveListening
                    scheduleVoiceRestart(420L, wakeMode = false)
                } else if (settings.value.wakeWordEnabled) {
                    _voiceState.value = VoiceListenState.WakeListening
                    scheduleVoiceRestart(480L, wakeMode = true)
                } else {
                    _voiceState.value = VoiceListenState.Idle
                }
            }
        }
    }

    init {
        voiceController = GoldyVoiceController(context, voiceCallbacks)
        val initial = settings.value
        voiceController?.updateVoiceSettings(initial.language, initial.speechRate, initial.speechPitch, initial.voiceTone)
        voiceController?.setWakeWord(initial.wakeWord)
        viewModelScope.launch {
            settings.collect { s -> voiceController?.setWakeWord(s.wakeWord) }
        }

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
    }

    fun dismissAssistantOverlay() {
        _showAssistantOverlay.value = false
    }

    fun refreshPermissionsState() {
        _torchRefreshTick.value += 1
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
        awaitingCommandAfterWake = false
        voiceController?.stopSpeaking()
        voiceController?.startListening(settings.value.language, wakeMode = false)
    }

    fun stopVoice() {
        cloudSpeakJob?.cancel()
        cancelVoiceRestart()
        awaitingCommandAfterWake = false
        voiceController?.stopListening()
        voiceController?.stopSpeaking()
        _partialTranscript.value = ""
        _rmsLevel.value = 0f
        _voiceState.value = VoiceListenState.Idle
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        settingsRepo.update { it.copy(wakeWordEnabled = enabled) }
        if (enabled) {
            awaitingCommandAfterWake = false
            voiceController?.startListening(settings.value.language, wakeMode = true)
            _toastMessage.value = "Listening for \"${settings.value.wakeWord}\""
        } else {
            stopVoice()
        }
    }

    private fun handleSpokenTranscript(text: String, wasWakeMode: Boolean) {
        val cfg = settings.value
        val (hasWake, remainder) = localEngine.stripWakeWord(text, cfg.wakeWord)

        if (wasWakeMode) {
            if (!hasWake) {
                // Keep looping in passive wake word mode silently
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled && _voiceState.value !is VoiceListenState.Speaking) {
                        voiceController?.startListening(cfg.language, wakeMode = true)
                    }
                }, 350L)
                return
            }
            _showAssistantOverlay.value = true
            if (remainder.isBlank()) {
                // User just said "Hey Goldy" -> reply by name "Faiz" in the active voice tone and switch to ACTIVE listening
                val reply = localEngine.wakeReply(cfg.userName, cfg.language, cfg.voiceTone)
                viewModelScope.launch {
                    repository.addMessage("user", text, cfg.language.code, "LOCAL")
                    val savedId = repository.addMessage("goldy", reply, cfg.language.code, "LOCAL", "Wake Word")
                    if (cfg.autoSpeakEnabled) {
                        awaitingCommandAfterWake = true
                        speakWithTone(reply, messageId = savedId)
                    } else {
                        awaitingCommandAfterWake = false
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
        // ALWAYS process and display the user's question in chat!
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
            if (attachment == null) {
                // Step 1: Strictly deterministic rule-based automation check (runs before any AI)
                val matchedRule = automationEngine.findMatchingRule(effectiveQuery, _automationRules.value)
                if (matchedRule != null) {
                    val autoOutcome = automationEngine.executeRule(matchedRule, effectiveQuery)
                    _torchRefreshTick.value += 1
                    _automationLogs.value = (listOf(autoOutcome.logEntry) + _automationLogs.value).take(20)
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

                // Skydive-style agentic connectors: natural voice/text -> real phone action
                val agenticResult = tryAgenticConnector(effectiveQuery, cfg)
                if (agenticResult != null) {
                    _torchRefreshTick.value += 1
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = "${cfg.userName}, ${agenticResult.message}",
                        languageCode = cfg.language.code,
                        engineBadge = "CONNECTOR AI",
                        connectorAction = agenticResult.actionLabel
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone(agenticResult.message, messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }

                // Gemini/Skydive-style screen access: read the UI tree or control it via local LLM
                if (handleScreenCommand(effectiveQuery, cfg)) {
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
                    }
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = localOutcome.reply,
                        languageCode = cfg.language.code,
                        engineBadge = localOutcome.engineBadge,
                        connectorAction = localOutcome.actionLabel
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
                            _imageCreatorAutoPrompt.value = localOutcome.autoPrompt?.takeIf { it.isNotBlank() }
                            openSubScreen(SubScreen.ImageCreatorStudio)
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
                        "THREE_D_STUDIO" -> openSubScreen(
                            SubScreen.ThreeDStudio(localOutcome.autoPrompt.orEmpty())
                        )
                        "ACCESSIBILITY_SETTINGS" -> openAccessibilitySettings()
                        "DEFAULT_ASSISTANT" -> openDefaultAssistantSettings()
                        "UNLOCK_PHONE" -> _unlockRequestTick.value += 1
                    }
                    return@launch
                }
            }

            // Multi-Agent Orchestrator: Goldy (manager) → Jarvis / Friday / Ultron / Nova
            val agentTaskType = AgentOrchestrator.detectTaskType(effectiveQuery)
            if (agentTaskType != "UNKNOWN") {
                _agentRunning.value = true
                clearAgentResults()
                val task = AgentTask(type = agentTaskType, prompt = effectiveQuery)
                try {
                    val results = AgentOrchestrator.orchestrate(context, task)
                    _agentResults.value = results.toMutableList()
                    results.forEach { res ->
                        val savedId = repository.addMessage(
                            role = "goldy",
                            text = "[${res.agent}] ${res.message}" +
                                (res.data?.let { "\n${it.take(400)}" } ?: ""),
                            languageCode = cfg.language.code,
                            engineBadge = "${res.agent.uppercase()} AI",
                            connectorAction = res.type
                        )
                        if (cfg.autoSpeakEnabled) {
                            speakWithTone(res.message, messageId = savedId)
                        }
                    }
                    // Open relevant studio automatically for build/make tasks
                    when (agentTaskType) {
                        "BUILD_APP" -> openSubScreen(SubScreen.AppMaker)
                        "MAKE_3D" -> openSubScreen(SubScreen.ThreeDStudio(effectiveQuery))
                        "EDIT_VIDEO" -> openSubScreen(SubScreen.VideoStudio)
                        "GENERATE_IMAGE" -> openSubScreen(SubScreen.ImageCreatorStudio)
                    }
                } catch (e: Exception) {
                    _agentRunning.value = false
                    _toastMessage.value = "Multi-agent task failed: ${e.localizedMessage}"
                }
                _agentRunning.value = false
                return@launch
            }

            // ONLINE AI BRAIN: Cloud Gemini as primary chat brain (when API key set)
            if (attachment == null && settings.value.geminiApiKey.isNotBlank()) {
                _streamingReply.value = ""
                try {
                    val needsWeb = effectiveQuery.contains("search", ignoreCase = true) ||
                        effectiveQuery.contains("latest", ignoreCase = true) ||
                        effectiveQuery.contains("news", ignoreCase = true) ||
                        effectiveQuery.contains("weather", ignoreCase = true) ||
                        effectiveQuery.contains("research", ignoreCase = true) ||
                        effectiveQuery.contains("internet par", ignoreCase = true)
                    val webInfo = if (needsWeb) {
                        InternetExplorerService.searchLiveWeb(
                            rawQuery = effectiveQuery,
                            preferHindi = cfg.language == AssistantLanguage.HINDI
                        )
                    } else null
                    val knowledge = dataPackManager.searchKnowledge(effectiveQuery, maxMatches = 3)
                    val context = buildString {
                        if (webInfo != null) append("Live web: ${webInfo.title}: ${webInfo.summary}\n")
                        if (knowledge.isNotEmpty()) {
                            append("User's local knowledge:\n")
                            knowledge.forEachIndexed { idx, s -> append("[${idx + 1}] $s\n") }
                        }
                    }
                    val userPrompt = if (context.isNotBlank()) {
                        "$effectiveQuery\n\n<CONTEXT>\n${context.take(1800)}\n</CONTEXT>"
                    } else effectiveQuery
                    val systemPrompt = StudioBrainEngine.chatSystemPrompt(cfg)
                    val cloudReply = runCloudAIBrain(
                        prompt = userPrompt,
                        systemPrompt = systemPrompt,
                        onPartial = { partial -> _streamingReply.value = partial }
                    )
                    _streamingReply.value = null
                    if (cloudReply.isSuccess) {
                        val reply = cloudReply.getOrThrow()
                        val savedId = repository.addMessage(
                            role = "goldy",
                            text = reply,
                            languageCode = cfg.language.code,
                            engineBadge = "CLOUD AI",
                            connectorAction = webInfo?.title?.take(24)?.let { "Web • $it" }
                        )
                        if (cfg.autoSpeakEnabled) {
                            speakWithTone(reply, messageId = savedId)
                        } else {
                            _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                        }
                        return@launch
                    } else {
                        _toastMessage.value = "Cloud AI failed, falling back to local."
                    }
                } catch (e: Exception) {
                    _streamingReply.value = null
                    _toastMessage.value = "Cloud AI error: ${e.localizedMessage}. Falling back to local."
                }
            }

            // PRIMARY BRAIN: real streaming answers from the on-device LLM (no internet / API key needed)
            if (attachment == null && localOpenAi.isAvailable(cfg.localAiEndpoint)) {
                _streamingReply.value = ""
                try {
                    val needsWeb = effectiveQuery.contains("search", ignoreCase = true) ||
                        effectiveQuery.contains("latest", ignoreCase = true) ||
                        effectiveQuery.contains("news", ignoreCase = true) ||
                        effectiveQuery.contains("weather", ignoreCase = true) ||
                        effectiveQuery.contains("research", ignoreCase = true) ||
                        effectiveQuery.contains("internet par", ignoreCase = true)
                    val webInfo = if (needsWeb) {
                        InternetExplorerService.searchLiveWeb(
                            rawQuery = effectiveQuery,
                            preferHindi = cfg.language == AssistantLanguage.HINDI
                        )
                    } else null
                    val knowledge = dataPackManager.searchKnowledge(effectiveQuery, maxMatches = 3)
                    val context = buildString {
                        if (webInfo != null) append("Live web: ${webInfo.title}: ${webInfo.summary}\n")
                        if (knowledge.isNotEmpty()) {
                            append("User's local knowledge:\n")
                            knowledge.forEachIndexed { idx, s -> append("[${idx + 1}] $s\n") }
                        }
                    }
                    val userPrompt = if (context.isNotBlank()) {
                        "$effectiveQuery\n\n<CONTEXT>\n${context.take(1800)}\n</CONTEXT>"
                    } else effectiveQuery
                    val localReply = localOpenAi.streamText(
                        endpoint = cfg.localAiEndpoint,
                        systemPrompt = StudioBrainEngine.chatSystemPrompt(cfg),
                        userPrompt = userPrompt,
                        temperature = 0.35,
                        maxTokens = 550,
                        onPartial = { partial -> _streamingReply.value = partial }
                    )
                    _streamingReply.value = null
                    if (localReply.isSuccess) {
                        val reply = localReply.getOrThrow()
                        val savedId = repository.addMessage(
                            role = "goldy",
                            text = reply,
                            languageCode = cfg.language.code,
                            engineBadge = "LOCAL LLM",
                            connectorAction = webInfo?.title?.take(24)?.let { "Web • $it" }
                        )
                        if (cfg.autoSpeakEnabled) {
                            speakWithTone(reply, messageId = savedId)
                        } else {
                            _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                        }
                        return@launch
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    android.util.Log.w("GoldyViewModel", "Local LLM chat failed, trying fallback", e)
                } finally {
                    _streamingReply.value = null
                }
            }

            // Use Live Internet Explorer + Cloud Gemini AI (multimodal if attachment present) in Hybrid mode when online
            val canUseCloud = cfg.engineMode == EngineMode.HYBRID &&
                geminiService.isCloudReady() &&
                geminiService.isNetworkAvailable()
            if (canUseCloud) {
                _streamingReply.value = ""
                var liveWebContext: String? = null
                var liveWebSource: String? = null
                try {
                    val queryNeedsWeb = effectiveQuery.contains("search", ignoreCase = true) ||
                        effectiveQuery.contains("google", ignoreCase = true) ||
                        effectiveQuery.contains("browse", ignoreCase = true) ||
                        effectiveQuery.contains("look up", ignoreCase = true) ||
                        effectiveQuery.contains("latest news", ignoreCase = true) ||
                        effectiveQuery.contains("weather", ignoreCase = true) ||
                        effectiveQuery.contains("internet par", ignoreCase = true) ||
                        effectiveQuery.contains("research", ignoreCase = true)

                    if (attachment == null && queryNeedsWeb) {
                        val webResult = InternetExplorerService.searchLiveWeb(
                            rawQuery = effectiveQuery,
                            preferHindi = cfg.language == AssistantLanguage.HINDI
                        )
                        if (webResult != null) {
                            liveWebContext = "${webResult.title}: ${webResult.summary}"
                            liveWebSource = "Web • ${webResult.title.take(18)}"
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
                    val enrichedQuery = buildString {
                        append(effectiveQuery)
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
                                append("\n\nLive web info (use this accurately if helpful): $liveWebContext")
                            }
                        }
                    }
                    val result = geminiService.generateAssistantReply(
                        query = enrichedQuery,
                        userName = cfg.userName,
                        language = cfg.language,
                        enabledSkills = enabledSkills,
                        voiceTone = cfg.voiceTone,
                        attachedBitmap = attachment?.previewBitmap,
                        onPartial = { partial -> _streamingReply.value = partial }
                    )
                    _streamingReply.value = null
                    result.onSuccess { reply ->
                        val savedId = repository.addMessage(
                            role = "goldy",
                            text = reply,
                            languageCode = cfg.language.code,
                            engineBadge = "GEMINI",
                            connectorAction = liveWebSource
                        )
                        if (cfg.autoSpeakEnabled) {
                            speakWithTone(reply, messageId = savedId)
                        } else {
                            _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                        }
                        return@launch
                    }.onFailure { err ->
                        android.util.Log.w("GoldyViewModel", "Gemini reply failed, checking live web/fallback", err)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("GoldyViewModel", "Gemini exception, checking live web/fallback", e)
                } finally {
                    _streamingReply.value = null
                }

                // If Gemini failed/timed out but live web found an answer, return the real internet answer!
                if (liveWebContext != null) {
                    val webReply = "${cfg.userName}, $liveWebContext"
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = webReply,
                        languageCode = cfg.language.code,
                        engineBadge = "WEB",
                        connectorAction = liveWebSource
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone(webReply, messageId = savedId)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }

                // Surface missing cloud configuration honestly instead of pretending it's a generic offline reply
                if (!geminiService.isCloudReady()) {
                    val configMsg = "${cfg.userName}, Cloud Gemini isn't connected yet. Open Settings → Gemini Cloud AI and paste your free AI Studio API key (aistudio.google.com/apikey), then tap Test. That turns on real Gemini chat, expressive voice, Image Studio, and AI Agents — no rebuild needed. Local phone commands still work right now!"
                    val savedId = repository.addMessage(
                        role = "goldy",
                        text = configMsg,
                        languageCode = cfg.language.code,
                        engineBadge = "CONFIG",
                        connectorAction = "Gemini Key Needed"
                    )
                    if (cfg.autoSpeakEnabled) {
                        speakWithTone("${cfg.userName}, Cloud Gemini needs your API key. Open Settings, Gemini Cloud AI, and paste your free AI Studio key to enable live AI.", messageId = savedId)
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

            val isHybrid = cfg.engineMode == EngineMode.HYBRID
            val fallbackReply = localEngine.fallbackReply(
                userName = cfg.userName,
                query = effectiveQuery,
                language = cfg.language,
                isHybrid = isHybrid,
                voiceTone = cfg.voiceTone
            )
            val savedId = repository.addMessage("goldy", fallbackReply, cfg.language.code, if (isHybrid) "HYBRID" else "LOCAL")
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
    /** Keep spoken replies crisp and natural while the chat keeps the full answer. */
    private fun shortenForVoice(raw: String): String {
        val clean = raw.replace(Regex("(?m)^#{1,6}\\s*"), "")
            .replace(Regex("[*_`>#]"), "")
            .replace(Regex("https?://\\S+"), "link")
            .trim()
        if (clean.length <= 240) return clean
        val firstSentences = Regex("(?<=[.!?।])\\s+").split(clean)
            .take(2).joinToString(" ").trim()
        return firstSentences.ifBlank { clean.take(240) }.take(280)
    }

    private fun speakWithTone(text: String, messageId: Long? = null) {
        cloudSpeakJob?.cancel()
        voiceController?.stopSpeaking()
        _speakingMessageId.value = messageId
        val cfg = settings.value
        val spokenText = shortenForVoice(text)
        val useCloudVoice = cfg.useAiFemaleVoice &&
            cfg.engineMode == EngineMode.HYBRID &&
            geminiService.isNetworkAvailable()

        if (!useCloudVoice) {
            voiceController?.speak(spokenText)
            return
        }

        cloudSpeakJob = viewModelScope.launch {
            _voiceState.value = VoiceListenState.Speaking
            val audioResult = withTimeoutOrNull(3500L) {
                geminiService.synthesizeFemaleVoice(
                    text = spokenText,
                    tone = cfg.voiceTone,
                    language = cfg.language
                )
            }
            if (audioResult != null && audioResult.isSuccess) {
                val (bytes, mimeType) = audioResult.getOrThrow()
                voiceController?.playGeneratedAudio(bytes, mimeType, fallbackText = spokenText)
            } else {
                voiceController?.speak(spokenText)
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

    fun refreshUltraPack() {
        _ultraPackInfo.value = UltraPackManager.info(context)
    }

    fun downloadUltraPack() {
        viewModelScope.launch {
            UltraPackManager.downloadAndInstall(
                context = context,
                url = UltraPackManager.defaultDownloadUrl
            ) { progress ->
                _ultraPackProgress.value = progress
            }.onSuccess { info ->
                _ultraPackInfo.value = info
                _ultraPackProgress.value = null
                showToast("Ultra Pack installed (v${info.version})")
            }.onFailure { e ->
                _ultraPackProgress.value = null
                showToast("Ultra Pack download failed: ${e.message}")
            }
        }
    }

    fun attachUltraPack(uri: Uri) {
        viewModelScope.launch {
            UltraPackManager.attachFromUri(context, uri).onSuccess { info ->
                _ultraPackInfo.value = info
                showToast("Ultra Pack attached (v${info.version})")
            }.onFailure { e ->
                showToast("Ultra Pack import failed: ${e.message}")
            }
        }
    }

    fun exportUltraPack() {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { UltraPackManager.exportInstalledPack(context) }
            if (file == null) {
                showToast("No Ultra Pack installed — download or attach one first.")
                return@launch
            }
            runCatching {
                val intent = ProjectExportHelper.shareZip(context, file)
                context.startActivity(
                    Intent.createChooser(intent, "Export Ultra Pack (.zip)")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { e ->
                showToast("Ultra Pack export failed: ${e.message}")
            }
        }
    }

    fun analyzeVideoInspiration(uri: Uri, cb: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val frame = withContext(Dispatchers.IO) { VideoStudioEngine.extractFrame(context, uri, 1000) }
            if (frame == null) {
                cb(Result.failure(IllegalStateException("Could not extract a frame from the video.")))
                return@launch
            }
            val prompt = buildString {
                append("You are Goldy Vision Director. Analyze this real video frame and give a short edit plan: ")
                append("(1) suggested style/grade (Ghibli / anime / cinematic / vivid), ")
                append("(2) suggested trim start/end in seconds, ")
                append("(3) suggested playback speed, ")
                append("(4) suggested mute flag, ")
                append("(5) a catchy Hinglish caption for the result. Reply in short bullet points.")
            }
            val result = geminiService.describeImage(prompt, frame)
            cb(result)
        }
    }

    fun exportCurrentProjectZip() {
        val prompt = _liveCoderState.value.prompt.ifBlank { "Goldy App" }
        viewModelScope.launch {
            val project = FullStackProjectGenerator.generate(prompt, settings.value.userName)
            val file = FullStackProjectGenerator.writeProjectZip(context, project)
            val intent = ProjectExportHelper.shareZip(context, file)
            val chooser = Intent.createChooser(intent, "Export project ZIP")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    fun generateStyleRemix(sourceBitmap: Bitmap?, stylePreset: String, customPrompt: String) {
        viewModelScope.launch {
            _styleRemixState.value = AsyncResultState.Loading
            if (sourceBitmap != null) {
                val lower = stylePreset.lowercase()
                val wantsCloudArt = lower.contains("ghibli") || lower.contains("anime") ||
                    lower.contains("cartoon") || lower.contains("cel")
                if (wantsCloudArt && geminiService.hasApiKey()) {
                    val cloudPrompt = buildString {
                        append("Restyle this photo in the $stylePreset style, Studio Ghibli / anime key visual look")
                        if (customPrompt.isNotBlank()) append(": ${customPrompt.trim()}")
                    }
                    val cloud = geminiService.editPhotoWithCloud(cloudPrompt, sourceBitmap)
                    if (cloud.isSuccess) {
                        _styleRemixState.value = AsyncResultState.Success(cloud.getOrThrow())
                        return@launch
                    }
                }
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
            val localReady = localOpenAi.isAvailable(cfg.localAiEndpoint)
            val code = when {
                localReady -> {
                    val (system, user) = StudioBrainEngine.appPrompts(cleanIdea, framework, cfg.userName)
                    val res = localOpenAi.chatOnce(
                        endpoint = cfg.localAiEndpoint,
                        systemPrompt = system,
                        userPrompt = user,
                        temperature = 0.3,
                        maxTokens = 3072,
                        readTimeoutSeconds = 240L
                    )
                    if (res.isSuccess) {
                        engine = "LOCAL LLM"
                        val raw = res.getOrThrow()
                        if (raw.contains("<!DOCTYPE html", ignoreCase = true) || raw.contains("<html", ignoreCase = true)) {
                            SkydivePrompt.cleanHtmlChunk(raw)
                        } else LocalOpenAiService.cleanText(raw)
                    } else {
                        _toastMessage.value = "Local studio unavailable; generated offline starter instead."
                        localEngine.generateAppOffline(cleanIdea, framework, cfg.userName)
                    }
                }
                cfg.engineMode == EngineMode.HYBRID &&
                    geminiService.isCloudReady() && geminiService.isNetworkAvailable() -> {
                    val aiRes = geminiService.generateAppCode(cleanIdea, framework, cfg.userName)
                    if (aiRes.isSuccess) {
                        engine = "GEMINI"
                        aiRes.getOrThrow()
                    } else {
                        _toastMessage.value = "AI unavailable; generated offline starter instead."
                        localEngine.generateAppOffline(cleanIdea, framework, cfg.userName)
                    }
                }
                else -> localEngine.generateAppOffline(cleanIdea, framework, cfg.userName)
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
            val localReady = localOpenAi.isAvailable(cfg.localAiEndpoint)
            val html = when {
                localReady -> {
                    val (system, user) = StudioBrainEngine.websitePrompts(cleanIdea, stylePreset, cfg.userName)
                    val res = localOpenAi.chatOnce(
                        endpoint = cfg.localAiEndpoint,
                        systemPrompt = system,
                        userPrompt = user,
                        temperature = 0.3,
                        maxTokens = 3072,
                        readTimeoutSeconds = 240L
                    )
                    if (res.isSuccess && res.getOrThrow().contains("<html", ignoreCase = true)) {
                        engine = "LOCAL LLM"
                        SkydivePrompt.cleanHtmlChunk(res.getOrThrow())
                    } else {
                        _toastMessage.value = "Local studio unavailable; generated offline responsive site instead."
                        localEngine.generateWebsiteOffline(cleanIdea, stylePreset, cfg.userName)
                    }
                }
                cfg.engineMode == EngineMode.HYBRID &&
                    geminiService.isCloudReady() && geminiService.isNetworkAvailable() -> {
                    val aiRes = geminiService.generateWebsiteHtml(cleanIdea, stylePreset, cfg.userName)
                    if (aiRes.isSuccess) {
                        engine = "GEMINI"
                        aiRes.getOrThrow()
                    } else {
                        _toastMessage.value = "AI unavailable; generated offline responsive site instead."
                        localEngine.generateWebsiteOffline(cleanIdea, stylePreset, cfg.userName)
                    }
                }
                else -> localEngine.generateWebsiteOffline(cleanIdea, stylePreset, cfg.userName)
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
        voiceController?.updateVoiceSettings(language, cfg.speechRate, cfg.speechPitch, cfg.voiceTone)
    }

    fun updateVoiceTone(tone: VoiceTone, announce: Boolean = true) {
        settingsRepo.update { it.copy(voiceTone = tone) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, cfg.speechRate, cfg.speechPitch, tone)
        if (announce) {
            _toastMessage.value = "Female voice tone: ${tone.displayName}"
        }
    }

    fun cycleVoiceTone() {
        val tones = VoiceTone.entries
        val next = tones[(tones.indexOf(settings.value.voiceTone) + 1) % tones.size]
        updateVoiceTone(next, announce = true)
    }

    fun updateUseAiFemaleVoice(enabled: Boolean) {
        settingsRepo.update { it.copy(useAiFemaleVoice = enabled) }
        _toastMessage.value = if (enabled) {
            "Expressive AI female voice enabled"
        } else {
            "Using offline phone female voice"
        }
    }

    fun updateEngineMode(mode: EngineMode) {
        settingsRepo.update { it.copy(engineMode = mode) }
    }

    fun updateLocalAiEndpoint(endpoint: String) {
        settingsRepo.update { it.copy(localAiEndpoint = endpoint) }
    }

    fun updateGeminiApiKey(key: String) {
        settingsRepo.update { it.copy(geminiApiKey = key.trim()) }
    }

    fun testGeminiApiKey() {
        viewModelScope.launch {
            val result = geminiService.testApiKey()
            result.onSuccess { _toastMessage.value = it }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Gemini key check failed."
                }
        }
    }

    /**
     * Skydive-style agentic connector execution.
     * Understands natural Hinglish/English commands with the local LLM (or smart parser),
     * then runs the matching enabled phone connector. Messages are prepared in the real
     * app composer with text pre-filled (Android does not allow silent auto-sending).
     */
    private suspend fun tryAgenticConnector(
        query: String,
        cfg: AssistantSettings
    ): ConnectorExecutionResult? {
        if (!ConnectorIntentEngine.looksLikeConnectorCommand(query)) return null
        val enabled = _connectorConfigMap.value
        val localEndpoint = cfg.localAiEndpoint.takeIf { localOpenAi.isAvailable(it) }
        val intent = ConnectorIntentEngine.parse(query, localEndpoint, enabled) ?: return null
        val key = intent.requiredConnectorKey ?: return null
        if (enabled[key] == false) return null

        val result = when (intent.action) {
            "WHATSAPP" -> connectorManager.sendWhatsAppMessage(
                intent.target.ifBlank { null },
                intent.message.ifBlank { null }
            )
            "SMS" -> connectorManager.openSms(
                intent.target.ifBlank { null },
                intent.message.ifBlank { null }
            )
            "INSTAGRAM" -> connectorManager.openInstagramMessage(
                intent.target.ifBlank { null },
                intent.message.ifBlank { null }
            )
            "EMAIL" -> connectorManager.openEmail(
                subject = intent.message.take(60).ifBlank { "Message from ${cfg.userName}" },
                body = intent.message,
                toOrName = intent.target
            )
            "MAPS", "NAVIGATE" -> connectorManager.navigateTo(intent.target)
            "CALL" -> connectorManager.placeCall(intent.target)
            else -> return null
        }
        val suffix = if (intent.action in setOf("WHATSAPP", "SMS", "INSTAGRAM", "EMAIL") &&
            intent.message.isNotBlank()
        ) {
            " Draft: \"${intent.message}\""
        } else ""
        return result.copy(
            message = "${result.message}$suffix [${intent.source}]"
        )
    }

    /**
     * Screen Companion: read what's on the active screen with the local LLM,
     * or run a guarded single-step/multi-step phone action from a spoken command.
     */
    private suspend fun handleScreenCommand(query: String, cfg: AssistantSettings): Boolean {
        val isControl = ScreenAgentEngine.looksLikeScreenControl(query)
        val isRead = !isControl && ScreenAgentEngine.looksLikeScreenRead(query)
        if (!isControl && !isRead) return false
        val service = GoldyScreenService.instance
        if (service == null || service.isDeviceLocked()) {
            val msg = if (service == null) {
                "${cfg.userName}, turn on Goldy Screen Companion in Android Accessibility Settings so I can see and control your screen."
            } else {
                "${cfg.userName}, unlock your phone first so I can read the screen."
            }
            val savedId = repository.addMessage(
                role = "goldy", text = msg, languageCode = cfg.language.code,
                engineBadge = "SCREEN AI", connectorAction = "Accessibility Needed"
            )
            if (service == null) openAccessibilitySettings()
            if (cfg.autoSpeakEnabled) speakWithTone(msg, savedId)
            return true
        }

        if (isControl) {
            val goal = ScreenAgentEngine.extractControlGoal(query)
            val savedId = repository.addMessage(
                role = "goldy", text = "${cfg.userName}, kar rahi hoon: $goal",
                languageCode = cfg.language.code, engineBadge = "SCREEN AI",
                connectorAction = "Screen Control"
            )
            if (cfg.autoSpeakEnabled) speakShortPhoneLine("On it — $goal")
            else _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
            runPhoneUseGoal(goal)
            return true
        }

        val snapshot = service.observeScreenSnapshot()
        val localReady = localOpenAi.isAvailable(cfg.localAiEndpoint)
        val reply = if (localReady) {
            ScreenAgentEngine.readScreen(
                localOpenAi = localOpenAi,
                endpoint = cfg.localAiEndpoint,
                query = query,
                snapshot = snapshot,
                userName = cfg.userName,
                language = cfg.language
            ).getOrElse {
                "Screen par yeh likha hai: ${service.readVisibleScreenText(700).ifBlank { "readable text nahi mila" }}"
            }
        } else {
            "Screen par yeh likha hai: ${service.readVisibleScreenText(700).ifBlank { "readable text nahi mila" }}"
        }
        val savedId = repository.addMessage(
            role = "goldy", text = reply.take(1400), languageCode = cfg.language.code,
            engineBadge = if (localReady) "SCREEN AI" else "SCREEN READER",
            connectorAction = "Screen • ${snapshot.packageName.substringAfterLast('.')}"
        )
        if (cfg.autoSpeakEnabled) {
            speakWithTone(reply, savedId)
        } else {
            _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
        }
        return true
    }

    fun updateAutoSpeak(enabled: Boolean) {
        settingsRepo.update { it.copy(autoSpeakEnabled = enabled) }
    }

    fun updateSpeechRate(rate: Float) {
        settingsRepo.update { it.copy(speechRate = rate) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, rate, cfg.speechPitch, cfg.voiceTone)
    }

    fun updateSpeechPitch(pitch: Float) {
        settingsRepo.update { it.copy(speechPitch = pitch) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, cfg.speechRate, pitch, cfg.voiceTone)
    }

    fun updateDarkTheme(dark: Boolean) {
        settingsRepo.update { it.copy(darkTheme = dark) }
    }

    fun canDrawFloatingOverlay(): Boolean = GoldyFloatingOverlayService.canDrawOverlay(context)

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        if (enabled && !GoldyFloatingOverlayService.canDrawOverlay(context)) {
            _toastMessage.value = "Grant 'Display over other apps' permission to enable Goldy's Liquid Glass orb."
            openOverlayPermissionSettings()
            return
        }
        settingsRepo.update { it.copy(floatingOverlayEnabled = enabled) }
        if (enabled) {
            GoldyFloatingOverlayService.start(context)
            _toastMessage.value = "Goldy Liquid Glass bubble active on home screen!"
        } else {
            GoldyFloatingOverlayService.stop(context)
            _toastMessage.value = "Floating bubble hidden."
        }
    }

    fun openOverlayPermissionSettings() {
        runCatching {
            val uri = android.net.Uri.parse("package:${context.packageName}")
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                uri
            ).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            _toastMessage.value = "Open Phone Settings → Apps → Goldy → Display over other apps."
        }
    }

    fun setAutoAnswerCalls(enabled: Boolean) {
        settingsRepo.update { it.copy(autoAnswerCalls = enabled) }
        _toastMessage.value = if (enabled) {
            "Auto-Answer ON — Goldy will attend incoming calls and notify you."
        } else {
            "Auto-Answer OFF."
        }
    }

    fun saveThreeDProject(title: String, prompt: String, htmlContent: String) {
        viewModelScope.launch {
            repository.saveProject(
                GeneratedProjectEntity(
                    type = "3D",
                    title = title.ifBlank { "Goldy 3D Model" },
                    prompt = prompt.ifBlank { title },
                    framework = "Interactive 3D Canvas (.OBJ)",
                    codeContent = htmlContent,
                    engineBadge = "LOCAL"
                )
            )
            _toastMessage.value = "Saved 3D model '$title' to Builds!"
        }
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
        val cleanTopic = topic.trim()
        if (cleanTopic.isBlank()) return
        viewModelScope.launch {
            _deepResearchState.value = AsyncResultState.Loading
            val cfg = settings.value

            // Multi-angle live web gathering (free public APIs, no key required)
            val sources = if (geminiService.isNetworkAvailable()) {
                listOf(cleanTopic, "$cleanTopic overview facts", "$cleanTopic latest trends benefits")
                    .mapNotNull { q ->
                        InternetExplorerService.searchLiveWeb(
                            rawQuery = q,
                            preferHindi = cfg.language == AssistantLanguage.HINDI
                        )
                    }
                    .distinctBy { it.sourceUrl ?: it.title }
                    .take(4)
            } else emptyList()
            val sourceDigest = sources.joinToString("\n\n") { s ->
                "${s.title}${if (s.sourceUrl != null) " (${s.sourceUrl})" else ""}: ${s.summary}"
            }.ifBlank { "No live web results available; use well-established general knowledge about $cleanTopic." }
            val fallbackSources = sources.mapNotNull { s ->
                listOfNotNull(s.title, s.sourceUrl).joinToString(" — ").takeIf { it.isNotBlank() }
            }

            // Synthesize a structured cited report with the local LLM first
            if (localOpenAi.isAvailable(cfg.localAiEndpoint)) {
                val (system, user) = StudioBrainEngine.deepResearchPrompts(cleanTopic, sourceDigest, cfg.userName)
                val res = localOpenAi.chatOnce(
                    endpoint = cfg.localAiEndpoint,
                    systemPrompt = system,
                    userPrompt = user,
                    temperature = 0.2,
                    maxTokens = 1400,
                    readTimeoutSeconds = 150L
                )
                if (res.isSuccess) {
                    _deepResearchState.value = AsyncResultState.Success(
                        StudioBrainEngine.parseDeepResearch(res.getOrThrow(), cleanTopic, fallbackSources)
                    )
                    return@launch
                }
            }
            if (cfg.engineMode == EngineMode.HYBRID &&
                geminiService.isCloudReady() && geminiService.isNetworkAvailable()
            ) {
                geminiService.conductDeepResearch(cleanTopic, sourceDigest, cfg.userName)
                    .onSuccess { res -> _deepResearchState.value = AsyncResultState.Success(res) }
                    .onFailure {
                        _deepResearchState.value = AsyncResultState.Success(
                            localEngine.processDeepResearchOffline(cleanTopic, cfg.userName)
                        )
                    }
            } else {
                _deepResearchState.value = AsyncResultState.Success(
                    localEngine.processDeepResearchOffline(cleanTopic, cfg.userName)
                )
            }
        }
    }

    fun resetDeepResearchState() {
        _deepResearchState.value = AsyncResultState.Idle
    }

    fun generateAiImage(prompt: String) {
        if (!geminiService.isNetworkAvailable()) {
            _imageCreatorState.value = AsyncResultState.Error("Internet connection is required to generate images.")
            return
        }
        viewModelScope.launch {
            _imageCreatorState.value = AsyncResultState.Loading
            FreeImageGenerator.generateImage(prompt)
                .onSuccess { bmp ->
                    _imageCreatorState.value = AsyncResultState.Success(ImageCreationResult(prompt, bmp))
                }
                .onFailure { err ->
                    _imageCreatorState.value = AsyncResultState.Error(err.localizedMessage ?: "Image generation failed.")
                }
        }
    }

    fun resetImageCreatorState() {
        _imageCreatorState.value = AsyncResultState.Idle
    }

    fun consumeImageCreatorAutoPrompt() {
        _imageCreatorAutoPrompt.value = null
    }

    /**
     * Runs the multi-agent orchestrator on a free-text prompt.
     * Goldy decides which specialist agent(s) handle the task.
     */
    fun runAgentTask(prompt: String, onComplete: (List<AgentResult>) -> Unit = {}) {
        val taskType = AgentOrchestrator.detectTaskType(prompt)
        val task = AgentTask(type = taskType, prompt = prompt)
        _agentRunning.value = true
        clearAgentResults()
        viewModelScope.launch {
            try {
                val results = AgentOrchestrator.orchestrate(context, task)
                _agentResults.value = results.toMutableList()
                _agentRunning.value = false
                onComplete(results)
            } catch (e: Exception) {
                _agentRunning.value = false
                _toastMessage.value = "Multi-agent task failed: ${e.localizedMessage}"
            }
        }
    }

    /**
     * Online AI Brain: Cloud Gemini as the primary chat brain.
     * Streams partial responses back to UI via onPartial callback.
     */
    suspend fun runCloudAIBrain(
        prompt: String,
        systemPrompt: String,
        onPartial: (String) -> Unit
    ): Result<String> {
        val key = settings.value.geminiApiKey
        if (key.isBlank()) {
            return Result.failure(IllegalStateException("Gemini API key is not set."))
        }
        _cloudAIEnabled.value = true
        return try {
            val result = geminiService.generateText(
                systemInstruction = systemPrompt,
                prompt = prompt,
                primaryModel = "gemini-2.0-flash",
                fallbackModel = "gemini-1.5-flash",
                maxOutputTokens = 1024,
                onPartial = { partial: String ->
                    _cloudAIReply.value = partial
                    onPartial(partial)
                },
                timeoutMs = 20_000L
            )
            _cloudAIReply.value = null
            result
        } catch (e: Exception) {
            _cloudAIReply.value = null
            Result.failure(e)
        }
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

                    // Local LLM first; optional cloud screenshot planning only if local server is off
                    val useLocalLlm = localOpenAi.isAvailable(cfg.localAiEndpoint)
                    val useCloud = !useLocalLlm && cfg.engineMode == EngineMode.HYBRID &&
                        geminiService.isCloudReady() && geminiService.isNetworkAvailable()
                    val screenshot = if (useCloud) service.captureScreenshotBitmap() else null

                    // 2. PLAN (strictly single-step)
                    val plannerName = if (useLocalLlm) "LOCAL LLM" else if (useCloud) "GEMINI" else "SMART PARSER"
                    _phoneUseState.value = _phoneUseState.value.copy(statusLine = "Step $step: Planning ($plannerName)…")
                    val action = when {
                        useLocalLlm -> ScreenAgentEngine.planAction(
                            localOpenAi = localOpenAi,
                            endpoint = cfg.localAiEndpoint,
                            goal = cleanGoal,
                            snapshot = snapshot,
                            previousSteps = previousSummaries,
                            userName = cfg.userName
                        ).getOrElse { PhoneUseParser.fallbackSingleStep(snapshot, cleanGoal) }
                        useCloud -> {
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
                        }
                        else -> PhoneUseParser.fallbackSingleStep(snapshot, cleanGoal)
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
                            if (!useLocalLlm && !useCloud) {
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

    private fun runLiveCoderStream(prompt: String, existingHtml: String?, stylePreset: String) {
        liveCoderJob?.cancel()
        localOpenAi.cancel()
        val cfg = settings.value
        val startedAt = System.currentTimeMillis()
        val localEndpoint = cfg.localAiEndpoint
        _liveCoderState.value = _liveCoderState.value.copy(
            prompt = if (existingHtml == null) prompt else _liveCoderState.value.prompt.ifBlank { prompt },
            stylePreset = stylePreset,
            htmlCode = if (existingHtml == null) "" else existingHtml,
            isStreaming = true,
            engineBadge = "LOCAL LLM",
            charsPerSec = 0,
            elapsedMs = 0L,
            lineCount = if (existingHtml == null) 0 else existingHtml.count { it == '\n' } + 1,
            viewMode = LiveCoderViewMode.CODE,
            statusMessage = if (existingHtml == null) "Connecting to local AI…" else "Applying edit with local AI…",
            errorMessage = null,
            savedProjectId = null
        )

        liveCoderJob = viewModelScope.launch {
            var aiSuccess = false
            try {
                // 1) Real on-device LLM (OpenAI-compatible llama-server / Ollama) — primary Skydive engine
                if (localOpenAi.isAvailable(localEndpoint)) {
                    val result = localOpenAi.streamWebsiteHtml(
                        endpoint = localEndpoint,
                        idea = prompt,
                        existingHtml = existingHtml,
                        stylePreset = stylePreset,
                        userName = cfg.userName,
                        onPartial = { partial ->
                            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                            _liveCoderState.value = _liveCoderState.value.copy(
                                htmlCode = partial,
                                lineCount = partial.count { it == '\n' } + 1,
                                charsPerSec = ((partial.length * 1000L) / elapsed).toInt(),
                                elapsedMs = elapsed,
                                engineBadge = "LOCAL LLM",
                                errorMessage = null
                            )
                        }
                    )
                    if (result.isSuccess) {
                        val finalHtml = result.getOrThrow()
                        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        _liveCoderState.value = _liveCoderState.value.copy(
                            htmlCode = finalHtml,
                            isStreaming = false,
                            lineCount = finalHtml.count { it == '\n' } + 1,
                            charsPerSec = ((finalHtml.length * 1000L) / elapsed).toInt(),
                            elapsedMs = elapsed,
                            engineBadge = "LOCAL LLM",
                            statusMessage = "Built with local AI in ${String.format(java.util.Locale.US, "%.1f", elapsed / 1000f)}s — tap Preview or edit live!"
                        )
                        aiSuccess = true
                    } else {
                        _liveCoderState.value = _liveCoderState.value.copy(
                            errorMessage = "Local LLM stream error: ${result.exceptionOrNull()?.localizedMessage ?: "unknown"}"
                        )
                    }
                } else {
                    _liveCoderState.value = _liveCoderState.value.copy(
                        errorMessage = "Local LLM not reachable at $localEndpoint — run ./goldie.sh in Termux."
                    )
                }

                // 2) Gemini cloud fallback when Firebase is configured and Hybrid mode is on
                if (!aiSuccess && cfg.engineMode == EngineMode.HYBRID &&
                    geminiService.isNetworkAvailable() && geminiService.isCloudReady()
                ) {
                    val result = geminiService.streamWebsiteHtml(
                        idea = prompt,
                        existingHtml = existingHtml,
                        stylePreset = stylePreset,
                        userName = cfg.userName,
                        onPartial = { partial ->
                            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                            _liveCoderState.value = _liveCoderState.value.copy(
                                htmlCode = partial,
                                lineCount = partial.count { it == '\n' } + 1,
                                charsPerSec = ((partial.length * 1000L) / elapsed).toInt(),
                                elapsedMs = elapsed,
                                engineBadge = "GEMINI"
                            )
                        }
                    )
                    if (result.isSuccess) {
                        val finalHtml = result.getOrThrow()
                        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        _liveCoderState.value = _liveCoderState.value.copy(
                            htmlCode = finalHtml,
                            isStreaming = false,
                            lineCount = finalHtml.count { it == '\n' } + 1,
                            charsPerSec = ((finalHtml.length * 1000L) / elapsed).toInt(),
                            elapsedMs = elapsed,
                            statusMessage = "Built in ${String.format(java.util.Locale.US, "%.1f", elapsed / 1000f)}s — tap Preview or edit live!"
                        )
                        aiSuccess = true
                    }
                }

                // 3) Smart domain-aware offline builder + live edits (works with zero external server!)
                if (!aiSuccess) {
                    val offlineHtml = if (existingHtml != null) {
                        SmartAppTemplates.applyLiveEdit(existingHtml, prompt)
                    } else if (FullStackProjectGenerator.matches(prompt)) {
                        FullStackProjectGenerator.generate(
                            prompt = prompt,
                            userName = cfg.userName
                        ).standaloneHtml
                    } else {
                        SmartAppTemplates.generate(
                            prompt = prompt,
                            userName = cfg.userName
                        )
                    }
                    val chunkSize = 110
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
                            engineBadge = "SMART",
                            errorMessage = null
                        )
                        delay(14L)
                    }
                    val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                    _liveCoderState.value = _liveCoderState.value.copy(
                        isStreaming = false,
                        errorMessage = null,
                        viewMode = LiveCoderViewMode.PREVIEW,
                        statusMessage = "Built in ${String.format(java.util.Locale.US, "%.1f", elapsed / 1000f)}s — live preview ready! Try 'Make it gold' or 'Add contact form'."
                    )
                }
            } catch (ce: CancellationException) {
                localOpenAi.cancel()
                throw ce
            } catch (e: Exception) {
                localOpenAi.cancel()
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
        localOpenAi.cancel()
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

    override fun onCleared() {
        super.onCleared()
        liveCoderJob?.cancel()
        cancelVoiceRestart()
        localOpenAi.cancel()
        phoneUseJob?.cancel()
        GoldyScreenService.onUserInterruptListener = null
        voiceController?.release()
        voiceController = null
    }
}
