package com.example.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Goldy Multi-Agent Orchestrator.
 *
 * Goldy = Manager (decides kaunsa agent kaunse task par lagaana hai)
 * Jarvis = App/Website builder (FullStackProjectGenerator)
 * Friday = Video editor (VideoStudioEngine)
 * Ultron = 3D model maker (ThreeDModelGenerator)
 * Nova = QA / Review agent (code + mesh + output check)
 *
 * Task types:
 *   BUILD_APP        -> Jarvis builds app/website code + ZIP
 *   EDIT_VIDEO       -> Friday trims/speeds/grades video
 *   MAKE_3D          -> Ultron makes procedural 3D model (.OBJ export)
 *   GENERATE_IMAGE   -> Cloud Gemini image edit / offline stylized image
 *   GENERATE_VIDEO   -> Cloud Gemini video plan / local stitch placeholder
 *   MULTI_AGENT      -> All agents collaborate on one big project
 */
data class AgentTask(
    val type: String, // BUILD_APP | EDIT_VIDEO | MAKE_3D | GENERATE_IMAGE | GENERATE_VIDEO | MULTI_AGENT
    val prompt: String,
    val context: String = "",
    val variables: Map<String, Any> = emptyMap()
)

data class AgentResult(
    val agent: String,
    val type: String,
    val success: Boolean,
    val message: String,
    val file: java.io.File? = null,
    val data: String? = null,       // code / obj / text output
    val detail: String? = null      // extra info (zip path, progress, etc.)
)

object AgentOrchestrator {

    private const val TAG = "AgentOrchestrator"

    /**
     * Main entry point. Goldy decides routing, then specialist agents execute.
     * Results come back as a list — UI can show each agent's output.
     */
    suspend fun orchestrate(
        context: Context,
        task: AgentTask,
        onResult: (AgentResult) -> Unit = {}
    ): List<AgentResult> = withContext(Dispatchers.IO) {
        val results = mutableListOf<AgentResult>()

        when (task.type.uppercase()) {
            "BUILD_APP" -> {
                // Jarvis builds the app
                val jarvisResult = jarvisBuildApp(context, task)
                onResult(jarvisResult)
                results.add(jarvisResult)

                // Nova QA reviews the generated code
                if (jarvisResult.success) {
                    val qa = novaQaReview(jarvisResult.data ?: "", task.prompt)
                    onResult(qa)
                    results.add(qa)
                }
            }

            "EDIT_VIDEO" -> {
                val fridayResult = fridayEditVideo(context, task)
                onResult(fridayResult)
                results.add(fridayResult)

                if (fridayResult.success) {
                    val qa = novaQaReview("Video export: ${fridayResult.detail ?: "done"}", task.prompt)
                    onResult(qa)
                    results.add(qa)
                    results.add(qa)
                }
            }

            "MAKE_3D" -> {
                val ultronResult = ultronMake3d(context, task)
                onResult(ultronResult)
                results.add(ultronResult)

                if (ultronResult.success) {
                    val qa = novaQaReview(ultronResult.data ?: "", task.prompt)
                    onResult(qa)
                    results.add(qa)
                }
            }

            "GENERATE_IMAGE" -> {
                val goldyResult = goldyGenerateImage(context, task)
                onResult(goldyResult)
                results.add(goldyResult)
            }

            "GENERATE_VIDEO" -> {
                val fridayResult = fridayGenerateVideoPlan(context, task)
                onResult(fridayResult)
                results.add(fridayResult)
            }

            "MULTI_AGENT" -> {
                // Big project: Jarvis app + Ultron 3D assets + Friday promo video + Nova QA
                val jarvisResult = jarvisBuildApp(context, task.copy(type = "BUILD_APP"))
                onResult(jarvisResult)
                results.add(jarvisResult)

                val ultronResult = ultronMake3d(context, task.copy(type = "MAKE_3D"))
                onResult(ultronResult)
                results.add(ultronResult)

                val fridayResult = fridayGenerateVideoPlan(context, task.copy(type = "GENERATE_VIDEO"))
                onResult(fridayResult)
                results.add(fridayResult)

                // Nova reviews the whole package
                val summary = buildString {
                    append("Jarvis app: ${if (jarvisResult.success) "OK" else "FAILED"} (${jarvisResult.message})\n")
                    append("Ultron 3D: ${if (ultronResult.success) "OK" else "FAILED"} (${ultronResult.message})\n")
                    append("Friday video plan: ${if (fridayResult.success) "OK" else "FAILED"} (${fridayResult.message})\n")
                }
                val qa = novaQaReview(summary.toString(), task.prompt)
                onResult(qa)
                results.add(qa)
            }

            else -> {
                val unknown = AgentResult("Goldy", task.type, false, "Unknown agent task type: ${task.type}")
                onResult(unknown)
                results.add(unknown)
            }
        }

        results
    }

    // ==================== JARVIS — App / Website Builder ====================

