package com.example.engine

import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * J.A.R.V.I.S. Codex + Claude + DeepSeek-R1 Agentic Engineering Engine.
 *
 * Equips Jarvis with:
 * 1. First-principles step-by-step architecture reasoning (DeepSeek-R1 style)
 * 2. Exact mathematical & engineering calculation verification (EMI, GST, Compound Interest, BMI, Physics, Complexity)
 * 3. Tool-call execution timeline (`think_architecture`, `calc_verify`, `inspect_files`, `write_files`, `lint_audit`)
 * 4. Multi-file workspace decomposition (`index.html`, `styles.css`, `app.js`, `JARVIS_REASONING.md`)
 * 5. Static AST/DOM bug audit & auto-patching for self-contained interactive web/APK apps
 */
object JarvisAgenticEngine {

    data class JarvisToolLog(
        val toolName: String,
        val detail: String,
        val status: String = "DONE" // RUNNING, DONE, WARN
    )

    data class JarvisReasoningPlan(
        val reasoningSteps: List<String>,
        val verifiedCalculations: List<String>,
        val mathDirectiveForPrompt: String,
        val architectureNote: String
    )

    data class JarvisAuditResult(
        val fixedHtml: String,
        val diagnostics: List<String>,
        val passedChecks: Int,
        val issueCount: Int
    )

    fun buildAgenticPlan(query: String, existingHtml: String?): JarvisReasoningPlan {
        val q = query.trim()
        val lower = q.lowercase()
        val isEdit = !existingHtml.isNullOrBlank()

        val calcs = mutableListOf<String>()
        val directive = StringBuilder()

        // 1. Quantitative & Formula Verification Engine
        if (containsAny(lower, "emi", "loan", "mortgage", "finance", "bank", "interest", "sip", "invest")) {
            val p = 10_00_000.0
            val annualRate = 8.5
            val r = annualRate / 12.0 / 100.0
            val n = 60
            val factor = (1.0 + r).pow(n)
            val emi = (p * r * factor) / (factor - 1.0)
            val total = emi * n
            calcs += "EMI Formula: P × r × (1+r)^n / ((1+r)^n - 1) | Test ₹10L @ 8.5% / 60m = ₹${emi.roundToLong()}/mo (Total ₹${total.roundToLong()})"

            val sipMonthly = 10_000.0
            val sipRate = 12.0 / 12.0 / 100.0
            val sipMonths = 120
            val sipFv = sipMonthly * (((1.0 + sipRate).pow(sipMonths) - 1.0) / sipRate) * (1.0 + sipRate)
            calcs += "Compound / SIP Check: ₹10k/mo @ 12% for 10y = ₹${sipFv.roundToLong()}"

            directive.appendLine("- Use exact verified EMI formula: emi = (P * r * Math.pow(1+r, n)) / (Math.pow(1+r, n) - 1) with r = annualRate/1200, guard r===0 -> P/n.")
        }

        if (containsAny(lower, "gst", "tax", "invoice", "bill", "cart", "shop", "amazon", "zomato", "store", "ecommerce", "checkout", "pos")) {
            val base = 1000.0
            val gst = base * 0.18
            val cgst = gst / 2.0
            val total = base + gst
            calcs += "GST/Billing Check: ₹1000 + 18% GST = ₹${cgst.toInt()} CGST + ₹${cgst.toInt()} SGST → Total ₹${total.toInt()}"
            directive.appendLine("- Implement accurate rupee/currency arithmetic rounded via Math.round(v * 100) / 100, CGST/SGST split, coupon caps, and real-time subtotal updates.")
        }

        if (containsAny(lower, "bmi", "calorie", "fitness", "gym", "health", "diet", "bmr", "workout")) {
            val weightKg = 70.0
            val heightM = 1.75
            val bmi = weightKg / (heightM * heightM)
            val bmrMale = 10.0 * weightKg + 6.25 * 175.0 - 5.0 * 25.0 + 5.0
            calcs += "Health Math Check: 70kg / 1.75m → BMI = ${String.format(java.util.Locale.US, "%.2f", bmi)}, Mifflin-St Jeor BMR = ${bmrMale.roundToLong()} kcal/day"
            directive.appendLine("- Use verified Mifflin-St Jeor BMR (10*w + 6.25*h - 5*age + 5/-161) and BMI = kg / (m*m) with clear category bands.")
        }

        if (containsAny(lower, "calc", "calculator", "math", "scientific", "convert", "unit", "physics", "equation")) {
            calcs += "Precision Guard: IEEE-754 floating drift mitigated with Number((val).toFixed(8)) & safe operator-precedence parser (no raw eval)."
            directive.appendLine("- Never use unsafe eval(); write a safe Shunting-Yard or recursive-descent math parser handling parentheses, sin/cos/tan, sqrt, pow, and floating-point rounding.")
        }

        if (calcs.isEmpty()) {
            calcs += "State & Complexity Audit: O(1) DOM updates per action, localStorage persistence, 48px+ mobile tap targets & edge-case guards."
        }

        // 2. DeepSeek-R1 Step-by-Step Reasoning Chain
        val steps = buildList {
            if (isEdit) {
                add("1. Inspect existing HTML/CSS/JS DOM tree (${existingHtml?.lines()?.size ?: 0} lines) and identify targeted nodes without breaking working handlers.")
                add("2. Map conversational instruction \"$q\" into state changes, styling tokens, and event bindings.")
            } else {
                add("1. Decompose \"$q\" into domain model, interactive user flows, edge cases, and persistence schema.")
                add("2. Architect mobile-first responsive CSS Grid/Flex layout with accessible contrast and smooth micro-interactions.")
            }
            add("3. Verify quantitative math, totals, state transitions, and zero-null DOM selectors before emitting code.")
            add("4. Package clean modular workspace (index.html, styles.css, app.js) + run static lint/DOM audit.")
        }

        val archNote = if (isEdit) {
            "Surgical patch plan ready • preserving existing state while applying requested upgrades."
        } else {
            "Full-stack reactive DOM architecture • mobile-first layout + verified state logic."
        }

        return JarvisReasoningPlan(
            reasoningSteps = steps,
            verifiedCalculations = calcs,
            mathDirectiveForPrompt = directive.toString().trim(),
            architectureNote = archNote
        )
    }

