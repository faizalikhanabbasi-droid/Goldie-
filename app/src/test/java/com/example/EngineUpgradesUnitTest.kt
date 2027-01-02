package com.example

import com.example.engine.CreativeAspectRatio
import com.example.engine.CreativeDirectorEngine
import com.example.engine.CreativeEnginePreset
import com.example.engine.JarvisAgenticEngine
import com.example.engine.UltronBlenderWebEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineUpgradesUnitTest {

    @Test
    fun jarvisAgenticEngine_buildsPlanWithVerifiedFinanceMath() {
        val plan = JarvisAgenticEngine.buildAgenticPlan(
            query = "Build a loan EMI and 18% GST invoice calculator app",
            existingHtml = null
        )
        assertTrue(plan.reasoningSteps.size >= 3)
        assertTrue(plan.verifiedCalculations.any { it.contains("EMI Formula") })
        assertTrue(plan.verifiedCalculations.any { it.contains("GST/Billing Check") })
        assertTrue(plan.mathDirectiveForPrompt.contains("Math.pow"))
    }

    @Test
    fun jarvisAgenticEngine_auditsAndRepairsBrokenHtml() {
        val broken = """
            <html><head><title>Test</title></head><body>
            <div id="app"></div>
            <script>
              document.getElementById('missingBtn').onclick = () => {};
        """.trimIndent()

        val result = JarvisAgenticEngine.auditAndAutoFixHtml(broken)
        assertTrue(result.fixedHtml.startsWith("<!DOCTYPE html>"))
        assertTrue(result.fixedHtml.contains("name=\"viewport\""))
        assertTrue(result.fixedHtml.contains("</script>"))
        assertTrue(result.fixedHtml.contains("</html>"))
        assertTrue(result.diagnostics.any { it.contains("missingBtn") })
        assertEquals(1, result.issueCount)
    }

    @Test
    fun jarvisAgenticEngine_splitsHtmlIntoMultiFileWorkspace() {
        val project = JarvisAgenticEngine.generateOfflineSmartWebApp(
            prompt = "EMI and GST Calculator",
            stylePreset = "Obsidian Gold"
        )
        val paths = project.files.map { it.path }.toSet()
        assertTrue(paths.contains("index.html"))
        assertTrue(paths.contains("styles.css"))
        assertTrue(paths.contains("app.js"))
        assertTrue(paths.contains("JARVIS_REASONING.md"))
    }

    @Test
    fun creativeDirectorEngine_buildsRichBlueprintFromHinglishPrompt() {
        val blueprint = CreativeDirectorEngine.buildCreativeBlueprint(
            rawPrompt = "Ek luxury real estate villa ka photo banao",
            style = CreativeEnginePreset.LEONARDO_PHOENIX,
            aspect = CreativeAspectRatio.LANDSCAPE,
            cameraLens = "35mm Prime",
            lightingMood = "Golden Hour",
            customNegative = "blurry"
        )
        assertTrue(blueprint.enhancedPrompt.contains("35mm Prime"))
        assertTrue(blueprint.enhancedPrompt.contains("Golden Hour"))
        assertTrue(blueprint.enhancedPrompt.contains("16:9"))
        assertTrue(blueprint.negativePrompt.contains("blurry"))
        assertTrue(blueprint.thinkingNotes.size >= 4)
    }

    @Test
    fun ultronBlenderWebEngine_generatesSelfContainedBlenderWorkstation() {
        val html = UltronBlenderWebEngine.buildBlenderWorkstationHtml(
            initialPreset = "villa",
            initialFloors = 99
        )
        assertTrue(html.contains("Ultron Blender 5.3 Workstation"))
        assertTrue(html.contains("Sculpt"))
        assertTrue(html.contains("Outliner"))
        assertTrue(html.contains("GoldyBlender"))
        assertTrue(html.contains("towerFloorTarget = 30;"))
    }
}