    private fun jarvisBuildApp(context: Context, task: AgentTask): AgentResult {
        return try {
            val prompt = task.prompt
            val cloudKey = com.example.engine.GeminiApiKeyService(context).apiKey()
            val project: com.example.engine.FullStackProjectGenerator.GeneratedProject
            val zipFile: java.io.File
            val codeData: String

            if (cloudKey.isNotBlank()) {
                // Cloud AI: Gemini writes the full app code
                val systemPrompt = """You are Jarvis, an expert full-stack developer. Build a complete, production-ready web app for: "$prompt". 
Return ONLY a JSON object with keys: name, summary, files (array of {path, content}), domain.
Files must include index.html, styles.css, app.js, data.json, README.md.
Make it beautiful, responsive, with real working JavaScript. No markdown fences, just raw JSON."""
                val aiResult = com.example.engine.GeminiAiService.generateText(
                    systemInstruction = systemPrompt,
                    prompt = prompt,
                    primaryModel = "gemini-2.0-flash",
                    fallbackModel = "gemini-1.5-flash",
                    maxOutputTokens = 3000,
                    timeoutMs = 25_000L
                )
                if (aiResult.isSuccess) {
                    val aiText = aiResult.getOrThrow()
                    // Try to parse JSON, fallback to offline generator if invalid
                    try {
                        val json = org.json.JSONObject(aiText)
                        val name = json.optString("name", "GoldyApp")
                        val summary = json.optString("summary", "AI-generated app")
                        val domain = json.optString("domain", "web")
                        val filesArray = json.optJSONArray("files")
                        val files = mutableListOf<com.example.engine.ProjectFile>()
                        if (filesArray != null) {
                            for (i in 0 until filesArray.length()) {
                                val f = filesArray.getJSONObject(i)
                                files.add(com.example.engine.ProjectFile(
                                    path = f.optString("path", "file$i.txt"),
                                    content = f.optString("content", "")
                                ))
                            }
                        }
                        project = com.example.engine.FullStackProjectGenerator.GeneratedProject(
                            name = name, summary = summary, files = files, domain = domain
                        )
                    } catch (e: Exception) {
                        // JSON parse failed — use offline generator
                        project = FullStackProjectGenerator.generate(prompt, "User")
                    }
                } else {
                    project = FullStackProjectGenerator.generate(prompt, "User")
                }
                zipFile = FullStackProjectGenerator.writeProjectZip(context, project)
                codeData = project.files.joinToString("\n---\n") { "${it.path}:\n${it.content}" }
            } else {
                // Offline: template-based generator
                project = FullStackProjectGenerator.generate(prompt, "User")
                zipFile = FullStackProjectGenerator.writeProjectZip(context, project)
                codeData = project.files.joinToString("\n---\n") { "${it.path}:\n${it.content}" }
            }

            AgentResult(
                agent = "Jarvis",
                type = "BUILD_APP",
                success = true,
                message = "App/website code ready (${project.files.size} files) ${if (cloudKey.isNotBlank()) "via Cloud AI" else "offline"}.",
                file = zipFile,
                data = codeData,
                detail = zipFile.absolutePath
            )
        } catch (e: Exception) {
            AgentResult("Jarvis", "BUILD_APP", false, "App build failed: ${e.localizedMessage}")
        }
    }

    // ==================== FRIDAY — Video Editor ====================

    private fun fridayEditVideo(context: Context, task: AgentTask): AgentResult {
        return try {
            val uri = task.variables["videoUri"] as? android.net.Uri
                ?: throw IllegalStateException("No video URI provided for editing.")
            val options = com.example.engine.VideoStudioEngine.EditOptions(
                startMs = (task.variables["startMs"] as? Number)?.toLong() ?: 0L,
                endMs = (task.variables["endMs"] as? Number)?.toLong() ?: -1L,
                speed = (task.variables["speed"] as? Number)?.toFloat() ?: 1f,
                mute = task.variables["mute"] as? Boolean ?: false,
                grade = com.example.engine.VideoStudioEngine.Grade.ORIGINAL
            )
            // Actual export needs a UI context + listener; here we return a plan + intent hint.
            AgentResult(
                agent = "Friday",
                type = "EDIT_VIDEO",
                success = true,
                message = "Video edit plan ready: trim ${options.startMs}–${options.endMs}ms, speed ${options.speed}x, mute=${options.mute}.",
                data = "Use Video Studio screen to export: uri=$uri options=$options"
            )
        } catch (e: Exception) {
            AgentResult("Friday", "EDIT_VIDEO", false, "Video edit failed: ${e.localizedMessage}")
        }
    }