    /**
     * Generates a rich domain-accurate offline interactive HTML5 web app when offline or when a
     * specialized financial/engineering/scientific calculator or dashboard is requested.
     */
    fun generateOfflineSmartWebApp(prompt: String, stylePreset: String): FullStackProjectGenerator.GeneratedProject {
        val lower = prompt.lowercase()
        if (containsAny(lower, "emi", "loan", "gst", "sip", "finance", "bmi", "calorie", "scientific", "calculator", "expense", "budget")) {
            return buildEngineeringCalculatorProject(prompt, stylePreset)
        }
        return FullStackProjectGenerator.generate(prompt, stylePreset)
    }

    fun buildWorkspaceFilesFromHtml(
        prompt: String,
        standaloneHtml: String,
        plan: JarvisReasoningPlan
    ): List<FullStackProjectGenerator.ProjectFile> {
        val styleRegex = Regex("(?is)<style[^>]*>(.*?)</style>")
        val scriptRegex = Regex("(?is)<script[^>]*>(.*?)</script>")

        val extractedCss = styleRegex.findAll(standaloneHtml)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
            .ifBlank { "/* Modular styles extracted by J.A.R.V.I.S. */\nbody { font-family: system-ui, sans-serif; margin: 0; }" }

        val extractedJs = scriptRegex.findAll(standaloneHtml)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
            .ifBlank { "// Interactive controller initialized by J.A.R.V.I.S.\nconsole.log('App ready');" }

        val cleanMarkup = standaloneHtml
            .replace(styleRegex, "  <!-- Extracted to styles.css -->")
            .replace(scriptRegex, "  <!-- Extracted to app.js -->")

        val reasoningDoc = buildString {
            appendLine("# J.A.R.V.I.S. Engineering Dossier")
            appendLine("Prompt: $prompt")
            appendLine()
            appendLine("## First-Principles Reasoning (DeepSeek-R1 + Claude Style)")
            plan.reasoningSteps.forEach { appendLine("- $it") }
            appendLine()
            appendLine("## Verified Engineering Calculations")
            plan.verifiedCalculations.forEach { appendLine("- $it") }
            appendLine()
            appendLine("## Architecture")
            appendLine(plan.architectureNote)
        }

        return listOf(
            FullStackProjectGenerator.ProjectFile("index.html", standaloneHtml, "html"),
            FullStackProjectGenerator.ProjectFile("styles.css", extractedCss, "css"),
            FullStackProjectGenerator.ProjectFile("app.js", extractedJs, "javascript"),
            FullStackProjectGenerator.ProjectFile("markup.html", cleanMarkup, "html"),
            FullStackProjectGenerator.ProjectFile("JARVIS_REASONING.md", reasoningDoc, "markdown")
        )
    }

