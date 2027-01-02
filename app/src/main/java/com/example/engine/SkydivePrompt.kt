package com.example.engine

/**
 * Shared prompt builder for the Skydive Live IDE so the local OpenAI-compatible
 * backend and the cloud Gemini backend produce the same high-quality single-file sites.
 */
object SkydivePrompt {
    fun buildWebsitePrompt(
        idea: String,
        existingHtml: String?,
        stylePreset: String,
        userName: String,
        reasoningPlan: JarvisAgenticEngine.JarvisReasoningPlan? = null
    ): String {
        val mathSection = if (reasoningPlan != null) {
            buildString {
                appendLine("Engineering Reasoning & Calculation Verification (Codex + DeepSeek-R1):")
                reasoningPlan.reasoningSteps.forEach { appendLine("- $it") }
                if (reasoningPlan.mathDirectiveForPrompt.isNotBlank()) {
                    appendLine(reasoningPlan.mathDirectiveForPrompt)
                }
            }.trim()
        } else ""

        return if (!existingHtml.isNullOrBlank()) {
            """
                You are J.A.R.V.I.S. Codex + Claude Live IDE inside Goldy, updating a live single-file HTML5 app/website for $userName Sir.
                Conversational edit instruction: $idea
                Preferred visual preset: $stylePreset
                $mathSection

                Current HTML file (modify surgically to fulfill Sir's instruction while preserving all working sections, math accuracy, and JS interactivity):
                $existingHtml

                Requirements:
                - Ensure every document.getElementById / querySelector matches an existing DOM element id.
                - Zero TODO comments or placeholder alerts — make every button, calculator, filter, and modal genuinely work.
                - Output ONLY the complete updated raw HTML starting with <!DOCTYPE html> and ending with </html>. Do NOT wrap in markdown code fences.
            """.trimIndent()
        } else {
            """
                You are J.A.R.V.I.S. Codex + Claude + DeepSeek Principal Engineer inside Goldy, building a complete production-grade single-file HTML5 app/website live for $userName Sir.
                Goal from $userName Sir: $idea
                Visual Style Preset: $stylePreset
                $mathSection
                Requirements:
                1. Single self-contained HTML5 file with embedded <style> and <script> (zero external CDN failures; works standalone on mobile WebView).
                2. Modern mobile-first responsive layout, crisp typography, accessible contrast, hero section, rich interactive cards/tabs/search/filters/cart/calculator/charts/localStorage persistence, 48px+ tap targets, smooth CSS transitions, and clean footer "Created by Faiz • Goldy × J.A.R.V.I.S.".
                3. Every JS function and calculation must be 100% mathematically accurate, null-guarded, and free of eval() or TODO stubs.
                4. Output ONLY raw valid HTML starting with <!DOCTYPE html> and ending with </html>. No markdown fences or explanations.
            """.trimIndent()
        }
    }

    fun cleanHtmlChunk(raw: String): String = raw.trim()
        .removePrefix("```html\n")
        .removePrefix("```html")
        .removePrefix("```\n")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
}
