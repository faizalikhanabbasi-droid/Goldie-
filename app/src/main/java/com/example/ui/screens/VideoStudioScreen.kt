package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.VideoStudioEngine
import kotlinx.coroutines.launch

/**
 * Video Studio: pick a video, trim the range, change speed, mute, apply cinematic
 * color grades, export with real Media3 codecs, and ask Gemini for edit inspiration
 * from a real extracted frame.
 */
@Composable
fun VideoStudioScreen(
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    onAnalyzeVideo: (Uri, (Result<String>) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var uri by remember { mutableStateOf<Uri?>(null) }
    var meta by remember { mutableStateOf<VideoStudioEngine.VideoMeta?>(null) }
    var durationMs by remember { mutableStateOf(0L) }
    var startMs by remember { mutableStateOf(0f) }
    var endMs by remember { mutableStateOf(0f) }
    var speed by remember { mutableStateOf(1f) }
    var grade by remember { mutableStateOf(VideoStudioEngine.Grade.ORIGINAL) }
    var mute by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf<Int?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { u: Uri? ->
        if (u != null) {
            uri = u
            meta = VideoStudioEngine.meta(context, u)
            durationMs = meta?.durationMs ?: 0L
            startMs = 0f
            endMs = ((durationMs / 1000.0).toFloat()).coerceAtLeast(0f)
        }
    }

    val pick = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }

    val onAnalyze = {
        val u = uri
        if (u != null) {
            onAnalyzeVideo(u) { result ->
                result.fold(
                    { txt -> onShowToast("Gemini edit plan: " + txt.take(220)) },
                    { err -> onShowToast("Frame analysis failed: ${err.message}") }
                )
            }
        }
    }

    val onExport = {
        val u = uri
        if (u != null) {
            scope.launch {
                val res = VideoStudioEngine.editVideo(
                    context = context,
                    uri = u,
                    options = VideoStudioEngine.EditOptions(
                        startMs = (startMs * 1000).toLong(),
                        endMs = (endMs * 1000).toLong(),
                        speed = speed,
                        mute = mute,
                        grade = grade
                    ),
                    onProgress = { progress -> exportProgress = progress }
                )
                res.fold(
                    { file ->
                        onShowToast("Video exported: ${file.name}")
                        VideoStudioEngine.saveToGallery(context, file).fold(
                            { path -> onShowToast("Saved to $path") },
                            { err -> onShowToast("Gallery save failed: ${err.message}") }
                        )
                        val share = Intent.createChooser(
                            VideoStudioEngine.shareIntent(context, file, "video/mp4"),
                            "Share edited video"
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(share)
                    },
                    { err -> onShowToast("Export failed: ${err.message}") }
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← Back")
            }
            Spacer(Modifier.fillMaxWidth().height(4.dp))
            Text("Video Studio")
            Spacer(Modifier.fillMaxWidth().height(4.dp))
            Text("Real edit • trim • speed • grade")
        }

        Spacer(Modifier.height(12.dp))

        if (uri == null) {
            Button(onClick = pick, modifier = Modifier.fillMaxWidth()) {
                Text("Pick video from gallery / files")
            }
            Spacer(Modifier.height(8.dp))
            Text("Pick a video, choose trim range + speed + cinematic grade, then export.")
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(uri)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(12.dp))
            Text("Trim range (seconds)")
            val durSec = ((durationMs / 1000.0).toFloat()).coerceAtLeast(1f)
            Slider(
                value = startMs,
                onValueChange = { startMs = it },
                valueRange = 0f..durSec,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text("End")
            Slider(
                value = endMs,
                onValueChange = { endMs = it },
                valueRange = startMs..durSec,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text("Speed")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                    FilterChip(selected = speed == s, onClick = { speed = s }, label = { Text("${s}x") })
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Color grade")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoStudioEngine.Grade.entries.forEach { g ->
                    FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text(g.label) })
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = mute, onClick = { mute = !mute }, label = { Text("Muted" + if (mute) " ✓" else "") })
            }

            Spacer(Modifier.height(16.dp))
            Button(onClick = onAnalyze, modifier = Modifier.fillMaxWidth()) {
                Text("✨ Analyze frame with Gemini")
            }
            val prog = exportProgress
            val exporting = prog != null && prog!! < 100
            Button(
                onClick = onExport,
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (exporting) "Exporting… ${prog}%" else "Export Edited Video")
            }
            prog?.let { p ->
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = p / 100f)
            }
        }
    }
}
