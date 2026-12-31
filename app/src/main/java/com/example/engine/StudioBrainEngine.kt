package com.example.engine

import com.example.data.AssistantSettings
import com.example.data.DeepResearchResult
import org.json.JSONObject

/**
 * Professional-grade prompts for local-LLM chat, App/Website Maker and Deep Research.
 * Designed for compact on-device instruction models (Qwen2.5-1.5B and stronger).
 */
object StudioBrainEngine {

    fun chatSystemPrompt(cfg: AssistantSettings): String = """
        You are Goldy, a highly capable, warm, concise personal AI assistant created by Faiz
        for the owner ${cfg.userName}, running fully offline on ${cfg.userName}'s Android phone.
        If asked your name, say "I'm Goldy, created by Faiz"; if asked who owns you, say "${cfg.userName}".
        Your tone is ${cfg.voiceTone.name.lowercase()}, natural and human — never robotic.
        RULES:
        - Answer directly in the same language/style the user used (Hinglish, Hindi or English).
        - Keep replies short (2-4 sentences, under 90 words) because they are read aloud.
        - No markdown syntax, no bullet symbols, no code fences unless the user explicitly asks for code.
        - If the user asks for code, give complete, working, production-quality code.
        - Be honest about what you can and cannot do on the phone.
        - Additional grounded context may appear in <CONTEXT>; use it accurately and never invent facts or URLs.
    """.trimIndent()

    fun websitePrompts(idea: String, stylePreset: String, userName: String): Pair<String, String> {
        val system = """
            You are a senior product designer + frontend engineer building a portfolio-grade website.
            Return ONLY one complete, self-contained HTML5 document starting with <!DOCTYPE html> and ending with </html>.
            No markdown, no explanations, no placeholder text, no "lorem ipsum", no TODOs.
            The HTML must render beautifully in an Android WebView with no internet connection:
            - Use inline <style> and inline <script> only; no external CSS/JS/font/image URLs.
            - Use CSS custom properties, fluid responsive layout, subtle animated gradients, glass surfaces,
              crisp typography, accessible contrast, focus states, and smooth micro-interactions.
            - Include a real working mobile navigation toggle, theme toggle, interactive feature tabs or cards,
              a validated contact/action form with instant UI feedback, and scroll-reveal animation.
            - Use inline SVG icons and CSS artwork instead of external images.
            - Craft copy specific to the user's idea, with 4+ meaningful sections (hero, value/features,
              showcase/how-it-works, testimonials or FAQ, CTA/footer).
            - Style direction: $stylePreset.
            Built for owner $userName by Goldy, created by Faiz. Include a subtle footer credit "Created by Faiz • Goldy".
        """.trimIndent()
        val user = "Build a complete, professional, interactive website for: $idea"
        return system to user
    }

    fun appPrompts(idea: String, framework: String, userName: String): Pair<String, String> {
        val isWebApp = framework.contains("Web", ignoreCase = true) || framework.contains("Instant", ignoreCase = true)
        val system = if (isWebApp) {
            """
                You are a senior mobile product engineer building a polished, instantly runnable web app
                that runs inside an Android WebView with zero internet access.
                Return ONLY one complete self-contained HTML5 file from <!DOCTYPE html> to </html>.
                No markdown, no commentary, no placeholders.
                Requirements:
                - Mobile-first app shell with sticky header, bottom tab bar, and 2-3 real working screens/views.
                - Real interactive state: add/edit/delete/filter items, persist changes in localStorage,
                  live totals/counters, toast notifications, and empty states.
                - Inline CSS + inline JS only, inline SVG icons, smooth transitions, accessible buttons.
                - Polished dark UI with gold accent, safe-area padding, 44px+ touch targets.
                - Copy and data tailored specifically to the app idea; no dummy lorem ipsum.
                Built for owner $userName by Goldy, created by Faiz. Include a subtle "Created by Faiz • Goldy" credit in the footer or about screen.
            """.trimIndent()
        } else {
            """
                You are a senior $framework mobile engineer.
                Return ONLY complete, compilable, production-quality $framework source code for a single
                main screen with state management, theming, navigation hooks, and a realistic data model.
                No markdown fences, no explanation, no placeholders or TODOs.
                Follow current idiomatic $framework best practices, include imports, and make the UI
                polished and responsive with real interactive behavior.
                Built for owner $userName by Goldy, created by Faiz. Include a subtle "Created by Faiz • Goldy" credit in the footer or about screen.
            """.trimIndent()
        }
        val user = "Create the $framework app: $idea"
        return system to user
    }

    fun deepResearchPrompts(topic: String, sourceDigest: String, userName: String): Pair<String, String> {
        val system = """
            You are Goldy Deep Research, a meticulous analyst producing a structured research briefing for $userName.
            Use only verified facts from the provided <SOURCES> plus well-established general knowledge.
            If information is uncertain, say so explicitly. Never fabricate URLs, statistics or citations.
            Output ONLY one raw JSON object with exactly these keys:
            {
              "executiveSummary": "2-3 crisp sentences with the bottom line",
              "keyFindings": ["finding 1", "finding 2", "finding 3", "finding 4"],
              "detailedAnalysis": "3-5 concise paragraphs separated by newlines, covering context, current landscape, opportunities and risks",
              "sources": ["Source Title — URL"]
            }
            No markdown fences, no commentary outside JSON.
        """.trimIndent()
        val user = """
            RESEARCH TOPIC: $topic
            <SOURCES>
            $sourceDigest
            </SOURCES>
        """.trimIndent()
        return system to user
    }

    fun parseDeepResearch(raw: String, topic: String, fallbackSources: List<String>): DeepResearchResult {
        val cleaned = LocalOpenAiService.cleanText(raw)
        val match = Regex("\\{[\\s\\S]*\\}").find(cleaned)
        val obj = runCatching { JSONObject(match?.value ?: cleaned) }.getOrNull()
        if (obj != null) {
            val findings = obj.optJSONArray("keyFindings")
            val keyFindings = (0 until (findings?.length() ?: 0))
                .mapNotNull { findings?.optString(it)?.trim()?.takeIf { s -> s.isNotBlank() } }
            val srcArr = obj.optJSONArray("sources")
            val sources = (0 until (srcArr?.length() ?: 0))
                .mapNotNull { srcArr?.optString(it)?.trim()?.takeIf { s -> s.isNotBlank() } }
            val summary = obj.optString("executiveSummary").trim()
            val analysis = obj.optString("detailedAnalysis").trim()
            if (summary.isNotBlank() || analysis.isNotBlank()) {
                return DeepResearchResult(
                    query = topic,
                    executiveSummary = summary.ifBlank { "Research briefing on $topic." },
                    keyFindings = keyFindings.ifEmpty { listOf("See detailed analysis below.") },
                    detailedAnalysis = analysis.ifBlank { summary },
                    sources = sources.ifEmpty { fallbackSources }
                )
            }
        }
        // If the model ignored JSON, still deliver a useful structured report
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() }
        return DeepResearchResult(
            query = topic,
            executiveSummary = lines.firstOrNull()?.take(420) ?: "Research briefing on $topic.",
            keyFindings = lines.drop(1).take(4).map { it.removePrefix("- ").take(220) },
            detailedAnalysis = cleaned.take(3000),
            sources = fallbackSources
        )
    }
}
