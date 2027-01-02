package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.ThreeDModelGenerator
import com.example.engine.UltronBlenderWebEngine
import com.example.ui.components.StatusPill
import com.example.ui.theme.PureBlack
import kotlin.math.sqrt

// ============================================================================
// SHARED 3D GEOMETRY DATA STRUCTURES (Used by UltronBlenderEngine & Exporters)
// ============================================================================
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)

    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z

    fun normalize(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len > 0.00001f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
}

data class Face3D(
    val a: Int,
    val b: Int,
    val c: Int,
    val colorOverride: Color? = null
)

data class Model3DMesh(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val vertices: List<Vec3>,
    val faces: List<Face3D>,
    val baseColor: Color,
    val accentColor: Color
) {
    fun toObjFormat(): String {
        val sb = StringBuilder()
        sb.appendLine("# Wavefront OBJ exported from Ultron Blender Workstation")
        sb.appendLine("# Model: $title ($category)")
        sb.appendLine("o ${title.replace(" ", "_")}")
        for (v in vertices) {
            sb.appendLine("v ${"%.4f".format(v.x / 50f)} ${"%.4f".format(-v.z / 50f)} ${"%.4f".format(v.y / 50f)}")
        }
        for (f in faces) {
            sb.appendLine("f ${f.a + 1} ${f.b + 1} ${f.c + 1}")
        }
        return sb.toString()
    }
}

enum class RenderStyle(val label: String) {
    METALLIC("Metallic Solid"),
    CYBER_HOLOGRAM("Cyber Neon"),
    CARBON_GOLD("Gold / Carbon"),
    STARFIELD("Vertices Cloud")
}

private val BlenderAccentOrange = Color(0xFFFF9500)

private fun resolveBlenderPreset(raw: String): String {
    val l = raw.lowercase()
    return when {
        l.contains("tower") || l.contains("skyscraper") || l.contains("floor") ||
            l.contains("manzil") || l.contains("building") || l.contains("office") -> "tower"
        l.contains("interior") || l.contains("apartment") || l.contains("living") ||
            l.contains("room") || l.contains("sofa") || l.contains("penthouse") -> "interior"
        l.contains("lambo") || l.contains("sian") -> "lambo"
        l.contains("porsche") || l.contains("gt3") || l.contains("car") -> "porsche"
        else -> "villa"
    }
}

// ============================================================================
// TRUE HARDWARE WEBGL BLENDER 5.3 WORKSTATION SCREEN
// ============================================================================
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun Model3DStudioScreen(
    initialModelId: String = "villa",
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    onShareObj: (modelName: String, objContent: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val initPreset = remember(initialModelId) { resolveBlenderPreset(initialModelId) }
    val initFloors = remember(initialModelId) { ThreeDModelGenerator.parseFloorCount(initialModelId).coerceIn(4, 30) }

    var currentPreset by remember(initPreset) { mutableStateOf(initPreset) }
    var promptInput by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val blenderHtml = remember(initPreset, initFloors) {
        UltronBlenderWebEngine.buildBlenderWorkstationHtml(
            initialPreset = initPreset,
            initialFloors = initFloors
        )
    }

    val quickPresets = listOf(
        Triple("villa", "Luxury Villa", Icons.Default.Home),
        Triple("tower", "Skyscraper", Icons.Default.Apartment),
        Triple("interior", "Interior", Icons.Default.Weekend),
        Triple("porsche", "Porsche GT3", Icons.Default.DirectionsCar),
        Triple("lambo", "Lambo Sian", Icons.Default.DirectionsCar)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // COMPACT TOP WORKSTATION HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("model3d_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ultron Blender 5.3",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "WebGL GPU • Real Estate • Sculpt • Outliner",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { webViewRef?.evaluateJavascript("cycleCameraSnap()", null) },
                modifier = Modifier.testTag("reset_3d_camera_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Snap Camera", tint = BlenderAccentOrange)
            }
            IconButton(
                onClick = { webViewRef?.evaluateJavascript("window.ultronExportObj && window.ultronExportObj()", null) },
                modifier = Modifier.testTag("export_3d_obj_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = "Export .OBJ", tint = BlenderAccentOrange)
            }
            StatusPill(label = "WEBGL GPU", accentColor = BlenderAccentOrange)
        }

        // ARCHITECTURAL AI PROMPT SYNTHESIZER BAR
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                placeholder = { Text("12 floor glass tower, villa, interior, porsche…", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BlenderAccentOrange),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_3d_prompt_input")
            )
            Button(
                onClick = {
                    val p = resolveBlenderPreset(promptInput.ifBlank { currentPreset })
                    val floors = ThreeDModelGenerator.parseFloorCount(promptInput).coerceIn(4, 30)
                    currentPreset = p
                    webViewRef?.evaluateJavascript("window.ultronLoadPreset('$p', $floors)", null)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BlenderAccentOrange, contentColor = PureBlack),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("generate_3d_model_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Build", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // QUICK MODEL CHIPS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickPresets.forEach { (id, label, icon) ->
                FilterChip(
                    selected = currentPreset == id,
                    onClick = {
                        currentPreset = id
                        webViewRef?.evaluateJavascript("window.ultronLoadPreset('$id', 10)", null)
                    },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BlenderAccentOrange,
                        selectedLabelColor = PureBlack,
                        selectedLeadingIconColor = PureBlack
                    ),
                    modifier = Modifier.testTag("select_model_$id")
                )
            }
        }

        // FULL-HEIGHT HARDWARE WEBGL BLENDER WORKSTATION VIEWPORT
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .border(1.5.dp, BlenderAccentOrange.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .background(Color(0xFF16181E))
                .testTag("3d_viewport_canvas")
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        webViewClient = WebViewClient()
                        setBackgroundColor(android.graphics.Color.parseColor("#16181E"))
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
                                fun onExportObj(name: String, objText: String) {
                                    onShareObj(name, objText)
                                }

                                @JavascriptInterface
                                fun onToast(msg: String) {
                                    onShowToast(msg)
                                }
                            },
                            "GoldyBlender"
                        )
                        loadDataWithBaseURL(null, blenderHtml, "text/html", "UTF-8", null)
                        tag = blenderHtml
                        webViewRef = this
                    }
                },
                update = { wv ->
                    webViewRef = wv
                    if (wv.tag != blenderHtml) {
                        wv.loadDataWithBaseURL(null, blenderHtml, "text/html", "UTF-8", null)
                        wv.tag = blenderHtml
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
