package com.example

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.screens.SmartConnectHubScreen
import com.example.ui.screens.TermuxTerminalScreen
import com.example.ui.screens.ExpansionPackScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.AssistantLanguage
import com.example.data.EngineMode
import com.example.data.MainTab
import com.example.data.SubScreen
import com.example.data.VoiceListenState
import com.example.ui.GoldyViewModel
import com.example.ui.components.FloatingGeminiPill
import com.example.ui.components.GoldyAssistantOverlay
import com.example.ui.components.GoldyLogoMark
import com.example.ui.screens.AdaptiveAgentStudioScreen
import com.example.ui.screens.ApkConverterScreen
import com.example.ui.screens.AppLauncherSubScreen
import com.example.ui.screens.AppMakerScreen
import com.example.ui.screens.AutomationStudioScreen
import com.example.ui.screens.CalculatorStudioScreen
import com.example.ui.screens.CodingStudioScreen
import com.example.ui.screens.ConnectorsScreen
import com.example.ui.screens.DeepResearchStudioScreen
import com.example.ui.screens.GitHubSkillsScreen
import com.example.ui.screens.ImageCreatorStudioScreen
import com.example.ui.screens.Model3DStudioScreen
import com.example.ui.screens.LiveCoderScreen
import com.example.ui.screens.PhoneUseAgentScreen
import com.example.ui.screens.ProjectViewerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.screens.StyleRemixScreen
import com.example.ui.screens.ThreeDStudioScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.screens.VoiceHomeScreen
import com.example.ui.screens.WebAppPlayerScreen
import com.example.ui.screens.WebsiteMakerScreen
import com.example.ui.theme.GoldyTheme
import com.example.ui.theme.LocalGoldyGlass
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite

class MainActivity : ComponentActivity() {
    private val assistTriggerTick = mutableIntStateOf(0)
    private val open3dPromptState = mutableStateOf("")
    private val screenShareTriggerTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModel operations.
        configureAppCheck(this, intent)

        if (isAssistIntent(intent)) {
            assistTriggerTick.intValue += 1
        }
        intent?.getStringExtra("open_3d_prompt")?.takeIf { it.isNotBlank() }?.let {
            open3dPromptState.value = it
        }
        if (intent?.getBooleanExtra("request_screen_share", false) == true) {
            screenShareTriggerTick.intValue += 1
        }

        enableEdgeToEdge()
        setContent {
            GoldyApp(
                assistTriggerTick = assistTriggerTick.intValue,
                pending3dPrompt = open3dPromptState.value,
                onConsumed3dPrompt = { open3dPromptState.value = "" },
                externalScreenShareTick = screenShareTriggerTick.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isAssistIntent(intent)) {
            assistTriggerTick.intValue += 1
        }
        intent.getStringExtra("open_3d_prompt")?.takeIf { it.isNotBlank() }?.let {
            open3dPromptState.value = it
        }
        if (intent.getBooleanExtra("request_screen_share", false)) {
            screenShareTriggerTick.intValue += 1
        }
    }

    private fun isAssistIntent(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        return action == Intent.ACTION_ASSIST || action == Intent.ACTION_VOICE_COMMAND
    }
}

