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
        userName: String
    ): String = if (!existingHtml.isNullOrBlank()) {
        """
            You are Skydive Live IDE inside Goldy, updating a live single-file HTML5 website for $userName.
            Follow-up edit request: $idea
            Preferred style preset: $stylePreset

            Current HTML file (modify it directly to fulfill the request while keeping all other working sections and JS interactivity intact):
            $existingHtml

            Output ONLY the complete updated raw HTML starting with <!DOCTYPE html> and ending with </html>. Do NOT wrap in markdown code fences or add any explanation.
        """.trimIndent()
    } else {
        """
            You are Skydive Live IDE inside Goldy, building a stunning single-file HTML5 website live for $userName.
            Goal: $idea
            Visual Style Preset: $stylePreset
            Requirements:
            1. Single self-contained HTML5 file with embedded <style> and <script>.
            2. Modern mobile-first responsive design, crisp typography, hero section, rich cards/menu/features grid, interactive JavaScript controls (tabs/filters/cart/booking/modal/form), smooth CSS transitions, and clean footer with a subtle "Created by Faiz • Goldy" credit.
            3. Output ONLY raw valid HTML starting with <!DOCTYPE html> and ending with </html>. No markdown fences or explanations.
        """.trimIndent()
    }

    fun cleanHtmlChunk(raw: String): String = raw.trim()
        .removePrefix("```html\n")
        .removePrefix("```html")
        .removePrefix("```\n")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
}
