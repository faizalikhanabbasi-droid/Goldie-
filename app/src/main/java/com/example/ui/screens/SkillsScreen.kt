package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.engine.AgentRuntimeStatus
import com.example.engine.LiveScreenShareState
import com.example.engine.SquadAgentId
import com.example.engine.SquadUiState
import com.example.engine.VisionSeverity
import com.example.data.SubScreen
import com.example.data.local.GeneratedProjectEntity
import com.example.data.local.SkillEntity
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun SkillsScreen(
    skills: List<SkillEntity>,
    projects: List<GeneratedProjectEntity>,
    onOpenSubScreen: (SubScreen) -> Unit,
    onToggleSkill: (Long, Boolean) -> Unit,
    onDeleteSkill: (Long) -> Unit,
    onAddCustomSkill: (name: String, desc: String, triggers: String, instructions: String) -> Unit,
    onDeleteProject: (Long) -> Unit,
    squadState: SquadUiState = SquadUiState(),
    screenShareState: LiveScreenShareState = LiveScreenShareState(),
    onOpenFloatingOverlay: () -> Unit = {},
    onToggleScreenShare: () -> Unit = {},
    onRunVisionAudit: () -> Unit = {},
    onOpenConnectorsTab: () -> Unit = {},
    onSelectAgent: (SquadAgentId) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero_banner") {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_skills_banner_noir_1798660951511)
                } else null

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.5f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_skills_banner_noir_1798660951511,
                        contentDescription = stringResource(R.string.skills_banner_desc),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        PureBlack.copy(alpha = 0.92f),
                                        PureBlack.copy(alpha = 0.65f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(label = "GOLDY MANAGER", accentColor = GoldAccent)
                            StatusPill(label = "LIVE WEB ON", accentColor = EmeraldReady)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "AI Squad Command",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Real-Time Web Search: Goldy • JARVIS • FRIDAY • ULTRON • VISION",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            item(key = "squad_manager_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // GOLDY (Chief AI Manager) Control Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, GoldAccent.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                            .testTag("goldy_manager_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(GoldAccent.copy(alpha = 0.18f))
                                        .border(1.dp, GoldAccent.copy(alpha = 0.7f), RoundedCornerShape(13.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Goldy — Chief AI Manager", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                    Text(
                                        text = squadState.managerNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    label = "ACTIVE: ${squadState.activeAgent.code}",
                                    accentColor = squadState.activeAgent.accentColor
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onOpenFloatingOverlay,
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("open_floating_gemini_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Floating UI")
                                }
                                OutlinedButton(
                                    onClick = onToggleScreenShare,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("squad_screen_share_button")
                                ) {
                                    Icon(
                                        Icons.Default.PresentToAll,
                                        contentDescription = null,
                                        tint = if (screenShareState.isSharing) EmeraldReady else SkyInfo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (screenShareState.isSharing) "LIVE ${screenShareState.formattedDuration}" else "Share Screen",
                                        color = if (screenShareState.isSharing) EmeraldReady else PureWhite
                                    )
                                }
                            }
                        }
                    }

                    // 1. J.A.R.V.I.S. — Coding, App Builder & Website Builder
                    SquadAgentCard(
                        agent = SquadAgentId.JARVIS,
                        status = squadState.agentStatuses[SquadAgentId.JARVIS],
                        icon = Icons.Default.Code,
                        isSelected = squadState.activeAgent == SquadAgentId.JARVIS,
                        onHeaderClick = { onSelectAgent(SquadAgentId.JARVIS) },
                        testTag = "agent_card_jarvis"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.JARVIS); onOpenSubScreen(SubScreen.AppMaker) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("open_app_maker_card")
                            ) {
                                Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("App Maker", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.JARVIS); onOpenSubScreen(SubScreen.WebsiteMaker) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("open_website_maker_card")
                            ) {
                                Icon(Icons.Default.Web, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Web Maker", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.JARVIS); onOpenSubScreen(SubScreen.LiveCoder) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("open_live_coder_card")
                            ) {
                                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Codex IDE", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.JARVIS); onOpenSubScreen(SubScreen.ApkConverter) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("open_apk_converter_card")
                            ) {
                                Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("→ APK", maxLines = 1)
                            }
                        }
                    }

                    // 2. F.R.I.D.A.Y. — Emails, Chats & Live Screen Share
                    SquadAgentCard(
                        agent = SquadAgentId.FRIDAY,
                        status = squadState.agentStatuses[SquadAgentId.FRIDAY],
                        icon = Icons.Default.Email,
                        isSelected = squadState.activeAgent == SquadAgentId.FRIDAY,
                        onHeaderClick = { onSelectAgent(SquadAgentId.FRIDAY) },
                        testTag = "agent_card_friday"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.FRIDAY); onToggleScreenShare() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("friday_screen_share_button")
                            ) {
                                Icon(Icons.Default.PresentToAll, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (screenShareState.isSharing) "Stop Live" else "Live Screen", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.FRIDAY); onOpenConnectorsTab() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("friday_connectors_button")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Mail & Chat", maxLines = 1)
                            }
                        }
                    }

                    // 3. U.L.T.R.O.N. — 3D Models & Heavy Calculations
                    SquadAgentCard(
                        agent = SquadAgentId.ULTRON,
                        status = squadState.agentStatuses[SquadAgentId.ULTRON],
                        icon = Icons.Default.ViewInAr,
                        isSelected = squadState.activeAgent == SquadAgentId.ULTRON,
                        onHeaderClick = { onSelectAgent(SquadAgentId.ULTRON) },
                        testTag = "agent_card_ultron"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.ULTRON); onOpenSubScreen(SubScreen.Model3DStudio("villa")) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("open_3d_studio_card")
                            ) {
                                Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Blender 3D", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onSelectAgent(SquadAgentId.ULTRON); onOpenSubScreen(SubScreen.CalculatorStudio) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("open_calculator_studio_card")
                            ) {
                                Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Calculations", maxLines = 1)
                            }
                        }
                    }

                    // 4. V.I.S.I.O.N. — Bug Monitor & Health Reporter to Goldy
                    SquadAgentCard(
                        agent = SquadAgentId.VISION,
                        status = squadState.agentStatuses[SquadAgentId.VISION],
                        icon = Icons.Default.BugReport,
                        isSelected = squadState.activeAgent == SquadAgentId.VISION,
                        onHeaderClick = { onSelectAgent(SquadAgentId.VISION); onRunVisionAudit() },
                        testTag = "agent_card_vision"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "${squadState.visionBugCount} BUGS • ${squadState.visionWarningCount} WARN",
                                accentColor = if (squadState.visionBugCount > 0) Color(0xFFFB7185) else EmeraldReady
                            )
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = onRunVisionAudit,
                                colors = ButtonDefaults.buttonColors(containerColor = SquadAgentId.VISION.accentColor, contentColor = PureBlack),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("vision_run_audit_button")
                            ) {
                                Text("Run Audit", maxLines = 1)
                            }
                        }
                        if (squadState.visionReports.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                squadState.visionReports.take(4).forEach { report ->
                                    val sevColor = when (report.severity) {
                                        VisionSeverity.BUG -> Color(0xFFFB7185)
                                        VisionSeverity.WARN -> GoldAccent
                                        VisionSeverity.OK -> EmeraldReady
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = PureBlack.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, sevColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "[${report.severity.label}] ${report.agent.code} → Goldy",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sevColor
                                            )
                                            Text(
                                                text = report.summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PureWhite
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Last audit: ${squadState.lastAuditTimestamp}. Tap Run Audit so Vision scans all 4 systems & reports to Goldy.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Compact custom offline skill action
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_custom_skill_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Custom Offline Skill")
                    }
                }
            }

            if (projects.isNotEmpty()) {
                item(key = "projects_header") {
                    Text(
                        text = "SAVED BUILDS (${projects.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )
                }
                items(projects.take(6), key = { "proj_${it.id}" }) { project ->
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.ProjectViewer(project.id)) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (project.type) {
                                    "WEBSITE" -> Icons.Default.Web
                                    "APK_CONVERTED" -> Icons.Default.Android
                                    else -> Icons.Default.Code
                                },
                                contentDescription = null,
                                tint = when (project.type) {
                                    "WEBSITE" -> SkyInfo
                                    "APK_CONVERTED" -> EmeraldReady
                                    else -> GoldAccent
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(project.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    "${project.type} • ${project.framework} • ${project.engineBadge}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteProject(project.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete build", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item(key = "skills_header") {
                Text(
                    text = "INSTALLED SKILLS (${skills.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }

            items(skills, key = { "skill_${it.id}" }) { skill ->
                SkillRowCard(
                    skill = skill,
                    onToggle = { onToggleSkill(skill.id, it) },
                    onDelete = { onDeleteSkill(skill.id) }
                )
            }

            item(key = "end_pad") { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showCreateDialog) {
        CreateCustomSkillDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc, triggers, instructions ->
                onAddCustomSkill(name, desc, triggers, instructions)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun SquadAgentCard(
    agent: SquadAgentId,
    status: AgentRuntimeStatus?,
    icon: ImageVector,
    isSelected: Boolean,
    onHeaderClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderColor = if (isSelected) agent.accentColor.copy(alpha = 0.85f) else agent.accentColor.copy(alpha = 0.30f)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onHeaderClick)
                    .padding(vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(agent.accentColor.copy(alpha = 0.16f))
                        .border(1.dp, agent.accentColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = agent.displayName,
                        tint = agent.accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = agent.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusPill(
                            label = status?.statusLabel ?: "READY",
                            accentColor = agent.accentColor
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = status?.activeTask ?: agent.specialtySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun SkillRowCard(
    skill: SkillEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (skill.category) {
        "GITHUB" -> SkyInfo
        "CUSTOM" -> EmeraldReady
        else -> GoldAccent
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(skill.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        StatusPill(label = skill.category, accentColor = badgeColor)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = skill.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Switch(
                    checked = skill.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureBlack,
                        checkedTrackColor = GoldAccent
                    )
                )
            }
            if (!skill.isBuiltIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Triggers: ${skill.triggerKeywords}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Remove skill",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCustomSkillDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var triggers by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Skill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Skill Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggers,
                    onValueChange = { triggers = it },
                    label = { Text("Trigger words (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Skill Instructions / Offline Reply") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description, triggers, instructions) },
                enabled = name.isNotBlank() && instructions.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) {
                Text("Save Skill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
