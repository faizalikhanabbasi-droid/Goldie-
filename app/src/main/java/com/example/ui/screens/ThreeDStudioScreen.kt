package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.util.Base64
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.engine.ImageVideoTo3DEngine
import com.example.engine.MediaTo3DSource
import com.example.engine.ThreeDModelGenerator
import com.example.engine.ThreeDModelPreset
import com.example.engine.UltronBlenderWebEngine
import com.example.ui.components.StatusPill
import com.example.ui.components.copyTextToClipboard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val UltronViolet = Color(0xFFA78BFA)

/**
 * Interactive offline U.L.T.R.O.N. 3D Studio:
 *  - Unlimited/scalable polygon subdivision + streaming .OBJ export
 *  - Porsche 911 GT3 RS, Lamborghini Sián, Home Interior, Cafe Interior, exact N-Floor Building
 *  - Real Photo -> 3D and Video -> 3D mesh reconstruction via zero-permission Android Photo Picker
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun ThreeDStudioScreen(
    initialPrompt: String = "",
    onSaveProject: (title: String, prompt: String, htmlContent: String) -> Unit,
    onRunFullscreen: (title: String, htmlContent: String) -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var promptText by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var selectedPreset by remember(initialPrompt) {
        mutableStateOf(
            if (initialPrompt.isNotBlank()) ThreeDModelPreset.detectFromPrompt(initialPrompt)
            else ThreeDModelPreset.PORSCHE_GT3_RS
        )
    }
    var floorCount by remember(initialPrompt) {
        mutableIntStateOf(ThreeDModelGenerator.parseFloorCount(initialPrompt))
    }
    var subdivLevel by remember { mutableIntStateOf(0) }
    var useBlenderWorkstation by remember { mutableStateOf(true) }

    // Media -> 3D reconstruction state
    var mediaSource by remember { mutableStateOf<MediaTo3DSource?>(null) }
    var volumetric360 by remember { mutableStateOf(true) }
    var isProcessingMedia by remember { mutableStateOf(false) }
    var processingMessage by remember { mutableStateOf("Reconstructing 3D mesh…") }
    var showObjExportDialog by remember { mutableStateOf(false) }
    var customGridInput by remember { mutableStateOf("256") }

    fun mapPresetToBlenderId(p: ThreeDModelPreset, q: String): String {
        val l = q.lowercase()
        return when {
            l.contains("villa") || l.contains("mansion") || l.contains("real estate") ||
                l.contains("house") || l.contains("ghar") || l.contains("makan") -> "villa"
            p == ThreeDModelPreset.BUILDING_EXTERIOR || l.contains("tower") || l.contains("floor") -> "tower"
            p == ThreeDModelPreset.HOME_INTERIOR || p == ThreeDModelPreset.CAFE_INTERIOR || l.contains("interior") -> "interior"
            p == ThreeDModelPreset.LAMBORGHINI_SIAN -> "lambo"
            p == ThreeDModelPreset.PORSCHE_GT3_RS -> "porsche"
            else -> "villa"
        }
    }

    var htmlContent by remember(initialPrompt) {
        mutableStateOf(
            UltronBlenderWebEngine.buildBlenderWorkstationHtml(
                initialPreset = mapPresetToBlenderId(
                    if (initialPrompt.isNotBlank()) ThreeDModelPreset.detectFromPrompt(initialPrompt) else ThreeDModelPreset.HOUSE,
                    initialPrompt
                ),
                initialFloors = ThreeDModelGenerator.parseFloorCount(initialPrompt)
            )
        )
    }
    var modelTitle by remember(initialPrompt) {
        mutableStateOf(
            initialPrompt.trim().take(40).ifBlank { "Ultron Blender 5.3" }
        )
    }

    // Recycle decoded bitmaps cleanly when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            mediaSource?.let { src ->
                if (!src.colorBitmap.isRecycled) src.colorBitmap.recycle()
                if (src.depthBitmap !== src.colorBitmap && !src.depthBitmap.isRecycled) {
                    src.depthBitmap.recycle()
                }
            }
        }
    }

    fun rebuildProcedural(
        newPrompt: String = promptText,
        newPreset: ThreeDModelPreset = selectedPreset,
        newFloors: Int = floorCount,
        newSubdiv: Int = subdivLevel
    ) {
        mediaSource = null
        selectedPreset = newPreset
        floorCount = newFloors
        subdivLevel = newSubdiv
        val label = if (newPreset == ThreeDModelPreset.BUILDING_EXTERIOR) {
            "$newFloors-Floor Building"
        } else {
            newPrompt.trim().take(40).ifBlank { newPreset.label }
        }
        modelTitle = label
        htmlContent = if (useBlenderWorkstation) {
            UltronBlenderWebEngine.buildBlenderWorkstationHtml(
                initialPreset = mapPresetToBlenderId(newPreset, newPrompt),
                initialFloors = newFloors
            )
        } else {
            ThreeDModelGenerator.generateViewerHtml(
                prompt = newPrompt.ifBlank { label },
                preset = newPreset,
                floorCount = newFloors,
                subdivisionLevel = newSubdiv
            )
        }
    }

    fun rebuildFromMedia(source: MediaTo3DSource, shell360: Boolean) {
        val previewGrid = when (subdivLevel) {
            0 -> 38
            1 -> 50
            2 -> 62
            else -> 72
        }
        htmlContent = ImageVideoTo3DEngine.buildInteractiveViewerHtml(
            source = source,
            previewGrid = previewGrid,
            volumetric360 = shell360,
            smoothPasses = 1
        )
        modelTitle = source.title
    }

    fun shareFile(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType(mimeType)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            chooserTitle
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            processingMessage = "Ultron: Image se 3D mesh ban raha hai…"
            val src = ImageVideoTo3DEngine.loadPhotoSource(context, uri, maxDim = 512)
            if (src != null) {
                mediaSource?.let { old ->
                    if (!old.colorBitmap.isRecycled) old.colorBitmap.recycle()
                    if (old.depthBitmap !== old.colorBitmap && !old.depthBitmap.isRecycled) old.depthBitmap.recycle()
                }
                mediaSource = src
                withContext(Dispatchers.Default) {
                    rebuildFromMedia(src, volumetric360)
                }
                onShowToast("Image → 3D ready! Rotate, zoom ya Export .OBJ karo")
            } else {
                onShowToast("Image load nahi ho payi — doosri photo try karo")
            }
            isProcessingMedia = false
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingMedia = true
            processingMessage = "Ultron: Video keyframes fuse karke 3D mesh bana raha hai…"
            val src = ImageVideoTo3DEngine.loadVideoSource(context, uri, maxDim = 384)
            if (src != null) {
                mediaSource?.let { old ->
                    if (!old.colorBitmap.isRecycled) old.colorBitmap.recycle()
                    if (old.depthBitmap !== old.colorBitmap && !old.depthBitmap.isRecycled) old.depthBitmap.recycle()
                }
                mediaSource = src
                withContext(Dispatchers.Default) {
                    rebuildFromMedia(src, volumetric360)
                }
                onShowToast("Video → 3D ready (${src.framesSampled} frames fused)!")
            } else {
                onShowToast("Video frames read nahi ho paye — chhota clip try karo")
            }
            isProcessingMedia = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 14.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("threed_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ultron 3D Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Unlimited Poly • Photo/Video → 3D • .OBJ Export",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = "ULTRON 3D", accentColor = UltronViolet)
        }

        // Prompt input + Build button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                placeholder = { Text("Porsche 911 GT3 RS, Sián, 10 floor, cafe…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UltronViolet,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("threed_prompt_input")
            )
            Button(
                onClick = {
                    val detected = ThreeDModelPreset.detectFromPrompt(promptText)
                    val parsedFloors = ThreeDModelGenerator.parseFloorCount(promptText)
                    rebuildProcedural(
                        newPrompt = promptText,
                        newPreset = detected,
                        newFloors = parsedFloors,
                        newSubdiv = subdivLevel
                    )
                    val msg = if (detected == ThreeDModelPreset.BUILDING_EXTERIOR) {
                        "Built $parsedFloors-floor building exterior!"
                    } else {
                        "Built ${detected.label} 3D!"
                    }
                    onShowToast(msg)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = PureBlack
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier.testTag("threed_generate_button")
            ) {
                Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("Build")
            }
        }

        Spacer(Modifier.height(6.dp))

        // Ultron Photo/Video -> 3D + Polygon Subdivision row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("threed_photo_to_3d_button")
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Photo to 3D", modifier = Modifier.size(16.dp), tint = UltronViolet)
                Spacer(Modifier.width(5.dp))
                Text("Photo → 3D")
            }
            OutlinedButton(
                onClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("threed_video_to_3d_button")
            ) {
                Icon(Icons.Default.VideoFile, contentDescription = "Video to 3D", modifier = Modifier.size(16.dp), tint = UltronViolet)
                Spacer(Modifier.width(5.dp))
                Text("Video → 3D")
            }
            if (mediaSource != null) {
                FilterChip(
                    selected = volumetric360,
                    onClick = {
                        volumetric360 = !volumetric360
                        mediaSource?.let { rebuildFromMedia(it, volumetric360) }
                    },
                    label = { Text(if (volumetric360) "360° Shell" else "Relief") }
                )
                OutlinedButton(
                    onClick = { showObjExportDialog = true },
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("threed_unlimited_obj_button")
                ) {
                    Icon(Icons.Default.Layers, contentDescription = "Unlimited Poly OBJ", modifier = Modifier.size(16.dp), tint = GoldAccent)
                    Spacer(Modifier.width(5.dp))
                    Text("HD .OBJ")
                }
            }
            FilterChip(
                selected = useBlenderWorkstation && mediaSource == null,
                onClick = {
                    useBlenderWorkstation = !useBlenderWorkstation
                    rebuildProcedural()
                },
                label = { Text(if (useBlenderWorkstation) "Blender 5.3 GPU" else "Classic Mesh") }
            )
            // Polygon subdivision chips
            listOf(0 to "Poly 1×", 1 to "Poly 4×", 2 to "Poly 16×", 3 to "Poly 64×").forEach { (lvl, lbl) ->
                FilterChip(
                    selected = subdivLevel == lvl,
                    onClick = {
                        subdivLevel = lvl
                        val src = mediaSource
                        if (src != null) {
                            rebuildFromMedia(src, volumetric360)
                        } else {
                            rebuildProcedural(newSubdiv = lvl)
                        }
                    },
                    label = { Text(lbl) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Preset selector row (featured models first)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ThreeDModelPreset.entries.forEach { preset ->
                val chipLabel = if (preset == ThreeDModelPreset.BUILDING_EXTERIOR) {
                    "${floorCount}F Building"
                } else {
                    preset.label
                }
                FilterChip(
                    selected = mediaSource == null && selectedPreset == preset,
                    onClick = {
                        val nextPrompt = if (preset == ThreeDModelPreset.BUILDING_EXTERIOR) {
                            "$floorCount floor building exterior"
                        } else {
                            preset.label
                        }
                        promptText = nextPrompt
                        rebuildProcedural(
                            newPrompt = nextPrompt,
                            newPreset = preset,
                            newFloors = floorCount,
                            newSubdiv = subdivLevel
                        )
                    },
                    label = { Text(chipLabel) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Live 3D Interactive Canvas WebView
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, UltronViolet.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(PureBlack)
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        webViewClient = WebViewClient()
                        setBackgroundColor(android.graphics.Color.BLACK)
                        setOnTouchListener { v, event ->
                            when (event.action) {
                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                            false
                        }
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onClip(base64Webm: String) {
                                    try {
                                        val bytes = Base64.decode(base64Webm, Base64.DEFAULT)
                                        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
                                        val f = File(dir, "Goldy_3D_Clip_${System.currentTimeMillis()}.webm")
                                        f.writeBytes(bytes)
                                        shareFile(f, "video/webm", "Share 3D clip")
                                    } catch (_: Throwable) {
                                    }
                                }

                                @JavascriptInterface
                                fun onExportObj(name: String, objText: String) {
                                    try {
                                        val dir = File(ctx.cacheDir, "models").apply { mkdirs() }
                                        val clean = name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "ultron_3d" }
                                        val f = File(dir, "${clean}_${System.currentTimeMillis()}.obj")
                                        f.writeText(objText)
                                        shareFile(f, "text/plain", "Share 3D .OBJ (Blender / Unity)")
                                    } catch (_: Throwable) {
                                    }
                                }

                                @JavascriptInterface
                                fun onToast(msg: String) {
                                    onShowToast(msg)
                                }
                            },
                            "GoldyBridge"
                        )
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onExportObj(name: String, objText: String) {
                                    try {
                                        val dir = File(ctx.cacheDir, "models").apply { mkdirs() }
                                        val clean = name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "ultron_blender" }
                                        val f = File(dir, "${clean}_${System.currentTimeMillis()}.obj")
                                        f.writeText(objText)
                                        shareFile(f, "text/plain", "Share 3D .OBJ (Blender)")
                                    } catch (_: Throwable) {
                                    }
                                }

                                @JavascriptInterface
                                fun onToast(msg: String) {
                                    onShowToast(msg)
                                }
                            },
                            "GoldyBlender"
                        )
                        loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                        tag = htmlContent
                    }
                },
                update = { webView ->
                    if (webView.tag != htmlContent) {
                        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                        webView.tag = htmlContent
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (isProcessingMedia) {
                Surface(
                    color = PureBlack.copy(alpha = 0.82f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        CircularProgressIndicator(color = UltronViolet)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = processingMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Bottom actions: Save, Fullscreen, Export .OBJ (when media loaded), Copy HTML
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    onSaveProject(modelTitle, promptText.ifBlank { modelTitle }, htmlContent)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = PureBlack
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("threed_save_button")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("Save")
            }
            if (mediaSource != null) {
                OutlinedButton(
                    onClick = { showObjExportDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("threed_share_media_obj_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = GoldAccent)
                    Spacer(Modifier.width(5.dp))
                    Text("Export .OBJ")
                }
            } else {
                OutlinedButton(
                    onClick = { onRunFullscreen(modelTitle, htmlContent) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("threed_fullscreen_button")
                ) {
                    Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Full")
                }
            }
            OutlinedButton(
                onClick = {
                    copyTextToClipboard(context, "Goldy 3D HTML", htmlContent)
                    onShowToast("3D viewer HTML copied!")
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("threed_copy_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy HTML", modifier = Modifier.size(16.dp))
            }
        }
    }

    if (showObjExportDialog) {
        val parsedGrid = customGridInput.toIntOrNull()?.coerceAtLeast(16) ?: 256
        val estTris = (parsedGrid - 1L) * (parsedGrid - 1L) * 2L * (if (volumetric360) 2L else 1L)
        AlertDialog(
            onDismissRequest = { showObjExportDialog = false },
            title = { Text("Streaming High-Poly .OBJ Export") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter any mesh grid size (streamed directly to disk for Blender/Unity):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = customGridInput,
                        onValueChange = { if (it.length <= 4) customGridInput = it.filter(Char::isDigit) },
                        label = { Text("Grid Resolution (e.g. 256, 512, 1024)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf("128", "256", "512", "768").forEach { preset ->
                            FilterChip(
                                selected = customGridInput == preset,
                                onClick = { customGridInput = preset },
                                label = { Text("${preset}×${preset}") }
                            )
                        }
                    }
                    Text(
                        text = "Estimated mesh: ~${"%,d".format(estTris)} triangles (${if (volumetric360) "360° Closed Shell" else "Relief"})",
                        style = MaterialTheme.typography.labelSmall,
                        color = UltronViolet
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val src = mediaSource ?: return@Button
                        showObjExportDialog = false
                        scope.launch {
                            isProcessingMedia = true
                            processingMessage = "Streaming ~${"%,d".format(estTris)} tris to .OBJ…"
                            try {
                                val outFile = ImageVideoTo3DEngine.exportStreamingObjToFile(
                                    context = context,
                                    source = src,
                                    modelName = if (src.isVideo) "ultron_video_3d" else "ultron_photo_3d",
                                    gridSize = parsedGrid,
                                    volumetric360 = volumetric360
                                )
                                shareFile(outFile, "text/plain", "Share High-Poly .OBJ")
                                onShowToast("Exported ${outFile.length() / 1024} KB .OBJ!")
                            } catch (e: Throwable) {
                                onShowToast("Export error: ${e.message ?: "Out of space"}")
                            } finally {
                                isProcessingMedia = false
                            }
                        }
                    }
                ) {
                    Text("Export & Share")
                }
            },
            dismissButton = {
                TextButton(onClick = { showObjExportDialog = false }) { Text("Cancel") }
            }
        )
    }
}
