package com.example.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AssistantLanguage
import com.example.data.AssistantSettings
import com.example.data.AsyncResultState
import com.example.data.ConnectorDescriptor
import com.example.data.ConnectorId
import com.example.data.EngineMode
import com.example.data.GitHubRepoResult
import com.example.data.LaunchableApp
import com.example.data.MainTab
import com.example.data.SubScreen
import com.example.data.VoiceListenState
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GeneratedProjectEntity
import com.example.data.local.GoldyDatabase
import com.example.data.local.SkillEntity
import com.example.data.repository.GitHubSkillRepository
import com.example.data.repository.GoldyRepository
import com.example.data.repository.SettingsRepository
import com.example.engine.GeminiAiService
import com.example.engine.GoldyVoiceController
import com.example.engine.LocalAssistantEngine
import com.example.engine.PhoneConnectorManager
import com.example.engine.VoiceCallbacks
import kotlinx.coroutines.CancellationException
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

    // GitHub Skill Search & Import states
    private val _githubSearchState = MutableStateFlow<AsyncResultState<List<GitHubRepoResult>>>(AsyncResultState.Idle)
    val githubSearchState: StateFlow<AsyncResultState<List<GitHubRepoResult>>> = _githubSearchState.asStateFlow()

    private val _githubImportState = MutableStateFlow<AsyncResultState<SkillEntity>>(AsyncResultState.Idle)
    val githubImportState: StateFlow<AsyncResultState<SkillEntity>> = _githubImportState.asStateFlow()

    private var awaitingCommandAfterWake = false
    private var voiceController: GoldyVoiceController? = null

    private val voiceCallbacks = object : VoiceCallbacks {
        override fun onRmsChanged(rmsDb: Float) {
            _rmsLevel.value = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onPartialText(text: String) {
            _partialTranscript.value = text
        }

        override fun onFinalText(text: String) {
            _partialTranscript.value = ""
            _rmsLevel.value = 0f
            handleSpokenTranscript(text)
        }

        override fun onListeningStarted() {
            _voiceState.value = if (settings.value.wakeWordEnabled && !awaitingCommandAfterWake) {
                VoiceListenState.WakeListening
            } else {
                VoiceListenState.ActiveListening
            }
        }

        override fun onListeningError(message: String, shouldRestartWake: Boolean) {
            _partialTranscript.value = ""
            _rmsLevel.value = 0f
            if (shouldRestartWake && settings.value.wakeWordEnabled) {
                _voiceState.value = VoiceListenState.WakeListening
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled && _voiceState.value !is VoiceListenState.Speaking) {
                        voiceController?.startListening(settings.value.language, wakeMode = true)
                    }
                }, 900L)
            } else {
                _voiceState.value = VoiceListenState.Error(message)
            }
        }

        override fun onSpeakingStateChanged(speaking: Boolean) {
            if (speaking) {
                _voiceState.value = VoiceListenState.Speaking
            } else if (_voiceState.value is VoiceListenState.Speaking) {
                if (awaitingCommandAfterWake) {
                    awaitingCommandAfterWake = false
                    _voiceState.value = VoiceListenState.ActiveListening
                    mainHandler.postDelayed({
                        voiceController?.startListening(settings.value.language, wakeMode = false)
                    }, 220L)
                } else if (settings.value.wakeWordEnabled) {
                    _voiceState.value = VoiceListenState.WakeListening
                    mainHandler.postDelayed({
                        if (settings.value.wakeWordEnabled) {
                            voiceController?.startListening(settings.value.language, wakeMode = true)
                        }
                    }, 450L)
                } else {
                    _voiceState.value = VoiceListenState.Idle
                }
            }
        }
    }

    init {
        voiceController = GoldyVoiceController(context, voiceCallbacks)
        val initial = settings.value
        voiceController?.updateVoiceSettings(initial.language, initial.speechRate, initial.speechPitch)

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

    fun refreshSystemTelemetry() {
        _batterySummary.value = connectorManager.getBatterySummary()
        _storageSummary.value = connectorManager.getStorageSummary()
        _launchableApps.value = connectorManager.getLaunchableApps()
        _torchRefreshTick.value += 1
    }

    fun startSingleVoiceCommand() {
        awaitingCommandAfterWake = false
        voiceController?.stopSpeaking()
        voiceController?.startListening(settings.value.language, wakeMode = false)
    }

    fun stopVoice() {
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

    private fun handleSpokenTranscript(text: String) {
        val cfg = settings.value
        val (hasWake, remainder) = localEngine.stripWakeWord(text, cfg.wakeWord)

        if (cfg.wakeWordEnabled && !awaitingCommandAfterWake) {
            if (!hasWake) {
                // Keep looping in wake word mode silently
                mainHandler.postDelayed({
                    if (settings.value.wakeWordEnabled) {
                        voiceController?.startListening(cfg.language, wakeMode = true)
                    }
                }, 350L)
                return
            }
            if (remainder.isBlank()) {
                // User just said "Hey Goldy" -> reply by name "Faiz" and listen for command!
                val reply = localEngine.wakeReply(cfg.userName, cfg.language)
                viewModelScope.launch {
                    repository.addMessage("user", text, cfg.language.code, "LOCAL")
                    repository.addMessage("goldy", reply, cfg.language.code, "LOCAL", "Wake Word")
                    if (cfg.autoSpeakEnabled) {
                        awaitingCommandAfterWake = true
                        voiceController?.speak(reply)
                    } else {
                        _voiceState.value = VoiceListenState.ActiveListening
                        voiceController?.startListening(cfg.language, wakeMode = false)
                    }
                }
                return
            }
            submitCommand(remainder, spokenTextDisplay = text)
            return
        }

        val cleanedQuery = if (hasWake && remainder.isNotBlank()) remainder else text
        submitCommand(cleanedQuery, spokenTextDisplay = text)
    }

    fun submitCommand(query: String, spokenTextDisplay: String? = null) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val cfg = settings.value

        // If typed "Hey Goldy" alone, greet by name!
        val (hasWake, remainder) = localEngine.stripWakeWord(trimmed, cfg.wakeWord)
        val effectiveQuery = if (hasWake && remainder.isBlank()) {
            val greet = localEngine.wakeReply(cfg.userName, cfg.language)
            viewModelScope.launch {
                repository.addMessage("user", spokenTextDisplay ?: trimmed, cfg.language.code, "LOCAL")
                repository.addMessage("goldy", greet, cfg.language.code, "LOCAL", "Wake Word")
                if (cfg.autoSpeakEnabled) voiceController?.speak(greet)
            }
            return
        } else if (hasWake) remainder else trimmed

        viewModelScope.launch {
            _voiceState.value = VoiceListenState.Processing
            repository.addMessage(
                role = "user",
                text = spokenTextDisplay ?: trimmed,
                languageCode = cfg.language.code,
                engineBadge = "USER"
            )

            val enabledSkills = repository.getEnabledSkills()
            val localOutcome = localEngine.tryExecuteLocalCommand(
                rawQuery = effectiveQuery,
                userName = cfg.userName,
                language = cfg.language,
                enabledConnectors = _connectorConfigMap.value,
                enabledSkills = enabledSkills
            )
            _torchRefreshTick.value += 1

            if (localOutcome.handled) {
                repository.addMessage(
                    role = "goldy",
                    text = localOutcome.reply,
                    languageCode = cfg.language.code,
                    engineBadge = localOutcome.engineBadge,
                    connectorAction = localOutcome.actionLabel
                )
                if (cfg.autoSpeakEnabled) {
                    voiceController?.speak(localOutcome.reply)
                } else {
                    _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                }
                when (localOutcome.openSubScreen) {
                    "APP_MAKER" -> openSubScreen(SubScreen.AppMaker)
                    "WEBSITE_MAKER" -> openSubScreen(SubScreen.WebsiteMaker)
                    "GITHUB_SKILLS" -> openSubScreen(SubScreen.GitHubSkills)
                    "APP_LAUNCHER" -> openSubScreen(SubScreen.AppLauncher)
                }
                return@launch
            }

            // Use Cloud Gemini AI in Hybrid mode when online; otherwise graceful offline local engine!
            val canUseCloud = cfg.engineMode == EngineMode.HYBRID && geminiService.isNetworkAvailable()
            if (canUseCloud) {
                _streamingReply.value = ""
                val result = geminiService.generateAssistantReply(
                    query = effectiveQuery,
                    userName = cfg.userName,
                    language = cfg.language,
                    enabledSkills = enabledSkills,
                    onPartial = { partial -> _streamingReply.value = partial }
                )
                _streamingReply.value = null
                result.onSuccess { reply ->
                    repository.addMessage(
                        role = "goldy",
                        text = reply,
                        languageCode = cfg.language.code,
                        engineBadge = "GEMINI"
                    )
                    if (cfg.autoSpeakEnabled) {
                        voiceController?.speak(reply)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }.onFailure { err ->
                    // Surface transparent note and still keep assistant responsive offline
                    val msg = "Online AI unavailable (${err.localizedMessage ?: "error"}). Falling back to Offline Local."
                    _toastMessage.value = msg
                    val fallback = localEngine.offlineFallbackReply(cfg.userName, effectiveQuery, cfg.language)
                    repository.addMessage("goldy", fallback, cfg.language.code, "LOCAL")
                    if (cfg.autoSpeakEnabled) {
                        voiceController?.speak(fallback)
                    } else {
                        _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
                    }
                    return@launch
                }
            }

            val offlineReply = localEngine.offlineFallbackReply(cfg.userName, effectiveQuery, cfg.language)
            repository.addMessage("goldy", offlineReply, cfg.language.code, "LOCAL")
            if (cfg.autoSpeakEnabled) {
                voiceController?.speak(offlineReply)
            } else {
                _voiceState.value = if (cfg.wakeWordEnabled) VoiceListenState.WakeListening else VoiceListenState.Idle
            }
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
            ConnectorId.SMS_MESSAGES -> connectorManager.openSms()
            ConnectorId.WHATSAPP -> connectorManager.openWhatsApp("Hello from ${cfg.userName} via Goldy!")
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

    // GitHub Skills
    fun searchGitHubSkills(query: String) {
        _githubSearchState.value = AsyncResultState.Loading
        viewModelScope.launch {
            val res = githubRepo.searchRepositories(query)
            res.onSuccess { list ->
                _githubSearchState.value = AsyncResultState.Success(list)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _githubSearchState.value = AsyncResultState.Error(err.localizedMessage ?: "GitHub search failed.")
            }
        }
    }

    fun importGitHubSkill(urlOrRepo: String) {
        _githubImportState.value = AsyncResultState.Loading
        viewModelScope.launch {
            val res = githubRepo.importSkillFromUrl(urlOrRepo)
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
        voiceController?.updateVoiceSettings(language, cfg.speechRate, cfg.speechPitch)
    }

    fun updateEngineMode(mode: EngineMode) {
        settingsRepo.update { it.copy(engineMode = mode) }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        settingsRepo.update { it.copy(autoSpeakEnabled = enabled) }
    }

    fun updateSpeechRate(rate: Float) {
        settingsRepo.update { it.copy(speechRate = rate) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, rate, cfg.speechPitch)
    }

    fun updateSpeechPitch(pitch: Float) {
        settingsRepo.update { it.copy(speechPitch = pitch) }
        val cfg = settings.value
        voiceController?.updateVoiceSettings(cfg.language, cfg.speechRate, pitch)
    }

    fun updateDarkTheme(dark: Boolean) {
        settingsRepo.update { it.copy(darkTheme = dark) }
    }

    fun testVoiceGreeting() {
        val cfg = settings.value
        val msg = localEngine.greetingFor(cfg.userName, cfg.language)
        voiceController?.speak(msg)
        _toastMessage.value = msg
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

    override fun onCleared() {
        super.onCleared()
        voiceController?.release()
        voiceController = null
    }
}