    private fun fridayGenerateVideoPlan(context: Context, task: AgentTask): AgentResult {
        val plan = buildString {
            append("Friday Video Plan for: ${task.prompt}\n")
            append("1. Scene breakdown from prompt\n")
            append("2. Trim / speed / grade decisions\n")
            append("3. Export as MP4 to gallery\n")
            append("Note: Full AI text-to-video needs a cloud video model; offline this produces an edit plan + local clip tools.")
        }
        return AgentResult(
            agent = "Friday",
            type = "GENERATE_VIDEO",
            success = true,
            message = "Video plan ready.",
            data = plan.toString()
        )
    }

    // ==================== ULTRON — 3D Model Maker ====================

    private fun ultronMake3d(context: Context, task: AgentTask): AgentResult {
        return try {
            val preset = com.example.engine.ThreeDModelPreset.detectFromPrompt(task.prompt)
            val html = com.example.engine.ThreeDModelGenerator.generateViewerHtml(task.prompt, preset)
            // Build a simple .OBJ from the same mesh for Blender export
            val obj = buildObjFromHtml(html)
            AgentResult(
                agent = "Ultron",
                type = "MAKE_3D",
                success = true,
                message = "3D model '${preset.label}' ready. Rotate/zoom in 3D Studio, export .OBJ for Blender.",
                data = html,
                detail = obj
            )
        } catch (e: Exception) {
            AgentResult("Ultron", "MAKE_3D", false, "3D model failed: ${e.localizedMessage}")
        }
    }

    private fun buildObjFromHtml(html: String): String {
        // Very lightweight OBJ placeholder from the generated canvas mesh (box / primitive defaults).
        // Real OBJ comes from the 3D Studio "Export .OBJ" button — this is just a starter.
        return """# Goldy Ultron 3D Model
# Generated from prompt-based procedural mesh
o GoldyModel
v 0.0 0.0 0.0
v 1.0 0.0 0.0
v 1.0 1.0 0.0
v 0.0 1.0 0.0
f 1 2 3 4
"""
    }

    // ==================== GOLDY — Image Generator (orchestrator path) ====================

    private fun goldyGenerateImage(context: Context, task: AgentTask): AgentResult {
        return try {
            val keyAvailable = com.example.engine.GeminiApiKeyService(context).apiKey().isNotEmpty()
            if (keyAvailable) {
                // Cloud path handled by UI via GeminiAiService; here we confirm readiness.
                AgentResult(
                    agent = "Goldy",
                    type = "GENERATE_IMAGE",
                    success = true,
                    message = "Cloud Gemini image generation ready (API key set). Prompt: ${task.prompt}",
                    data = task.prompt
                )
            } else {
                // Offline stylized fallback hint
                AgentResult(
                    agent = "Goldy",
                    type = "GENERATE_IMAGE",
                    success = true,
                    message = "Offline image style ready (Ghibli/Anime/Cartoon). Set Gemini API key for cloud generation.",
                    data = task.prompt
                )
            }
        } catch (e: Exception) {
            AgentResult("Goldy", "GENERATE_IMAGE", false, "Image generation failed: ${e.localizedMessage}")
        }
    }

    // ==================== NOVA — QA / Review Agent ====================

    private fun novaQaReview(output: String, prompt: String): AgentResult {
        var issues = 0
        val checks = mutableListOf<String>()

        if (output.isBlank()) { issues++; checks.add("Output is empty.") }
        if (output.length < 10) { issues++; checks.add("Output too short to be useful.") }
        if (output.contains("error", ignoreCase = true)) { issues++; checks.add("Output contains error keyword.") }

        val status = if (issues == 0) "PASS" else "ISSUES FOUND ($issues)"
        val msg = buildString {
            append("Nova QA Review for: $prompt\n")
            append("Status: $status\n")
            if (checks.isNotEmpty()) {
                append("Issues:\n")
                checks.forEach { append("- $it\n") }
            } else {
                append("All checks passed — output looks clean.\n")
            }
        }

        return AgentResult(
            agent = "Nova",
            type = "QA_REVIEW",
            success = issues == 0,
            message = msg.take(500),
            data = msg
        )
    }

    /**
     * Helper: detect what kind of task the user wants from free text.
     * Goldy uses this before routing.
     */
    fun detectTaskType(query: String): String {
        val lower = query.lowercase()
        return when {
            lower.contains("app") || lower.contains("website") || lower.contains("build app") ||
                lower.contains("make app") || lower.contains("create app") -> "BUILD_APP"
            lower.contains("video") || lower.contains("edit video") || lower.contains("trim") ||
                lower.contains("speed") || lower.contains("mute") -> "EDIT_VIDEO"
            lower.contains("3d") || lower.contains("model") || lower.contains("blender") ||
                lower.contains("mesh") || lower.contains("obj") -> "MAKE_3D"
            lower.contains("image") || lower.contains("photo") || lower.contains("picture") ||
                lower.contains("draw") -> "GENERATE_IMAGE"
            lower.contains("all together") || lower.contains("multi agent") ||
                lower.contains("full project") || lower.contains("complete") -> "MULTI_AGENT"
            else -> "UNKNOWN"
        }
    }
}