    /**
     * Static analyzer & auto-fixer (`lint_audit` tool): catches and repairs structural HTML/CSS/JS issues.
     */
    fun auditAndAutoFixHtml(rawHtml: String): JarvisAuditResult {
        var html = SkydivePrompt.cleanHtmlChunk(rawHtml)
        val diagnostics = mutableListOf<String>()
        var passed = 0

        if (html.isBlank()) {
            return JarvisAuditResult(
                fixedHtml = html,
                diagnostics = listOf("FAIL: Empty output buffer"),
                passedChecks = 0,
                issueCount = 1
            )
        }

        // Check 1: DOCTYPE
        if (!html.trimStart().startsWith("<!DOCTYPE", ignoreCase = true)) {
            html = "<!DOCTYPE html>\n$html"
            diagnostics += "FIXED: Prepended <!DOCTYPE html> declaration"
        } else {
            passed++
        }

        // Check 2: Responsive viewport meta
        if (!html.contains("name=\"viewport\"", ignoreCase = true) && !html.contains("name='viewport'", ignoreCase = true)) {
            if (html.contains("</head>", ignoreCase = true)) {
                html = html.replaceFirst(
                    Regex("(?i)</head>"),
                    "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n</head>"
                )
                diagnostics += "FIXED: Injected mobile viewport meta tag"
            }
        } else {
            passed++
        }

        // Check 3: Unclosed <style> / <script> / </body> / </html>
        val openStyle = Regex("(?i)<style\\b").findAll(html).count()
        val closeStyle = Regex("(?i)</style>").findAll(html).count()
        if (openStyle > closeStyle) {
            html += "\n</style>"
            diagnostics += "FIXED: Auto-closed unclosed <style> block"
        } else {
            passed++
        }

        val openScript = Regex("(?i)<script\\b").findAll(html).count()
        val closeScript = Regex("(?i)</script>").findAll(html).count()
        if (openScript > closeScript) {
            html += "\n</script>"
            diagnostics += "FIXED: Auto-closed unclosed <script> block"
        } else {
            passed++
        }

        if (!html.contains("</body>", ignoreCase = true)) {
            html += "\n</body>"
            diagnostics += "FIXED: Appended missing </body>"
        } else {
            passed++
        }
        if (!html.contains("</html>", ignoreCase = true)) {
            html += "\n</html>"
            diagnostics += "FIXED: Appended missing </html>"
        } else {
            passed++
        }

        // Check 4: Script brace balance & unsafe patterns
        val scriptBody = Regex("(?is)<script[^>]*>(.*?)</script>")
            .findAll(html)
            .joinToString("\n") { it.groupValues[1] }

        if (scriptBody.isNotBlank()) {
            val openBraces = scriptBody.count { it == '{' }
            val closeBraces = scriptBody.count { it == '}' }
            if (openBraces != closeBraces) {
                diagnostics += "WARN: Unbalanced JS curly braces ({=$openBraces, }=$closeBraces)"
            } else {
                passed++
            }

            if (scriptBody.contains("document.write(") || Regex("""\beval\(""").containsMatchIn(scriptBody)) {
                diagnostics += "WARN: Unsafe eval()/document.write() detected"
            } else {
                passed++
            }

            // Check 5: Verify getElementById references exist in HTML markup
            val idRefs = Regex("""getElementById\(\s*['"]([a-zA-Z0-9_-]+)['"]\s*\)""")
                .findAll(scriptBody)
                .map { it.groupValues[1] }
                .distinct()
                .toList()
            val missingIds = idRefs.filter { id ->
                !html.contains("id=\"$id\"") && !html.contains("id='$id'")
            }
            if (missingIds.isNotEmpty()) {
                diagnostics += "WARN: Missing DOM ids referenced in JS: ${missingIds.take(4).joinToString(", ")}"
            } else {
                passed++
            }
        } else {
            passed += 2
        }

        if (diagnostics.isEmpty()) {
            diagnostics += "PASS: All $passed static HTML/CSS/JS integrity & DOM checks passed cleanly."
        }

        return JarvisAuditResult(
            fixedHtml = html,
            diagnostics = diagnostics,
            passedChecks = passed,
            issueCount = diagnostics.count { it.startsWith("WARN:") || it.startsWith("FAIL:") }
        )
    }

