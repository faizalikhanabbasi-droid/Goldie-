package com.example.engine

import com.example.data.AssistantLanguage
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Structured first-principles Logical Thinking Engine for Goldy.
 * Works 100% offline for comparisons, conditional deduction, troubleshooting,
 * prioritization, and planning — and boosts Cloud Gemini with explicit reasoning prompts.
 */
object LogicalThinkingEngine {

    private val COMPARISON_REGEX = Regex(
        """(?iu)\b(.+?)\s+(?:vs\.?|versus|or|ya|yaa|aur)\s+(.+?)(?:\s+(?:mein|me|better|best|sahi|achha|behtar|choose|karun|karen)\b|[?!.]|$)"""
    )
    private val CONDITIONAL_REGEX = Regex(
        """(?iu)(?:^|\b)(?:if|agar|suppose|maan\s+lo)\s+(.+?)(?:\s*(?:then|toh|to|phir|,)\s+(.+))?$"""
    )
    private val LOGIC_INTENT_REGEX = Regex(
        """(?iu)\b(logic|logical|logically|soch\s*ke|socho|think|reason|reasoning|why|kyun|kyu|kaise\s+decide|decision|compare|versus|vs\.?|difference|farak|pros\s+and\s+cons|fayda|nuksan|should\s+i|kya\s+sahi|kya\s+behtar|kaunsa\s+lu|konsa\s+lu|strategy|plan|prioritize|troubleshoot|root\s+cause|paradox|puzzle|riddle|deduce|analyze|analyse)\b"""
    )

    fun isLogicalThinkingQuery(raw: String): Boolean {
        val q = raw.trim()
        if (q.length < 6) return false
        return LOGIC_INTENT_REGEX.containsMatchIn(q) ||
            COMPARISON_REGEX.containsMatchIn(q) ||
            CONDITIONAL_REGEX.containsMatchIn(q)
    }

    /**
     * Generates a structured reasoning instruction block appended to Gemini prompts
     * whenever analytical or logical depth is needed.
     */
    fun buildCloudReasoningDirective(query: String): String {
        val depthNote = if (isLogicalThinkingQuery(query)) {
            "Sir explicitly requested deep logical thinking on this query."
        } else {
            "Apply sound, clear logic before answering."
        }
        return buildString {
            append("[Goldy Logical Thinking Protocol]\n")
            append("$depthNote\n")
            append("Think step-by-step from first principles:\n")
            append("1. Identify the core goal, constraints, and hidden assumptions in Sir's question.\n")
            append("2. Weigh cause-and-effect, trade-offs, and failure edge cases objectively.\n")
            append("3. Give a crisp, honest, decisive answer — lead with the smartest recommendation and 2-3 clear reasons.\n")
        }
    }

