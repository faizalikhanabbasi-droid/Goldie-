package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.AssistantLanguage
import com.example.data.EngineMode
import com.example.data.MainTab
import com.example.data.SubScreen
import com.example.data.VoiceListenState
import com.example.ui.GoldyViewModel
import com.example.ui.components.GoldyLogoMark
import com.example.ui.screens.AppLauncherSubScreen
import com.example.ui.screens.AppMakerScreen
import com.example.ui.screens.ConnectorsScreen
import com.example.ui.screens.GitHubSkillsScreen
import com.example.ui.screens.ProjectViewerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.screens.VoiceHomeScreen
import com.example.ui.screens.WebsiteMakerScreen
import com.example.ui.theme.GoldyTheme
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModel operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            GoldyApp()
        }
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
fun GoldyApp(vm: GoldyViewModel = viewModel()) {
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
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val batterySummary by vm.batterySummary.collectAsStateWithLifecycle()
    val storageSummary by vm.storageSummary.collectAsStateWithLifecycle()
    val launchableApps by vm.launchableApps.collectAsStateWithLifecycle()
    val appMakerState by vm.appMakerState.collectAsStateWithLifecycle()
    val websiteMakerState by vm.websiteMakerState.collectAsStateWithLifecycle()
    val githubSearchState by vm.githubSearchState.collectAsStateWithLifecycle()
    val githubImportState by vm.githubImportState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            vm.startSingleVoiceCommand()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    GoldyTheme(darkTheme = settings.darkTheme) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && subScreen == null) {
                        androidx.compose.foundation.layout.Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                            NavigationBar(
                                containerColor = PureBlack,
                                tonalElevation = 0.dp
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
                                            selectedIconColor = PureBlack,
                                            selectedTextColor = PureWhite,
                                            indicatorColor = PureWhite,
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
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && subScreen == null) {
                        NavigationRail(
                            containerColor = PureBlack,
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
                                        selectedIconColor = PureBlack,
                                        selectedTextColor = PureWhite,
                                        indicatorColor = PureWhite,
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
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.WebsiteMaker -> WebsiteMakerScreen(
                                state = websiteMakerState,
                                isOfflineMode = settings.engineMode == EngineMode.OFFLINE_ONLY,
                                onGenerate = vm::generateWebsite,
                                onBack = vm::closeSubScreen,
                                onShowToast = vm::showToast
                            )
                            activeSub is SubScreen.GitHubSkills -> GitHubSkillsScreen(
                                searchState = githubSearchState,
                                importState = githubImportState,
                                onSearch = vm::searchGitHubSkills,
                                onImportUrl = vm::importGitHubSkill,
                                onResetImport = vm::resetGitHubImportState,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.AppLauncher -> AppLauncherSubScreen(
                                apps = launchableApps,
                                onLaunch = vm::launchInstalledApp,
                                onBack = vm::closeSubScreen
                            )
                            activeSub is SubScreen.ProjectViewer -> {
                                val proj = projects.firstOrNull { it.id == activeSub.projectId }
                                if (proj != null) {
                                    ProjectViewerScreen(
                                        project = proj,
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
                                onToggleWakeWord = vm::setWakeWordEnabled,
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
                                onOpenSettings = { vm.selectTab(MainTab.SETTINGS) }
                            )
                            activeTab == MainTab.CONNECTORS -> ConnectorsScreen(
                                connectors = connectors,
                                batterySummary = batterySummary,
                                storageSummary = storageSummary,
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
                                onDeleteProject = vm::deleteProject
                            )
                            activeTab == MainTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                onUpdateUserName = vm::updateUserName,
                                onUpdateWakeWord = vm::updateWakeWord,
                                onSelectLanguage = vm::updateLanguage,
                                onSelectEngineMode = vm::updateEngineMode,
                                onToggleWakeWord = { wantOn ->
                                    if (wantOn && !hasMicPermission) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else vm.setWakeWordEnabled(wantOn)
                                },
                                onToggleAutoSpeak = vm::updateAutoSpeak,
                                onUpdateSpeechRate = vm::updateSpeechRate,
                                onUpdateSpeechPitch = vm::updateSpeechPitch,
                                onToggleDarkTheme = vm::updateDarkTheme,
                                onTestVoice = vm::testVoiceGreeting,
                                onClearChat = vm::clearChatHistory,
                                onClearProjects = vm::clearSavedProjects
                            )
                        }
                    }
                }
            }
        }
    }
}