private data class NavItem(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val GOLDY_NAV_ITEMS = listOf(
    NavItem(MainTab.VOICE, "Goldy", Icons.Filled.Mic, Icons.Outlined.Mic, "nav_voice"),
    NavItem(MainTab.CONNECTORS, "Connectors", Icons.Filled.Extension, Icons.Outlined.Extension, "nav_connectors"),
    NavItem(MainTab.SKILLS, "Skills", Icons.Filled.Build, Icons.Outlined.Build, "nav_skills"),
    NavItem(MainTab.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun GoldyApp(
    assistTriggerTick: Int = 0,
    pending3dPrompt: String = "",
    onConsumed3dPrompt: () -> Unit = {},
    externalScreenShareTick: Int = 0,
    vm: GoldyViewModel = viewModel()
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val skills by vm.skills.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val connectors by vm.connectors.collectAsStateWithLifecycle()
    val activeTab by vm.activeTab.collectAsStateWithLifecycle()
    val subScreen by vm.subScreen.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val rmsLevel by vm.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val streamingReply by vm.streamingReply.collectAsStateWithLifecycle()
    val speakingMessageId by vm.speakingMessageId.collectAsStateWithLifecycle()
    val unlockRequestTick by vm.unlockRequestTick.collectAsStateWithLifecycle()
    val showAssistantOverlay by vm.showAssistantOverlay.collectAsStateWithLifecycle()
    val pendingAttachment by vm.pendingAttachment.collectAsStateWithLifecycle()
    val styleRemixState by vm.styleRemixState.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val batterySummary by vm.batterySummary.collectAsStateWithLifecycle()
    val storageSummary by vm.storageSummary.collectAsStateWithLifecycle()
    val launchableApps by vm.launchableApps.collectAsStateWithLifecycle()
    val appMakerState by vm.appMakerState.collectAsStateWithLifecycle()
    val websiteMakerState by vm.websiteMakerState.collectAsStateWithLifecycle()
    val githubSearchState by vm.githubSearchState.collectAsStateWithLifecycle()
    val githubImportState by vm.githubImportState.collectAsStateWithLifecycle()
    val codingStudioState by vm.codingStudioState.collectAsStateWithLifecycle()
    val calculatorState by vm.calculatorState.collectAsStateWithLifecycle()
    val deepResearchState by vm.deepResearchState.collectAsStateWithLifecycle()
    val imageCreatorState by vm.imageCreatorState.collectAsStateWithLifecycle()
    val dataPackStatus by vm.dataPackStatus.collectAsStateWithLifecycle()
    val automationRules by vm.automationRules.collectAsStateWithLifecycle()
    val automationLogs by vm.automationLogs.collectAsStateWithLifecycle()
    val adaptiveAgentState by vm.adaptiveAgentState.collectAsStateWithLifecycle()
    val phoneUseState by vm.phoneUseState.collectAsStateWithLifecycle()
    val liveCoderState by vm.liveCoderState.collectAsStateWithLifecycle()
    val squadState by vm.squadState.collectAsStateWithLifecycle()
    val screenShareState by vm.screenShareState.collectAsStateWithLifecycle()
    val ultraPackInfo by vm.ultraPackInfo.collectAsStateWithLifecycle()
    val ultraPackProgress by vm.ultraPackProgress.collectAsStateWithLifecycle()
    val deviceTtsVoices by vm.deviceTtsVoices.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isScreenAccessEnabled by remember { mutableStateOf(vm.isScreenServiceEnabled()) }
    var canDrawOverlay by remember { mutableStateOf(vm.canDrawOverlay()) }
    var hasContactsPermission by remember { mutableStateOf(vm.hasContactsPermission()) }
    var hasCallPermissions by remember { mutableStateOf(vm.hasCallPermissions()) }
    var pendingEnableWakeWord by remember { mutableStateOf(false) }
    var contactsDeniedOnce by remember { mutableStateOf(false) }
    var callsDeniedOnce by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    isScreenAccessEnabled = vm.isScreenServiceEnabled()
                    canDrawOverlay = vm.canDrawOverlay()
                    hasContactsPermission = vm.hasContactsPermission()
                    hasCallPermissions = vm.hasCallPermissions()
                    vm.refreshPermissionsState()
                    vm.refreshPhoneUseServiceState()
                    vm.refreshUltraPack()
                    if (settings.floatingOverlayEnabled && canDrawOverlay &&
                        !com.example.engine.GoldyFloatingOverlayService.isRunning
                    ) {
                        com.example.engine.GoldyFloatingOverlayService.start(context)
                    }
                    vm.resumeWakeListenerIfNeeded()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    vm.pauseWakeListenerForBackground()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            if (pendingEnableWakeWord) {
                pendingEnableWakeWord = false
                vm.setWakeWordEnabled(true)
            } else {
                vm.startSingleVoiceCommand()
            }
        } else {
            pendingEnableWakeWord = false
            vm.showToast("Microphone permission is required for voice commands.")
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        contactsDeniedOnce = !granted
        vm.refreshPermissionsState()
        vm.showToast(
            if (granted) "Contacts connected — Goldy can now look up names for calls, WhatsApp & email."
            else "Contacts denied. Tap again to open App Settings and enable it."
        )
    }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        hasCallPermissions = vm.hasCallPermissions()
        callsDeniedOnce = !hasCallPermissions
        vm.refreshPermissionsState()
        vm.showToast(
            if (hasCallPermissions) "Call controls enabled — Goldy can place, answer & end calls!"
            else "Call permissions incomplete. Tap again to open App Settings."
        )
    }

    LaunchedEffect(assistTriggerTick) {
        if (assistTriggerTick > 0) {
            vm.openAssistantOverlay()
            if (hasMicPermission) {
                vm.startSingleVoiceCommand()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val screenShareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            vm.onMediaProjectionGranted(result.resultCode, data)
        } else {
            vm.onMediaProjectionCancelled()
        }
    }

    val requestProjectionTick by vm.requestMediaProjectionTick.collectAsStateWithLifecycle()
    var lastHandledProjectionTick by remember { mutableIntStateOf(0) }
    var lastHandledExternalShareTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(requestProjectionTick, externalScreenShareTick) {
        val hasNewInternal = requestProjectionTick > lastHandledProjectionTick
        val hasNewExternal = externalScreenShareTick > lastHandledExternalShareTick
        if (hasNewInternal) lastHandledProjectionTick = requestProjectionTick
        if (hasNewExternal) lastHandledExternalShareTick = externalScreenShareTick
        if ((hasNewInternal || hasNewExternal) && !screenShareState.isSharing) {
            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            val captureIntent = mgr?.createScreenCaptureIntent()
            if (captureIntent != null) {
                screenShareLauncher.launch(captureIntent)
            } else {
                vm.startLiveScreenShare()
            }
        }
    }

    LaunchedEffect(pending3dPrompt) {
        if (pending3dPrompt.isNotBlank()) {
            vm.openSubScreen(SubScreen.ThreeDStudio(pending3dPrompt))
            onConsumed3dPrompt()
        }
    }

    LaunchedEffect(unlockRequestTick) {
        if (unlockRequestTick > 0) {
            val activity = context as? Activity
            val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (keyguardManager == null || !keyguardManager.isKeyguardLocked) {
                vm.showToast("Phone is already unlocked.")
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                keyguardManager.requestDismissKeyguard(
                    activity,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() {
                            vm.showToast("Lock screen dismissed.")
                        }

                        override fun onDismissCancelled() {
                            vm.showToast("Android requires PIN/biometric to unlock.")
                            vm.openSmartLockSettings()
                        }

                        override fun onDismissError() {
                            vm.openSmartLockSettings()
                        }
                    }
                )
            } else {
                vm.openSmartLockSettings()
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    GoldyTheme(darkTheme = settings.darkTheme, themeStyle = settings.themeStyle) {
        val glass = LocalGoldyGlass.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useRail = maxWidth >= 600.dp
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.ime),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && subScreen == null && !imeVisible) {
                        // Apple Music-inspired translucent floating frosted glass capsule bottom bar
                        Box(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(30.dp),
                                color = glass.pillSurface,
                                tonalElevation = 6.dp,
                                shadowElevation = 8.dp,
                                modifier = Modifier.border(
                                    width = 1.dp,
                                    color = glass.pillBorder,
                                    shape = RoundedCornerShape(30.dp)
                                )
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets(0, 0, 0, 0)
                                ) {
                                    GOLDY_NAV_ITEMS.forEach { item ->
                                        val selected = activeTab == item.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { vm.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label, style = MaterialTheme.typography.labelMedium) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag(item.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useRail && subScreen == null) {
                        NavigationRail(
                            containerColor = glass.pillSurface,
                            header = {
                                GoldyLogoMark(size = 40.dp, cornerRadius = 10.dp)
                            },
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            GOLDY_NAV_ITEMS.forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val activeSub = subScreen
                        when {
                            activeSub is SubScreen.AppMaker -> AppMakerScreen(
                                state = appMakerState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onGenerate = vm::generateApp,
                                onRunFullscreen = { title, html ->
                                    vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                },
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.WebsiteMaker -> WebsiteMakerScreen(
                                state = websiteMakerState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onGenerate = vm::generateWebsite,
                                onRunFullscreen = { title, html ->
                                    vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                },
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.GitHubSkills -> GitHubSkillsScreen(
                                searchState = githubSearchState,
                                importState = githubImportState,
                                onSearch = { q, token -> vm.searchGitHubSkills(q, token) },
                                onImportUrl = { url, token -> vm.importGitHubSkill(url, token) },
                                onResetImport = vm::resetGitHubImportState,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.AppLauncher -> AppLauncherSubScreen(
                                apps = launchableApps,
                                onLaunch = vm::launchInstalledApp,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.ApkConverter -> ApkConverterScreen(
                                savedProjects = projects,
                                onReadUri = vm::readHtmlOrZipFromUri,
                                onRunWebApp = { title, html ->
                                    vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                },
                                onSaveConvertedApk = vm::saveConvertedApkProject,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.StyleRemix -> StyleRemixScreen(
                                state = styleRemixState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onGenerateRemix = vm::generateStyleRemix,
                                onReset = vm::resetStyleRemix,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.CodingAssistant -> CodingStudioScreen(
                                state = codingStudioState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onExecuteTask = vm::runCodingTask,
                                onResetState = vm::resetCodingStudioState,
                                onRunFullscreen = { title, html ->
                                    vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                },
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.CalculatorStudio -> CalculatorStudioScreen(
                                state = calculatorState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onCalculate = vm::solveCalculation,
                                onResetState = vm::resetCalculatorState,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.DeepResearchStudio -> DeepResearchStudioScreen(
                                state = deepResearchState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onResearch = vm::runDeepResearch,
                                onResetState = vm::resetDeepResearchState,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.ImageCreatorStudio -> ImageCreatorStudioScreen(
                                initialPrompt = activeSub.initialPrompt,
                                state = imageCreatorState,
                                onGenerateImage = vm::generateAiImage,
                                onGenerateDirectedImage = vm::generateDirectedAiImage,
                                onResetState = vm::resetImageCreatorState,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.Model3DStudio -> Model3DStudioScreen(
                                initialModelId = activeSub.initialModelId,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast,
                                onShareObj = vm::shareModel3DObj
                            )
                            activeSub is SubScreen.ThreeDStudio -> ThreeDStudioScreen(
                                initialPrompt = activeSub.initialPrompt,
                                onSaveProject = vm::saveThreeDProject,
                                onRunFullscreen = { title, html ->
                                    vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                },
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.VideoStudio -> VideoStudioScreen(
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast,
                                onAnalyzeVideo = { uri, cb -> vm.analyzeVideoWithGemini(uri, cb) }
                            )
                            activeSub is SubScreen.AutomationStudio -> AutomationStudioScreen(
                                rules = automationRules,
                                runLogs = automationLogs,
                                onToggleRule = vm::toggleAutomationRule,
                                onRunRule = vm::runAutomationRule,
                                onAddRule = vm::addAutomationRule,
                                onDeleteRule = vm::deleteAutomationRule,
                                onResetDefaults = vm::resetAutomationDefaults,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.AdaptiveAgentStudio -> AdaptiveAgentStudioScreen(
                                state = adaptiveAgentState,
                                onRunGoal = vm::runAdaptiveAgentGoal,
                                onToggleAutoPilot = vm::toggleAgentAutoPilot,
                                onConfirmPendingPlan = vm::confirmPendingAgentPlan,
                                onCancelPendingPlan = vm::cancelPendingAgentPlan,
                                onGiveFeedback = vm::submitAgentFeedback,
                                onAddLesson = vm::addAgentLesson,
                                onDeleteLesson = vm::deleteAgentLesson,
                                onClearMemory = vm::clearAgentMemory,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.PhoneUseAgent -> PhoneUseAgentScreen(
                                state = phoneUseState,
                                onRunGoal = vm::runPhoneUseGoal,
                                onStop = { vm.stopPhoneUseAgent("Stopped.") },
                                onConfirmPending = vm::confirmPendingPhoneAction,
                                onCancelPending = vm::cancelPendingPhoneAction,
                                onObserveNow = vm::observePhoneScreenNow,
                                onOpenAccessibilitySettings = vm::openAccessibilitySettings,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.LiveCoder -> LiveCoderScreen(
                                state = liveCoderState,
                                isListeningVoice = voiceState is VoiceListenState.ActiveListening,
                                onBuildLive = vm::startLiveCoderBuild,
                                onApplyEdit = vm::applyLiveCoderEdit,
                                onStopStream = vm::stopLiveCoderStream,
                                onSetViewMode = vm::setLiveCoderViewMode,
                                onSetStylePreset = vm::setLiveCoderStylePreset,
                                onSelectFile = vm::selectLiveCoderFile,
                                onRunAudit = vm::runLiveCoderAuditNow,
                                onVoiceCommandClick = {
                                    if (voiceState is VoiceListenState.ActiveListening) {
                                        vm.stopVoice()
                                    } else if (hasMicPermission) {
                                        vm.startSingleVoiceCommand()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onSaveProject = vm::saveLiveCoderProject,
                                onExportZip = vm::exportLiveCoderProjectZip,
                                onOpenFullscreen = { title, html ->
                                    vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                },
                                onShowToast = vm::showToast,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.SmartConnectHub -> SmartConnectHubScreen(
                                onShowToast = vm::showToast,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.TermuxTerminal -> TermuxTerminalScreen(
                                onShowToast = vm::showToast,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.ExpansionPack -> ExpansionPackScreen(
                                onShowToast = vm::showToast,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.WebAppPlayer -> WebAppPlayerScreen(
                                title = activeSub.title,
                                htmlContent = activeSub.htmlContent,
                                onBack = { vm.openSubScreen(SubScreen.ApkConverter) }
                            )
                            activeSub is SubScreen.ProjectViewer -> {
                                val proj = projects.firstOrNull { it.id == activeSub.projectId }
                                if (proj != null) {
                                    ProjectViewerScreen(
                                        project = proj,
                                        onRunFullscreen = { title, html ->
                                            vm.openSubScreen(SubScreen.WebAppPlayer(title, html))
                                        },
                                        onDelete = { vm.deleteProject(proj.id) },
                                        onBack = vm::closeSubScreen,
                                        onShowToast = vm::showToast
                                    )
                                } else {
                                    vm.closeSubScreen()
                                }
                            }
                            activeTab == MainTab.VOICE -> VoiceHomeScreen(
                                settings = settings,
                                voiceState = voiceState,
                                rmsLevel = rmsLevel,
                                partialTranscript = partialTranscript,
                                streamingReply = streamingReply,
                                messages = messages,
                                speakingMessageId = speakingMessageId,
                                pendingAttachment = pendingAttachment,
                                hasMicPermission = hasMicPermission,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onOrbClick = {
                                    if (voiceState is VoiceListenState.ActiveListening ||
                                        voiceState is VoiceListenState.Speaking
                                    ) {
                                        vm.stopVoice()
                                    } else {
                                        vm.startSingleVoiceCommand()
                                    }
                                },
                                onToggleWakeWord = { wantOn ->
                                    if (wantOn && !hasMicPermission) {
                                        pendingEnableWakeWord = true
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        vm.setWakeWordEnabled(wantOn)
                                    }
                                },
                                onToggleAutoSpeak = vm::toggleAutoSpeak,
                                onSpeakMessage = vm::speakMessage,
                                onDeleteMessage = vm::deleteChatMessage,
                                onClearChat = vm::clearChatHistory,
                                onAttachUri = vm::attachUri,
                                onClearAttachment = vm::clearPendingAttachment,
                                onOpenApkConverter = { vm.openSubScreen(SubScreen.ApkConverter) },
                                onOpenCodingStudio = { vm.openSubScreen(SubScreen.CodingAssistant) },
                                onOpenStyleRemix = { vm.openSubScreen(SubScreen.StyleRemix) },
                                onOpenThreeDStudio = { vm.openSubScreen(SubScreen.ThreeDStudio()) },
                                onOpenVideoStudio = { vm.openSubScreen(SubScreen.VideoStudio) },
                                imeVisible = imeVisible,
                                onSubmitCommand = vm::submitCommand,
                                onCycleLanguage = {
                                    val langs = AssistantLanguage.entries
                                    val next = langs[(langs.indexOf(settings.language) + 1) % langs.size]
                                    vm.updateLanguage(next)
                                },
                                onToggleEngineMode = {
                                    val next = if (settings.engineMode == EngineMode.HYBRID) {
                                        EngineMode.OFFLINE_ONLY
                                    } else EngineMode.HYBRID
                                    vm.updateEngineMode(next)
                                },
                                onCycleVoiceTone = vm::cycleVoiceTone,
                                onOpenSettings = { vm.selectTab(MainTab.SETTINGS) }
                            )
                            activeTab == MainTab.CONNECTORS -> ConnectorsScreen(
                                connectors = connectors,
                                batterySummary = batterySummary,
                                storageSummary = storageSummary,
                                hasContactsPermission = hasContactsPermission,
                                hasCallPermissions = hasCallPermissions,
                                onRequestContactsPermission = {
                                    when {
                                        hasContactsPermission -> vm.showToast("Contacts access is already ON!")
                                        contactsDeniedOnce -> {
                                            vm.showToast("Opening App Settings — enable Contacts permission there.")
                                            vm.openAppPermissionSettings()
                                        }
                                        else -> contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    }
                                },
                                onRequestCallPermissions = {
                                    when {
                                        hasCallPermissions -> vm.showToast("Call Controls are already ON!")
                                        callsDeniedOnce -> {
                                            vm.showToast("Opening App Settings — enable Phone permission there.")
                                            vm.openAppPermissionSettings()
                                        }
                                        else -> {
                                            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                arrayOf(
                                                    Manifest.permission.CALL_PHONE,
                                                    Manifest.permission.ANSWER_PHONE_CALLS
                                                )
                                            } else {
                                                arrayOf(Manifest.permission.CALL_PHONE)
                                            }
                                            callPermissionsLauncher.launch(perms)
                                        }
                                    }
                                },
                                onSendWhatsApp = vm::sendWhatsApp,
                                onSendInstagram = vm::sendInstagramDm,
                                onSendEmail = vm::sendEmailDraft,
                                onPlaceCall = vm::placeDirectCall,
                                onAnswerCall = vm::answerIncomingCall,
                                onEndCall = vm::endCurrentCall,
                                onOpenCallLogs = vm::openCallHistory,
                                onToggleConnector = vm::toggleConnector,
                                onRunConnector = vm::runConnector,
                                onRefreshTelemetry = vm::refreshSystemTelemetry
                            )
                            activeTab == MainTab.SKILLS -> SkillsScreen(
                                skills = skills,
                                projects = projects,
                                onOpenSubScreen = vm::openSubScreen,
                                onToggleSkill = vm::toggleSkillEnabled,
                                onDeleteSkill = vm::deleteCustomSkill,
                                onAddCustomSkill = vm::addCustomSkill,
                                onDeleteProject = vm::deleteProject,
                                squadState = squadState,
                                screenShareState = screenShareState,
                                onOpenFloatingOverlay = vm::openAssistantOverlay,
                                onToggleScreenShare = vm::toggleLiveScreenShare,
                                onRunVisionAudit = { vm.runVisionAudit() },
                                onOpenConnectorsTab = { vm.selectTab(MainTab.CONNECTORS) },
                                onSelectAgent = vm::selectSquadAgent
                            )
                            activeTab == MainTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                onUpdateUserName = vm::updateUserName,
                                onUpdateWakeWord = vm::updateWakeWord,
                                onSelectLanguage = vm::updateLanguage,
                                onSelectEngineMode = vm::updateEngineMode,
                                onUpdateLocalAiEndpoint = vm::updateLocalAiEndpoint,
                                onUpdateGeminiApiKey = vm::updateGeminiApiKey,
                                onTestGeminiApiKey = vm::testGeminiApiKey,
                                onSelectVoiceTone = vm::updateVoiceTone,
                                onSelectGeminiVoice = vm::updatePreferredGeminiVoice,
                                deviceTtsVoices = deviceTtsVoices,
                                onSelectSystemVoice = vm::selectSystemVoice,
                                onRefreshDeviceVoices = vm::refreshDeviceVoices,
                                onToggleAiFemaleVoice = vm::updateUseAiFemaleVoice,
                                onToggleWakeWord = { wantOn ->
                                    if (wantOn && !hasMicPermission) {
                                        pendingEnableWakeWord = true
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else vm.setWakeWordEnabled(wantOn)
                                },
                                onToggleAutoSpeak = vm::updateAutoSpeak,
                                onUpdateSpeechRate = vm::updateSpeechRate,
                                onUpdateSpeechPitch = vm::updateSpeechPitch,
                                onToggleDarkTheme = vm::updateDarkTheme,
                                onSelectThemeStyle = vm::updateThemeStyle,
                                onTestVoice = vm::testVoiceGreeting,
                                onOpenSystemTtsSettings = vm::openSystemTtsSettings,
                                isScreenAccessEnabled = isScreenAccessEnabled,
                                canDrawOverlay = canDrawOverlay,
                                onToggleFloatingOverlay = { wantOn ->
                                    if (wantOn && !vm.canDrawOverlay()) {
                                        vm.showToast("Allow 'Display over other apps' first.")
                                        vm.openOverlayPermission()
                                    } else {
                                        vm.setFloatingOverlayEnabled(wantOn)
                                        canDrawOverlay = vm.canDrawOverlay()
                                    }
                                },
                                onOpenOverlayPermission = vm::openOverlayPermission,
                                onOpenOverlayAppList = vm::openOverlayAppListSettings,
                                onOpenAppInfoSettings = vm::openAppInfoSettings,
                                onToggleAutoAnswerCalls = { wantOn ->
                                    if (wantOn && !hasCallPermissions) {
                                        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            arrayOf(
                                                Manifest.permission.CALL_PHONE,
                                                Manifest.permission.ANSWER_PHONE_CALLS,
                                                Manifest.permission.READ_PHONE_STATE
                                            )
                                        } else {
                                            arrayOf(
                                                Manifest.permission.CALL_PHONE,
                                                Manifest.permission.READ_PHONE_STATE
                                            )
                                        }
                                        callPermissionsLauncher.launch(perms)
                                    }
                                    vm.setAutoAnswerCallsEnabled(wantOn)
                                },
                                onOpenAccessibilitySettings = vm::openAccessibilitySettings,
                                onOpenDefaultAssistantSettings = vm::openDefaultAssistantSettings,
                                onOpenSmartLockSettings = vm::openSmartLockSettings,
                                dataPackStatus = dataPackStatus,
                                ultraPackInfo = ultraPackInfo,
                                ultraPackProgress = ultraPackProgress,
                                onDownloadUltraPack = vm::downloadUltraPack,
                                onAttachUltraPack = vm::attachUltraPack,
                                onRefreshUltraPack = vm::refreshUltraPack,
                                onExportUltraPack = vm::exportUltraPack,
                                onConnectDataPack = vm::connectDataPack,
                                onReverifyDataPack = vm::reverifyDataPack,
                                onDisconnectDataPack = vm::disconnectDataPack,
                                onClearChat = vm::clearChatHistory,
                                onClearProjects = vm::clearSavedProjects
                            )
                        }
                    }
                }
            }

            // Top-center Red Live Screen-Share timer pill (matches Android / Google Live red status indicator)
            if (screenShareState.isSharing) {
                Surface(
                    onClick = vm::stopLiveScreenShare,
                    shape = RoundedCornerShape(50),
                    color = Color(0xEB14161D),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 6.dp)
                        .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(50))
                        .testTag("top_red_screen_share_timer")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFDC2626))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PresentToAll,
                                contentDescription = "Live screen sharing",
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = screenShareState.formattedDuration,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop sharing screen",
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Compact animated Gemini orb when minimized (tiny 44.dp during Screen Share, normal otherwise)
            if (!showAssistantOverlay && !imeVisible) {
                FloatingGeminiPill(
                    isScreenSharing = screenShareState.isSharing,
                    shareDuration = screenShareState.formattedDuration,
                    activeAgent = squadState.activeAgent,
                    voiceState = voiceState,
                    rmsLevel = rmsLevel,
                    onClick = vm::openAssistantOverlay,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 14.dp, bottom = 172.dp)
                )
            }

            // Floating Gemini-style voice overlay triggered by "Hey Goldy", floating pill, or Digital Assistant gesture
            val latestGoldyMessage = remember(messages) {
                messages.lastOrNull { it.role == "goldy" }
            }
            val overlayAutoVoice by vm.overlayAutoVoice.collectAsStateWithLifecycle()
            val liveSpeakingCaption by vm.liveSpeakingCaption.collectAsStateWithLifecycle()
            GoldyAssistantOverlay(
                visible = showAssistantOverlay,
                settings = settings,
                voiceState = voiceState,
                rmsLevel = rmsLevel,
                partialTranscript = partialTranscript,
                streamingReply = streamingReply,
                latestGoldyMessage = latestGoldyMessage,
                liveSpeakingCaption = liveSpeakingCaption,
                squadState = squadState,
                screenShareState = screenShareState,
                overlayAutoVoice = overlayAutoVoice,
                onToggleOverlayAutoVoice = vm::toggleOverlayAutoVoice,
                onToggleSubtitles = vm::toggleSubtitles,
                onToggleScreenShare = vm::toggleLiveScreenShare,
                onSelectAgent = vm::selectSquadAgent,
                onRunVisionAudit = { vm.runVisionAudit() },
                onSubmitQuickPrompt = { prompt -> vm.submitCommand(prompt) },
                onMicOrStopClick = {
                    if (voiceState is VoiceListenState.ActiveListening ||
                        voiceState is VoiceListenState.Speaking
                    ) {
                        vm.stopVoice()
                    } else if (hasMicPermission) {
                        vm.startSingleVoiceCommand()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onReplayLatest = {
                    latestGoldyMessage?.let { vm.speakMessage(it) }
                },
                onOpenFullChat = {
                    vm.dismissAssistantOverlay()
                    vm.selectTab(MainTab.VOICE)
                    vm.closeSubScreen()
                },
                onDismiss = vm::dismissAssistantOverlay
            )
        }
    }
}