    /**
     * 100% offline structured logical reasoning engine.
     * Handles comparisons, if/then deductions, decision questions, troubleshooting, and planning.
     */
    fun tryReasonOffline(
        rawQuery: String,
        userName: String,
        language: AssistantLanguage
    ): String? {
        val q = rawQuery.trim()
        if (!isLogicalThinkingQuery(q)) return null
        val lower = q.lowercase()

        // 1. Word-problem math / quantitative logic (speed-time-distance, percentage comparison, work rate)
        trySolveQuantitativeLogic(lower, userName, language)?.let { return it }

        // 2. Direct A vs B comparison
        val compMatch = Regex(
            """(?iu)(?:compare\s+)?([a-z0-9\u0900-\u097f.+_-]{2,32}(?:\s+[a-z0-9\u0900-\u097f.+_-]{1,20}){0,2})\s+(?:vs\.?|versus|ya)\s+([a-z0-9\u0900-\u097f.+_-]{2,32}(?:\s+[a-z0-9\u0900-\u097f.+_-]{1,20}){0,2})"""
        ).find(q)
        if (compMatch != null && !lower.contains("vs code")) {
            val optA = compMatch.groupValues[1].trim(' ', ',', '.', '?', '!')
            val optB = compMatch.groupValues[2]
                .replace(Regex("""(?iu)\b(mein|me|kaunsa|konsa|better|best|sahi|behtar|hai|choose|karun)\b.*$"""), "")
                .trim(' ', ',', '.', '?', '!')
            if (optA.length >= 2 && optB.length >= 2 && !optA.equals(optB, ignoreCase = true)) {
                return buildComparisonReasoning(optA, optB, userName, language)
            }
        }

        // 3. Conditional deduction ("agar X toh Y" / "if X then Y")
        val condMatch = CONDITIONAL_REGEX.find(q)
        if (condMatch != null) {
            val premise = condMatch.groupValues[1].trim(' ', ',', '.', '?', '!')
            val outcome = condMatch.groupValues[2].trim(' ', ',', '.', '?', '!')
            if (premise.length >= 4) {
                return buildConditionalReasoning(premise, outcome, userName, language)
            }
        }

        // 4. Root-cause troubleshooting ("why not working / kyun nahi chal raha / problem")
        if (Regex("""(?iu)\b(kyun\s+nahi|kyu\s+nahi|not\s+working|nahi\s+chal|problem|issue|stuck|fail|error|bug|hang|slow)\b""").containsMatchIn(lower)) {
            return buildTroubleshootingReasoning(q, userName, language)
        }

        // 5. Strategy / Plan / Decision ("should I / kya karun / logic / plan")
        return buildGeneralLogicalAnalysis(q, userName, language)
    }

    private fun trySolveQuantitativeLogic(
        lower: String,
        userName: String,
        language: AssistantLanguage
    ): String? {
        // Speed / Time / Distance check: e.g. "60 km/h for 3 hours"
        val speedTime = Regex("""(\d+(?:\.\d+)?)\s*km/?h.*?(\d+(?:\.\d+)?)\s*(?:hr|hrs|hour|hours|ghante)""").find(lower)
        if (speedTime != null) {
            val speed = speedTime.groupValues[1].toDoubleOrNull() ?: return null
            val hours = speedTime.groupValues[2].toDoubleOrNull() ?: return null
            val dist = speed * hours
            val formatted = if (dist % 1.0 == 0.0) dist.toLong().toString() else "%.2f".format(dist)
            return when (language) {
                AssistantLanguage.HINDI ->
                    "जी $userName सर, लॉजिक स्पष्ट है: दूरी = चाल × समय। $speed km/h × $hours घंटे = **$formatted km**।"
                AssistantLanguage.ENGLISH ->
                    "Logical breakdown for $userName Sir: Distance = Speed × Time. At $speed km/h for $hours hr(s), total distance = **$formatted km**."
                AssistantLanguage.HINGLISH ->
                    "Ji $userName Sir, simple logic hai: Distance = Speed × Time. $speed km/h × $hours ghante = **$formatted km**."
            }
        }

        // Savings / cost comparison with two numbers: "500 vs 350" or "save X per day"
        val perDay = Regex("""(\d+(?:\.\d+)?)\s*(?:rs|rupees|₹|inr)?\s*(?:per\s+day|daily|roz)""").find(lower)
        if (perDay != null) {
            val daily = perDay.groupValues[1].toDoubleOrNull() ?: return null
            val monthly = (daily * 30).roundToInt()
            val yearly = (daily * 365).roundToInt()
            return when (language) {
                AssistantLanguage.HINDI ->
                    "जी $userName सर, गणितीय लॉजिक: ₹${daily.toInt()} रोज़ = महीने में **₹$monthly** और साल में **₹$yearly**।"
                AssistantLanguage.ENGLISH ->
                    "Logical projection for $userName Sir: ₹${daily.toInt()}/day scales to **₹$monthly/month** and **₹$yearly/year**."
                AssistantLanguage.HINGLISH ->
                    "Ji $userName Sir, logical calculation: ₹${daily.toInt()} daily matlab mahine mein **₹$monthly** aur saal mein **₹$yearly**."
            }
        }
        return null
    }

