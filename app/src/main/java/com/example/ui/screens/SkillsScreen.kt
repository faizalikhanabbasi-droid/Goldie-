package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ViewInAr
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
                        StatusPill(label = "GOLDY STUDIO", accentColor = GoldAccent)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Skills & Builders",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "App Maker • Website Maker • GitHub Skills",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            item(key = "studio_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 3D Model Studio Banner Card (100% Offline Interactive 3D + .OBJ Export)
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.ThreeDStudio()) },
                        shape = RoundedCornerShape(18.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                            .testTag("open_3d_studio_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(GoldAccent.copy(alpha = 0.14f))
                                    .border(1.dp, GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.ViewInAr,
                                    contentDescription = "3D Model Studio",
                                    tint = GoldAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "3D Model Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Car, robot, planet, sword • Rotate & export .OBJ offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Skydive Live IDE Banner Card (Voice + real-time streaming code editor + preview)
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.LiveCoder) },
                        shape = RoundedCornerShape(18.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                            .testTag("open_live_coder_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(GoldAccent.copy(alpha = 0.16f))
                                    .border(1.dp, GoldAccent.copy(alpha = 0.6f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Code,
                                    contentDescription = "Skydive Live IDE",
                                    tint = GoldAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Skydive Live IDE",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Speak a prompt • Watch live streaming code & preview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Adaptive Autonomous AI Agent Banner Card
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.AdaptiveAgentStudio) },
                        shape = RoundedCornerShape(18.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SkyInfo.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            .testTag("open_adaptive_agent_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(SkyInfo.copy(alpha = 0.16f))
                                    .border(1.dp, SkyInfo.copy(alpha = 0.5f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Psychology,
                                    contentDescription = "Adaptive AI Agent",
                                    tint = SkyInfo,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Adaptive AI Agent",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Autonomous planner • Learns & adapts from feedback",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Phone-Use Agent Banner Card (Observe -> Plan -> Act -> Verify)
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.PhoneUseAgent) },
                        shape = RoundedCornerShape(18.dp),
                        color = PureBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EmeraldReady.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            .testTag("open_phone_use_agent_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(EmeraldReady.copy(alpha = 0.16f))
                                    .border(1.dp, EmeraldReady.copy(alpha = 0.5f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.TouchApp,
                                    contentDescription = "Phone-Use Agent",
                                    tint = EmeraldReady,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Phone-Use Agent",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = "Observe • Plan • Act • Verify with safety guardrails",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FeaturedStudioCard(
                            title = "App Maker",
                            subtitle = "Kotlin, Flutter & RN",
                            icon = Icons.Default.PhoneAndroid,
                            accent = GoldAccent,
                            onClick = { onOpenSubScreen(SubScreen.AppMaker) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_app_maker_card")
                        )
                        FeaturedStudioCard(
                            title = "Website Maker",
                            subtitle = "HTML + Live Preview",
                            icon = Icons.Default.Web,
                            accent = SkyInfo,
                            onClick = { onOpenSubScreen(SubScreen.WebsiteMaker) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_website_maker_card")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FeaturedStudioCard(
                            title = "AI Coding Studio",
                            subtitle = "Write, Fix & Debug",
                            icon = Icons.Default.Code,
                            accent = EmeraldReady,
                            onClick = { onOpenSubScreen(SubScreen.CodingAssistant) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_coding_studio_card")
                        )
                        FeaturedStudioCard(
                            title = "Code → APK",
                            subtitle = "Run & Export APK",
                            icon = Icons.Default.Android,
                            accent = GoldAccent,
                            onClick = { onOpenSubScreen(SubScreen.ApkConverter) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_apk_converter_card")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FeaturedStudioCard(
                            title = "Math & Calculator",
                            subtitle = "Step-by-Step Solver",
                            icon = Icons.Default.Calculate,
                            accent = GoldAccent,
                            onClick = { onOpenSubScreen(SubScreen.CalculatorStudio) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_calculator_studio_card")
                        )
                        FeaturedStudioCard(
                            title = "Deep Research",
                            subtitle = "Intelligence Dossiers",
                            icon = Icons.Default.Search,
                            accent = SkyInfo,
                            onClick = { onOpenSubScreen(SubScreen.DeepResearchStudio) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_deep_research_card")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FeaturedStudioCard(
                            title = "AI Image Creator",
                            subtitle = "Gemini Nano HD Art",
                            icon = Icons.Default.Image,
                            accent = EmeraldReady,
                            onClick = { onOpenSubScreen(SubScreen.ImageCreatorStudio) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_image_creator_card")
                        )
                        FeaturedStudioCard(
                            title = "AI Automation",
                            subtitle = "Fixed Rule Agent",
                            icon = Icons.Default.Bolt,
                            accent = GoldAccent,
                            onClick = { onOpenSubScreen(SubScreen.AutomationStudio) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_automation_studio_card")
                        )
                    }

                    // GitHub Skills Importer Banner Card
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.GitHubSkills) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .testTag("open_github_skills_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(PureBlack)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Add Skill from GitHub",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Search repos or paste URL to save offline skills",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(label = "IMPORT", accentColor = GoldAccent)
                        }
                    }

                    // APK Converter Card
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.ApkConverter) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EmeraldReady.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .testTag("open_apk_converter_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(PureBlack)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Android,
                                    contentDescription = null,
                                    tint = EmeraldReady,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Code / HTML / ZIP → APK",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Convert HTML code or ZIP files into runnable apps & APK projects",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(label = "NEW", accentColor = EmeraldReady)
                        }
                    }

                    // Safe Artistic AI Style Remix Card
                    Surface(
                        onClick = { onOpenSubScreen(SubScreen.StyleRemix) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .testTag("open_style_remix_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(PureBlack)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Style Remix Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Artistic photo styles (Noir, Anime, Cyberpunk) • No deepfake",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(label = "ART", accentColor = GoldAccent)
                        }
                    }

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
private fun FeaturedStudioCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
