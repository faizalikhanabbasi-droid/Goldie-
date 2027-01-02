package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import com.example.data.AsyncResultState
import com.example.data.CalculationResult
import com.example.data.DeepResearchResult
import com.example.data.ImageCreationResult
import com.example.engine.CreativeAspectRatio
import com.example.engine.CreativeDirectorEngine
import com.example.engine.CreativeEnginePreset
import com.example.engine.MotionCameraMove
import com.example.engine.VideoStudioEngine
import kotlinx.coroutines.launch
import com.example.ui.components.StatusPill
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo
import java.io.OutputStream

// ============================================================================
// 1. CALCULATOR & STEP-BY-STEP MATH SOLVER STUDIO
// ============================================================================
@Composable
fun CalculatorStudioScreen(
    state: AsyncResultState<CalculationResult>,
    isOfflineMode: Boolean,
    onCalculate: (expression: String) -> Unit,
    onResetState: () -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var expression by remember { mutableStateOf("") }
    val presets = listOf(
        "25% of 8500",
        "EMI for 500000 at 8.5% for 5 years",
        "Solve 3x + 15 = 45",
        "120 km/h to mph",
        "Area of circle radius 14 cm",
        "Compound interest on 100000 at 7% for 3 yrs"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        TopStudioBar(
            title = "Math & Calculator",
            badge = if (isOfflineMode) "Offline Math" else "AI Solver",
            onBack = onBack
        )

        OutlinedTextField(
            value = expression,
            onValueChange = { expression = it },
            label = { Text("Enter any calculation, formula, or math problem") },
            placeholder = { Text("e.g., 25% of 8500 or EMI calculation") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldAccent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calculator_input")
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = expression == preset,
                    onClick = {
                        expression = preset
                        onCalculate(preset)
                    },
                    label = { Text(preset, fontSize = 12.sp) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Button(
            onClick = {
                if (expression.isNotBlank()) onCalculate(expression)
                else onShowToast("Please enter an expression or problem.")
            },
            enabled = state !is AsyncResultState.Loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calculator_solve_button")
        ) {
            if (state is AsyncResultState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureBlack, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Solving with Precision…")
            } else {
                Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Solve Calculation")
            }
        }

        Spacer(Modifier.height(12.dp))

        when (state) {
            is AsyncResultState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
                val res = state.data
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, GoldAccent, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(label = res.category, accentColor = GoldAccent)
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = {
                                        copyTextToClipboard(context, "Answer", res.answer)
                                        onShowToast("Answer copied!")
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Answer", tint = PureWhite)
                                    }
                                    IconButton(onClick = {
                                        val fullText = "${res.expression}\nAnswer: ${res.answer}\n\nSteps:\n" +
                                            res.steps.joinToString("\n") { "- $it" }
                                        sharePlainText(context, "Math Solution", fullText)
                                    }) {
                                        Icon(Icons.Default.Share, contentDescription = "Share", tint = PureWhite)
                                    }
                                }
                                Text("Final Answer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = res.answer,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldAccent,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                                if (res.formulaOrExplanation.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = res.formulaOrExplanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Step-by-Step Breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }

                    items(res.steps) { step ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(label = "•", accentColor = EmeraldReady)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }
            is AsyncResultState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = GoldAccent)
                        Spacer(Modifier.height(12.dp))
                        Text("Calculating and verifying formulas…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            AsyncResultState.Idle -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "Type any math problem, EMI, percentage, conversion, or equation above.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. DEEP RESEARCH & DOSSIER INTELLIGENCE STUDIO
// ============================================================================
@Composable
fun DeepResearchStudioScreen(
    state: AsyncResultState<DeepResearchResult>,
    isOfflineMode: Boolean,
    onResearch: (topic: String) -> Unit,
    onResetState: () -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var topic by remember { mutableStateOf("") }
    val topicPresets = listOf(
        "Autonomous AI Agents Evolution",
        "Quantum Computing Roadmap",
        "Electric Vehicle Battery Chemistry",
        "Semiconductor Fabrication 2nm",
        "Global Financial Market Shifts"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        TopStudioBar(
            title = "Deep Research",
            badge = if (isOfflineMode) "Offline Dossier" else "Gemini Deep Research",
            onBack = onBack
        )

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Topic, Company, Technology, or Market to investigate") },
            placeholder = { Text("e.g., Future of On-Device AI in 2027") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SkyInfo),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("deep_research_input")
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            topicPresets.forEach { preset ->
                FilterChip(
                    selected = topic == preset,
                    onClick = {
                        topic = preset
                        onResearch(preset)
                    },
                    label = { Text(preset, fontSize = 12.sp) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Button(
            onClick = {
                if (topic.isNotBlank()) onResearch(topic)
                else onShowToast("Please enter a topic to research.")
            },
            enabled = state !is AsyncResultState.Loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("deep_research_run_button")
        ) {
            if (state is AsyncResultState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureBlack, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Synthesizing Deep Research Dossier…")
            } else {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Conduct Deep Research")
            }
        }

        Spacer(Modifier.height(12.dp))

        when (state) {
            is AsyncResultState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
                val dossier = state.data
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SkyInfo, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(label = "EXECUTIVE SUMMARY", accentColor = SkyInfo)
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = {
                                        val fullReport = """
                                            DEEP RESEARCH DOSSIER: ${dossier.query}
                                            
                                            EXECUTIVE SUMMARY:
                                            ${dossier.executiveSummary}
                                            
                                            KEY FINDINGS:
                                            ${dossier.keyFindings.joinToString("\n") { "- $it" }}
                                            
                                            DETAILED ANALYSIS:
                                            ${dossier.detailedAnalysis}
                                            
                                            SOURCES:
                                            ${dossier.sources.joinToString("\n") { "- $it" }}
                                        """.trimIndent()
                                        copyTextToClipboard(context, "Research Dossier", fullReport)
                                        onShowToast("Complete dossier copied!")
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Report", tint = PureWhite)
                                    }
                                    IconButton(onClick = {
                                        sharePlainText(context, "Research: ${dossier.query}", dossier.executiveSummary)
                                    }) {
                                        Icon(Icons.Default.Share, contentDescription = "Share", tint = PureWhite)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = dossier.executiveSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Core Key Findings",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldAccent
                        )
                    }

                    items(dossier.keyFindings) { finding ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = finding,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "In-Depth Structural Analysis",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PureBlack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = dossier.detailedAnalysis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp),
                                lineHeight = 22.sp
                            )
                        }
                    }

                    item {
                        Text("Authoritative Intelligence Sources", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        dossier.sources.forEach { src ->
                            Text("• $src", style = MaterialTheme.typography.bodySmall, color = SkyInfo)
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
            is AsyncResultState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = SkyInfo)
                        Spacer(Modifier.height(14.dp))
                        Text("Gathering multi-source intelligence & web data…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            AsyncResultState.Idle -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "Enter any topic, technology, company, or concept to generate a comprehensive dossier.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

// ============================================================================
// 3. GOLDY CREATIVE STUDIO (Leonardo.Ai + Krea + Adobe Firefly Photo & Video)
// ============================================================================
@Composable
fun ImageCreatorStudioScreen(
    initialPrompt: String = "",
    state: AsyncResultState<ImageCreationResult>,
    onGenerateImage: (prompt: String) -> Unit,
    onGenerateDirectedImage: ((rawPrompt: String, enhancedPrompt: String, width: Int, height: Int, seed: Int?, referenceBitmap: Bitmap?) -> Unit)? = null,
    onResetState: () -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prompt by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var engineStyle by remember { mutableStateOf(CreativeEnginePreset.LEONARDO_PHOENIX) }
    var aspectRatio by remember { mutableStateOf(CreativeAspectRatio.SQUARE) }
    var lightingMood by remember { mutableStateOf("Golden Hour Volumetric") }
    var cameraLens by remember { mutableStateOf("35mm Prime") }
    var smartDirectorEnabled by remember { mutableStateOf(true) }
    var showDirectorThinking by remember { mutableStateOf(false) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var motionMove by remember { mutableStateOf(MotionCameraMove.PUSH_IN) }
    var videoExportProgress by remember { mutableStateOf<Int?>(null) }

    val blueprint = remember(prompt, engineStyle, aspectRatio, cameraLens, lightingMood) {
        CreativeDirectorEngine.buildCreativeBlueprint(
            rawPrompt = prompt.ifBlank { "Futuristic luxury supercar in neon rain" },
            style = engineStyle,
            aspect = aspectRatio,
            cameraLens = cameraLens,
            lightingMood = lightingMood,
            customNegative = ""
        )
    }

    fun triggerGeneration(targetRaw: String = prompt) {
        val clean = targetRaw.trim()
        if (clean.isEmpty()) {
            onShowToast("Please enter a prompt to create a photo or video.")
            return
        }
        val activeBlueprint = CreativeDirectorEngine.buildCreativeBlueprint(
            rawPrompt = clean,
            style = engineStyle,
            aspect = aspectRatio,
            cameraLens = cameraLens,
            lightingMood = lightingMood,
            customNegative = ""
        )
        val promptToSend = if (smartDirectorEnabled) activeBlueprint.enhancedPrompt else clean
        if (onGenerateDirectedImage != null) {
            onGenerateDirectedImage(clean, promptToSend, aspectRatio.width, aspectRatio.height, null, referenceBitmap)
        } else {
            onGenerateImage(promptToSend)
        }
    }

    val refPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            @Suppress("DEPRECATION")
            val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
                    d.isMutableRequired = true
                }
            } else {
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            referenceBitmap = bmp
            onShowToast("Krea Reference Photo attached — ready to remix or animate!")
        }.onFailure {
            onShowToast("Could not load reference photo.")
        }
    }

    LaunchedEffect(initialPrompt) {
        if (initialPrompt.isNotBlank() && state is AsyncResultState.Idle) {
            triggerGeneration(initialPrompt)
        }
    }

    val promptPresets = listOf(
        "Luxury modern real estate villa with infinity pool sunset",
        "Porsche 911 GT3 RS drifting in neon rain",
        "Editorial studio portrait fashion cyber gold lighting",
        "Cozy artisan cafe rain outside glowing amber interior",
        "Anime hero samurai under Ghibli clouds"
    )
    val lightingOptions = listOf("Golden Hour Volumetric", "Neon Cyberpunk", "Adobe Studio Softbox", "Moody Rim Noir")
    val lensOptions = listOf("35mm Prime", "85mm f/1.4 Portrait", "70mm Anamorphic", "Drone Aerial")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TopStudioBar(
            title = "Goldy Creative Studio",
            badge = "LEO • KREA • FIREFLY",
            onBack = onBack
        )

        // Engine Style Mindset Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CreativeEnginePreset.entries.forEach { preset ->
                FilterChip(
                    selected = engineStyle == preset,
                    onClick = { engineStyle = preset },
                    label = { Text(preset.displayName, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldAccent,
                        selectedLabelColor = PureBlack
                    )
                )
            }
        }

        // Aspect Ratios + Lighting + Lens
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CreativeAspectRatio.entries.forEach { ratio ->
                FilterChip(
                    selected = aspectRatio == ratio,
                    onClick = { aspectRatio = ratio },
                    label = { Text(ratio.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldReady,
                        selectedLabelColor = PureBlack
                    )
                )
            }
            lightingOptions.forEach { l ->
                FilterChip(
                    selected = lightingMood == l,
                    onClick = { lightingMood = l },
                    label = { Text(l, fontSize = 11.sp) }
                )
            }
            lensOptions.forEach { lens ->
                FilterChip(
                    selected = cameraLens == lens,
                    onClick = { cameraLens = lens },
                    label = { Text(lens, fontSize = 11.sp) }
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe Photo or Motion Video (Hinglish / English)") },
            placeholder = { Text("e.g., Luxury villa sunset pool ya Porsche cyber neon") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = EmeraldReady),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("image_creator_input")
        )

        // Prompt Presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            promptPresets.forEach { preset ->
                FilterChip(
                    selected = prompt == preset,
                    onClick = {
                        prompt = preset
                        triggerGeneration(preset)
                    },
                    label = { Text(preset, fontSize = 11.sp) }
                )
            }
        }

        // Creative Director Think-First + Krea Reference Photo Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Prompt Director (${engineStyle.badge})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { showDirectorThinking = !showDirectorThinking },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (showDirectorThinking) "Hide Brain" else "See Brain", fontSize = 11.sp)
                        }
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = smartDirectorEnabled,
                            onCheckedChange = { smartDirectorEnabled = it }
                        )
                    }
                }

                AnimatedVisibility(visible = showDirectorThinking) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        blueprint.thinkingNotes.forEach { note ->
                            Text("• $note", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "Directed Prompt: ${blueprint.enhancedPrompt}",
                            fontSize = 11.sp,
                            color = EmeraldReady
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            refPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (referenceBitmap != null) "Ref Photo Attached" else "Krea Ref Photo (I2I)", fontSize = 11.sp)
                    }
                    if (referenceBitmap != null) {
                        OutlinedButton(
                            onClick = { referenceBitmap = null },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Clear Ref", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Primary Generate Button
        Button(
            onClick = { triggerGeneration(prompt) },
            enabled = state !is AsyncResultState.Loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("image_creator_generate_button")
        ) {
            if (state is AsyncResultState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureBlack, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Directing ${engineStyle.displayName} Artwork…")
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (referenceBitmap != null) "Remix Photo (${engineStyle.badge})" else "Generate Pro Artwork (${aspectRatio.label})")
            }
        }

        // Result Preview + 1-Tap AI Motion Video (.MP4) Director
        when (state) {
            is AsyncResultState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            is AsyncResultState.Success -> {
                val item = state.data
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldReady, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Image(
                            bitmap = item.bitmap.asImageBitmap(),
                            contentDescription = item.prompt,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(310.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${engineStyle.displayName} • ${aspectRatio.label} • ${item.prompt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            saveBitmapToGallery(context, item.bitmap, "Goldy_Studio_${System.currentTimeMillis()}")
                                .onSuccess { onShowToast("Saved artwork to Gallery!") }
                                .onFailure { onShowToast("Save failed: ${it.localizedMessage}") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Photo")
                    }
                    OutlinedButton(
                        onClick = { triggerGeneration(item.prompt) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Re-create")
                    }
                }

                // Motion Video (.MP4) Export Section
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "AI Motion Video Director (.MP4)",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldAccent
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MotionCameraMove.entries.forEach { mv ->
                                FilterChip(
                                    selected = motionMove == mv,
                                    onClick = { motionMove = mv },
                                    label = { Text(mv.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        if (videoExportProgress != null) {
                            LinearProgressIndicator(
                                progress = { (videoExportProgress ?: 0) / 100f },
                                color = GoldAccent,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    videoExportProgress = 5
                                    val res = CreativeDirectorEngine.synthesizeMotionVideo(
                                        context = context,
                                        keyframe = item.bitmap,
                                        title = item.prompt,
                                        cameraMove = motionMove,
                                        durationSec = 4,
                                        onProgress = { videoExportProgress = it }
                                    )
                                    videoExportProgress = null
                                    res.fold(
                                        onSuccess = { mp4 ->
                                            VideoStudioEngine.saveToGallery(context, mp4)
                                                .onSuccess { onShowToast("Saved 4s AI Motion Video to Gallery!") }
                                            val shareIntent = Intent.createChooser(
                                                VideoStudioEngine.shareIntent(context, mp4, "video/mp4"),
                                                "Share Goldy AI Motion Video"
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(shareIntent)
                                        },
                                        onFailure = { err ->
                                            onShowToast("Motion video failed: ${err.localizedMessage}")
                                        }
                                    )
                                }
                            },
                            enabled = videoExportProgress == null,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = PureBlack),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Render & Share AI Motion Video (.MP4)")
                        }
                    }
                }
            }
            is AsyncResultState.Loading -> {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = EmeraldReady, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(14.dp))
                        Text("Synthesizing ${engineStyle.displayName} frame…", color = PureWhite, fontWeight = FontWeight.SemiBold)
                        Text("Applying optics, lighting & composition • ${aspectRatio.label}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
            AsyncResultState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = EmeraldReady, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Select Leonardo, Krea, or Firefly style — type a prompt or attach a reference photo.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String): Result<Uri> {
    return runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$title.png")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Goldy")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Failed to create MediaStore entry")

        resolver.openOutputStream(uri)?.use { stream: OutputStream ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw IllegalStateException("Failed to compress bitmap")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    }
}

@Composable
private fun TopStudioBar(title: String, badge: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("power_studio_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        StatusPill(label = badge, accentColor = GoldAccent)
    }
}