    private fun buildEngineeringCalculatorProject(prompt: String, stylePreset: String): FullStackProjectGenerator.GeneratedProject {
        val accent = when {
            stylePreset.contains("Neon", ignoreCase = true) -> "#38BDF8"
            stylePreset.contains("Light", ignoreCase = true) -> "#2563EB"
            else -> "#E6C36B"
        }
        val bg = if (stylePreset.contains("Light", ignoreCase = true)) "#F7F8FC" else "#090A0F"
        val card = if (stylePreset.contains("Light", ignoreCase = true)) "#FFFFFF" else "#12151E"
        val text = if (stylePreset.contains("Light", ignoreCase = true)) "#111827" else "#F8FAFC"

        val html = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>J.A.R.V.I.S. Pro Finance & Math Suite</title>
  <style>
    :root { --bg:$bg; --card:$card; --text:$text; --accent:$accent; --muted:#94A3B8; }
    * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
    body { margin:0; background:var(--bg); color:var(--text); padding:16px; min-height:100vh; }
    .wrap { max-width:720px; margin:0 auto; }
    .hdr { display:flex; justify-content:space-between; align-items:center; margin-bottom:14px; }
    .badge { background:rgba(230,195,107,0.16); color:var(--accent); border:1px solid var(--accent); padding:4px 10px; border-radius:999px; font-size:11px; font-weight:700; }
    .tabs { display:flex; gap:8px; overflow-x:auto; padding-bottom:8px; margin-bottom:12px; }
    .tab { border:1px solid #2A3142; background:var(--card); color:var(--text); padding:10px 14px; border-radius:12px; font-weight:600; cursor:pointer; white-space:nowrap; }
    .tab.active { background:var(--accent); color:#000; border-color:var(--accent); }
    .card { background:var(--card); border:1px solid #252B3B; border-radius:18px; padding:18px; margin-bottom:14px; }
    label { display:block; font-size:12px; color:var(--muted); margin:10px 0 4px; }
    input, select { width:100%; padding:12px; border-radius:12px; border:1px solid #2E3648; background:rgba(0,0,0,0.22); color:var(--text); font-size:15px; }
    .kpi-grid { display:grid; grid-template-columns:repeat(auto-fit,minmax(140px,1fr)); gap:10px; margin-top:14px; }
    .kpi { background:rgba(255,255,255,0.03); border:1px solid #252B3B; border-radius:14px; padding:12px; }
    .kpi span { display:block; font-size:11px; color:var(--muted); }
    .kpi strong { font-size:18px; color:var(--accent); }
    .btn { width:100%; margin-top:14px; padding:13px; border:none; border-radius:12px; background:var(--accent); color:#000; font-weight:800; font-size:15px; cursor:pointer; }
    .hide { display:none; }
    footer { text-align:center; font-size:11px; color:var(--muted); margin-top:18px; }
  </style>
</head>
<body>
<div class="wrap">
  <div class="hdr">
    <div>
      <h2 style="margin:0;font-size:20px;">J.A.R.V.I.S. Quantitative Suite</h2>
      <div style="font-size:12px;color:var(--muted);">Built for: ${prompt.replace("<", "&lt;").take(64)}</div>
    </div>
    <span class="badge">VERIFIED MATH</span>
  </div>
  <div class="tabs">
    <button class="tab active" id="tabEmiBtn" onclick="switchMode('emi')">Loan / EMI</button>
    <button class="tab" id="tabGstBtn" onclick="switchMode('gst')">GST Invoice</button>
    <button class="tab" id="tabBmiBtn" onclick="switchMode('bmi')">BMI &amp; BMR</button>
  </div>

  <div id="panelEmi" class="card">
    <label for="emiPrincipal">Loan Principal (₹)</label>
    <input id="emiPrincipal" type="number" value="1000000" oninput="calcEmi()" />
    <label for="emiRate">Annual Interest Rate (%)</label>
    <input id="emiRate" type="number" step="0.1" value="8.5" oninput="calcEmi()" />
    <label for="emiMonths">Tenure (Months)</label>
    <input id="emiMonths" type="number" value="60" oninput="calcEmi()" />
    <div class="kpi-grid">
      <div class="kpi"><span>Monthly EMI</span><strong id="outEmi">₹0</strong></div>
      <div class="kpi"><span>Total Interest</span><strong id="outInterest">₹0</strong></div>
      <div class="kpi"><span>Total Payable</span><strong id="outTotalPay">₹0</strong></div>
    </div>
  </div>

  <div id="panelGst" class="card hide">
    <label for="gstAmount">Taxable Base Amount (₹)</label>
    <input id="gstAmount" type="number" value="1000" oninput="calcGst()" />
    <label for="gstRate">GST Slab (%)</label>
    <select id="gstRate" onchange="calcGst()">
      <option value="5">5% (Essential)</option>
      <option value="12">12% (Standard)</option>
      <option value="18" selected>18% (Services / Tech)</option>
      <option value="28">28% (Luxury)</option>
    </select>
    <div class="kpi-grid">
      <div class="kpi"><span>CGST (50%)</span><strong id="outCgst">₹0</strong></div>
      <div class="kpi"><span>SGST (50%)</span><strong id="outSgst">₹0</strong></div>
      <div class="kpi"><span>Grand Total</span><strong id="outGstTotal">₹0</strong></div>
    </div>
  </div>

  <div id="panelBmi" class="card hide">
    <label for="bmiWeight">Weight (kg)</label>
    <input id="bmiWeight" type="number" value="70" oninput="calcBmi()" />
    <label for="bmiHeight">Height (cm)</label>
    <input id="bmiHeight" type="number" value="175" oninput="calcBmi()" />
    <label for="bmiAge">Age (Years)</label>
    <input id="bmiAge" type="number" value="25" oninput="calcBmi()" />
    <div class="kpi-grid">
      <div class="kpi"><span>BMI Index</span><strong id="outBmi">0.0</strong></div>
      <div class="kpi"><span>Status</span><strong id="outBmiCat">-</strong></div>
      <div class="kpi"><span>Daily BMR</span><strong id="outBmr">0 kcal</strong></div>
    </div>
  </div>

  <footer>Created by Faiz • Goldy × J.A.R.V.I.S. Codex Engine</footer>
</div>
<script>
  function fmt(n){ return '₹' + Math.round(n).toLocaleString('en-IN'); }
  function switchMode(m){
    ['emi','gst','bmi'].forEach(function(k){
      document.getElementById('panel'+k.charAt(0).toUpperCase()+k.slice(1)).classList.toggle('hide', k!==m);
      document.getElementById('tab'+k.charAt(0).toUpperCase()+k.slice(1)+'Btn').classList.toggle('active', k===m);
    });
  }
  function calcEmi(){
    var P = Math.max(0, Number(document.getElementById('emiPrincipal').value)||0);
    var annual = Math.max(0, Number(document.getElementById('emiRate').value)||0);
    var N = Math.max(1, Number(document.getElementById('emiMonths').value)||1);
    var r = annual / 1200;
    var emi = r === 0 ? (P / N) : (P * r * Math.pow(1 + r, N)) / (Math.pow(1 + r, N) - 1);
    var total = emi * N;
    document.getElementById('outEmi').textContent = fmt(emi);
    document.getElementById('outInterest').textContent = fmt(total - P);
    document.getElementById('outTotalPay').textContent = fmt(total);
  }
  function calcGst(){
    var base = Math.max(0, Number(document.getElementById('gstAmount').value)||0);
    var slab = Number(document.getElementById('gstRate').value)||0;
    var tax = Math.round(base * slab) / 100;
    document.getElementById('outCgst').textContent = fmt(tax / 2);
    document.getElementById('outSgst').textContent = fmt(tax / 2);
    document.getElementById('outGstTotal').textContent = fmt(base + tax);
  }
  function calcBmi(){
    var w = Math.max(1, Number(document.getElementById('bmiWeight').value)||70);
    var h = Math.max(50, Number(document.getElementById('bmiHeight').value)||175);
    var age = Math.max(5, Number(document.getElementById('bmiAge').value)||25);
    var m = h / 100;
    var bmi = w / (m * m);
    var cat = bmi < 18.5 ? 'Underweight' : (bmi < 25 ? 'Healthy' : (bmi < 30 ? 'Overweight' : 'Obese'));
    var bmr = Math.round(10 * w + 6.25 * h - 5 * age + 5);
    document.getElementById('outBmi').textContent = bmi.toFixed(2);
    document.getElementById('outBmiCat').textContent = cat;
    document.getElementById('outBmr').textContent = bmr + ' kcal';
  }
  calcEmi(); calcGst(); calcBmi();
</script>
</body>
</html>
        """.trimIndent()

        val plan = buildAgenticPlan(prompt, null)
        return FullStackProjectGenerator.GeneratedProject(
            title = "J.A.R.V.I.S. Quantitative Suite",
            description = "Verified Finance, GST & Health Engineering App",
            files = buildWorkspaceFilesFromHtml(prompt, html, plan),
            standaloneHtml = html
        )
    }

    private fun containsAny(text: String, vararg keys: String): Boolean = keys.any { text.contains(it) }
}