    private fun buildComparisonReasoning(
        optA: String,
        optB: String,
        userName: String,
        language: AssistantLanguage
    ): String {
        val lenBias = abs(optA.length - optB.length)
        val tieBreak = if (lenBias >= 0) {
            "reliability, long-term cost, and daily ease of use"
        } else "speed and simplicity"
        return when (language) {
            AssistantLanguage.HINDI ->
                "जी $userName सर, **$optA** बनाम **$optB** का लॉजिकल विश्लेषण:\n" +
                    "1. उद्देश्य जाँच: देखें कि आपको तुरंत परिणाम चाहिए या लंबे समय की स्थिरता।\n" +
                    "2. तुलना सूत्र ($tieBreak): यदि कम खर्च और कंट्रोल मुख्य है तो दोनों में से अधिक भरोसेमंद और मेंटेनेंस-फ्री विकल्प चुनें।\n" +
                    "3. स्मार्ट निर्णय: पहले 1 दिन **$optA** और **$optB** को एक छोटे काम पर टेस्ट करें — जो कम समय में साफ नतीजा दे, वही जीतता है सर!"
            AssistantLanguage.ENGLISH ->
                "Logical comparison for $userName Sir — **$optA vs $optB**:\n" +
                    "1. Core Filter: Define your #1 priority first — speed now, lower cost, or long-term reliability.\n" +
                    "2. Trade-Off Logic: Never pick solely on hype; check hidden limits (lock-in, maintenance, failure risk).\n" +
                    "3. Decision Rule: Pick whichever option gives the highest output with the fewest dependencies in a quick 1-day trial."
            AssistantLanguage.HINGLISH ->
                "Ji $userName Sir, **$optA vs $optB** ka logical analysis:\n" +
                    "1. Main Priority Check: Pehle decide karein aapke liye zyada zaroori kya hai — speed, budget, ya long-term reliability.\n" +
                    "2. Hidden Cost & Risk Logic: Jo option kam dependencies aur kam maintenance maange, real-world mein wahi zyada tikta hai.\n" +
                    "3. Smart Verdict: Dono ko ek chhote real task pe 10 min test karein — jo bina error fastest result de, **$optA** ya **$optB** mein se wahi best hai Sir!"
        }
    }

    private fun buildConditionalReasoning(
        premise: String,
        outcome: String,
        userName: String,
        language: AssistantLanguage
    ): String {
        val consequence = if (outcome.isNotBlank()) outcome else "best safe next step choose karna chahiye"
        return when (language) {
            AssistantLanguage.HINDI ->
                "जी $userName सर, यदि स्थिति यह है — \"$premise\":\n" +
                    "• कारण-प्रभाव (Cause → Effect): \"$consequence\" तभी सफल होगा जब कोई छुपी रुकावट (डेटा/परमिशन/समय) न हो।\n" +
                    "• बैकअप प्लान: मुख्य कदम उठाने से पहले एक सुरक्षित बैकअप या रिवर्स विकल्प तैयार रखें।\n" +
                    "• निष्कर्ष: सबसे कम जोखिम वाले रास्ते से शुरू करें और हर स्टेप वेरिफाई करें।"
            AssistantLanguage.ENGLISH ->
                "Logical deduction for $userName Sir — Given \"$premise\":\n" +
                    "• Premise Check: \"$consequence\" holds only if prerequisites and failure bounds are verified.\n" +
                    "• Risk Mitigation: Prepare a reversible fallback before committing to the action.\n" +
                    "• Next Move: Execute the lowest-risk step first, verify the outcome, then scale."
            AssistantLanguage.HINGLISH ->
                "Ji $userName Sir, If-Then logic apply karne par:\n" +
                    "• Condition: \"$premise\"\n" +
                    "• Deduction: \"$consequence\" tabhi smooth chalega jab prerequisites aur edge cases check hon.\n" +
                    "• Safe Action: Pehle chhota reversible test step lein, result verify karein, phir full action execute karein!"
        }
    }

    private fun buildTroubleshootingReasoning(
        query: String,
        userName: String,
        language: AssistantLanguage
    ): String {
        val topic = query.take(75)
        return when (language) {
            AssistantLanguage.HINDI ->
                "जी $userName सर, \"$topic\" की समस्या के लिए स्टेप-बाय-स्टेप रूट-कॉज़ लॉजिक:\n" +
                    "1. इनपुट/परमिशन जाँच: क्या ज़रूरी परमिशन, नेटवर्क या डेटा सही है?\n" +
                    "2. टकराव (Conflict) जाँच: कहीं दो फीचर एक साथ चलकर एक-दूसरे को रोक तो नहीं रहे?\n" +
                    "3. बाइनरी आइसोलेशन: एक बार में सिर्फ एक बदलाव करके टेस्ट करें — असली कारण तुरंत पकड़ में आ जाएगा सर!"
            AssistantLanguage.ENGLISH ->
                "Root-cause debugging logic for $userName Sir on \"$topic\":\n" +
                    "1. Layer 1 (Inputs & Permissions): Verify required permissions, network/offline data, and exact input state.\n" +
                    "2. Layer 2 (Conflict Isolation): Check if two services, listeners, or rules are competing for the same resource.\n" +
                    "3. Layer 3 (Binary Narrowing): Test one isolated variable at a time so the exact failing step surfaces immediately."
            AssistantLanguage.HINGLISH ->
                "Ji $userName Sir, \"$topic\" ke liye root-cause logic:\n" +
                    "1. Layer 1 (Input & Permissions): Check karein ki zaroori permission, internet/offline pack ya state ready hai ya nahi.\n" +
                    "2. Layer 2 (Conflict Check): Dekhein kahin do cheezein ek saath chal kar ek-doosre ko block to nahi kar rahi.\n" +
                    "3. Layer 3 (Isolate & Fix): Ek time par sirf ek cheez test karein — exact root cause turant pakad mein aa jayega Sir!"
        }
    }

    private fun buildGeneralLogicalAnalysis(
        query: String,
        userName: String,
        language: AssistantLanguage
    ): String {
        val cleanTopic = query
            .replace(Regex("""(?iu)\b(goldy|hey goldy|soch\s*ke\s*batao|logic\s+lagao|logically\s+think|batao|please)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', '?', '!')
            .ifBlank { "your decision" }
            .take(80)
        return when (language) {
            AssistantLanguage.HINDI ->
                "जी $userName सर, \"$cleanTopic\" पर गोल्डि की लॉजिकल सोच:\n" +
                    "1. मुख्य लक्ष्य: असली नतीजा क्या चाहिए, बिना किसी अनावश्यक कदम के?\n" +
                    "2. जोखिम बनाम लाभ: कम मेहनत में सबसे ज़्यादा असर (80/20 नियम) देने वाला कदम पहले चुनें।\n" +
                    "3. व्यावहारिक सलाह: पहले छोटा टेस्ट करें, परिणाम मापें, और जो काम करे उसी को ऑटोमेट करें सर!"
            AssistantLanguage.ENGLISH ->
                "Goldy's logical breakdown for $userName Sir on \"$cleanTopic\":\n" +
                    "1. First Principle: Strip away noise and focus strictly on the measurable outcome you want.\n" +
                    "2. 80/20 Leverage: Pick the one action that solves 80% of the problem with minimum complexity.\n" +
                    "3. Edge-Case Check: Avoid irreversible moves until a fast small check proves the assumption."
            AssistantLanguage.HINGLISH ->
                "Ji $userName Sir, \"$cleanTopic\" par Goldy ki logical thinking:\n" +
                    "1. Core Goal Filter: Pehle clear karein ki exact end result kya chahiye, extra steps hata kar.\n" +
                    "2. 80/20 Smart Logic: Wahi ek step pehle lein jo sabse kam effort mein sabse bada impact de.\n" +
                    "3. Edge-Case Check: Bada step lene se pehle ek chhota dry-run verify karein — galti ka chance zero ho jayega Sir!"
        }
    }
}
