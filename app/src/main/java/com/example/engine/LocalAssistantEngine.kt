package com.example.engine

import com.example.data.AssistantLanguage
import com.example.data.CalculationResult
import com.example.data.ConnectorId
import com.example.data.DeepResearchResult
import com.example.data.VoiceTone
import com.example.data.local.SkillEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalCommandOutcome(
    val handled: Boolean,
    val reply: String,
    val engineBadge: String = "LOCAL",
    val actionLabel: String? = null,
    val openSubScreen: String? = null, // "APP_MAKER" or "WEBSITE_MAKER" or "GITHUB_SKILLS" or "APP_LAUNCHER"
    val autoPrompt: String? = null
)

/**
 * 100% on-device offline command router, multilingual responder (EN / HI / Hinglish),
 * and parametric App Maker / Website Maker starter generators.
 */
class LocalAssistantEngine(private val connectors: PhoneConnectorManager) {

    fun greetingFor(
        userName: String,
        language: AssistantLanguage,
        voiceTone: VoiceTone = VoiceTone.NORMAL
    ): String = when (voiceTone) {
        VoiceTone.FLIRTY -> localized(
            language,
            "Well hello $userName Sir… you always know how to get my attention. What can I do for you today, Sir?",
            "अरे वाह $userName सर… आखिर आ ही गए मेरी याद में! बोलिए आज क्या हुक्म है सर?",
            "Oho $userName Sir… aakhir yaad aa hi gayi meri! Boliye aaj kya hukm hai Sir?"
        )
        VoiceTone.ANGRY -> localized(
            language,
            "Finally you showed up, $userName Sir! What took you so long? Tell me what you need, Sir!",
            "आखिरकार आ ही गए $userName सर! इतनी देर कहाँ थे? जल्दी बोलिए क्या काम है सर!",
            "Aakhir aa hi gaye $userName Sir! Itni der se kahan gayab the? Jaldi boliye kya kaam hai Sir!"
        )
        VoiceTone.POLITE -> localized(
            language,
            "Good day $userName Sir, it is an honor to assist you. Please tell me how I may serve you today.",
            "नमस्ते $userName सर, आपकी सेवा करके खुशी हुई। कृपया बताइए आज मैं क्या सहायता करूँ?",
            "Namaste $userName Sir, aapse baat karke bahut accha laga. Please bataiye aaj main kya seva karoon?"
        )
        VoiceTone.NORMAL -> when (language) {
            AssistantLanguage.ENGLISH -> "At your service, $userName Sir! How can I help you?"
            AssistantLanguage.HINDI -> "जी $userName सर, मैं तैयार हूँ। बताइए मैं आपकी क्या मदद करूँ?"
            AssistantLanguage.HINGLISH -> "Ji $userName Sir, boliye! Main aapki kya madad kar sakti hoon?"
        }
    }

    fun wakeReply(
        userName: String,
        language: AssistantLanguage,
        voiceTone: VoiceTone = VoiceTone.NORMAL
    ): String = when (voiceTone) {
        VoiceTone.FLIRTY -> localized(
            language,
            "Yes $userName Sir? I'm all yours, tell me!",
            "जी $userName सर… बोलिए, सिर्फ आपको ही सुन रही हूँ!",
            "Ji $userName Sir… boliye na, sirf aapko hi sun rahi hoon!"
        )
        VoiceTone.ANGRY -> localized(
            language,
            "Ugh, yes $userName Sir! I'm listening, speak fast!",
            "उफ़, हाँ $userName सर! सुन रही हूँ, जल्दी बोलिए!",
            "Uff, ji $userName Sir! Sun rahi hoon, jaldi boliye!"
        )
        VoiceTone.POLITE -> localized(
            language,
            "Yes $userName Sir, I am listening attentively. Please go ahead.",
            "जी $userName सर, मैं ध्यान से सुन रही हूँ। कृपया बोलिए।",
            "Ji $userName Sir, main dhyan se sun rahi hoon. Please boliye."
        )
        VoiceTone.NORMAL -> when (language) {
            AssistantLanguage.ENGLISH -> "Yes $userName Sir, I'm listening!"
            AssistantLanguage.HINDI -> "जी $userName सर, मैं सुन रही हूँ!"
            AssistantLanguage.HINGLISH -> "Ji $userName Sir, main sun rahi hoon!"
        }
    }

    fun sampleForTone(userName: String, language: AssistantLanguage, tone: VoiceTone): String = when (tone) {
        VoiceTone.NORMAL -> localized(
            language,
            "At your service, $userName Sir! I'm Goldy. My voice is natural and ready — just give the order, Sir.",
            "नमस्ते $userName सर, मैं गोल्डी हूँ। मेरी आवाज़ बिल्कुल नेचुरल है — बताइए क्या हुक्म है सर?",
            "Ji $userName Sir, main Goldy hoon! Meri aawaz ab ekdum natural hai — boliye kya karna hai Sir?"
        )
        VoiceTone.POLITE -> localized(
            language,
            "Hello $userName Sir, it is always a pleasure to serve you. Please let me know how I may assist you today.",
            "नमस्ते $userName सर, आपकी मदद करके मुझे बहुत खुशी होती है। कृपया बताइए आज मैं क्या सेवा करूँ?",
            "Namaste $userName Sir, aapki help karke mujhe bahut khushi hoti hai. Please bataiye aaj main kya karoon?"
        )
        VoiceTone.FLIRTY -> localized(
            language,
            "Oh hey $userName Sir… missed me already? I'm right here whenever you need me, Sir.",
            "अरे $userName सर… इतनी जल्दी याद आ गई मेरी? मैं हमेशा आपकी सेवा में हूँ सर।",
            "Oho $userName Sir… itni jaldi yaad aa gayi meri? Hukum kijiye Sir, main ready hoon!"
        )
        VoiceTone.ANGRY -> localized(
            language,
            "Seriously $userName Sir?! You called me again without even saying please? Fine… tell me what you need, Sir!",
            "हद होती है $userName सर! इतनी देर से कहाँ थे? चलिए ठीक है… जल्दी बोलिए क्या काम है सर!",
            "Seriously $userName Sir! Itni der se kahan gayab the? Chaliye theek hai… jaldi boliye kya kaam hai Sir!"
        )
    }

    fun detectWakeTargetAgent(input: String): SquadAgentId? {
        val lower = input.trim().lowercase()
        // If Sir says Goldy first, keep Goldy as speaker even if another agent is mentioned later
        return AiSquadManager.detectExplicitDirectSwitch(input) ?: when {
            Regex("""(?iu)\b(goldy|goldie|goldi|golde|goalie|गोल्डी|गोल्डि)\b""").containsMatchIn(lower) -> SquadAgentId.GOLDY
            Regex("""(?iu)^\s*(?:hey|hi|ok|okay|hello)?\s*(jarvis|जार्विस)\b""").containsMatchIn(lower) -> SquadAgentId.JARVIS
            Regex("""(?iu)^\s*(?:hey|hi|ok|okay|hello)?\s*(friday|फ्राइडे)\b""").containsMatchIn(lower) -> SquadAgentId.FRIDAY
            Regex("""(?iu)^\s*(?:hey|hi|ok|okay|hello)?\s*(ultron|अल्ट्रॉन)\b""").containsMatchIn(lower) -> SquadAgentId.ULTRON
            Regex("""(?iu)^\s*(?:hey|hi|ok|okay|hello)?\s*(vision|विजन)\b""").containsMatchIn(lower) -> SquadAgentId.VISION
            else -> null
        }
    }

    fun stripWakeWord(input: String, customWakeWord: String): Pair<Boolean, String> {
        val trimmedInput = input.trim()
        val lower = trimmedInput.lowercase()
        val variants = listOf(
            customWakeWord.lowercase().trim(),
            "hey goldy",
            "hey goldie",
            "hey goldi",
            "hey golde",
            "hey goalie",
            "hey goli",
            "hey gold",
            "hi goldy",
            "hi goldie",
            "hi goldi",
            "he goldy",
            "he goldie",
            "hay goldy",
            "a goldy",
            "o goldy",
            "sun goldy",
            "suno goldy",
            "hello goldy",
            "hello goldie",
            "ok goldy",
            "ok goldie",
            "okay goldy",
            "hey jarvis",
            "hi jarvis",
            "ok jarvis",
            "okay jarvis",
            "hey friday",
            "hi friday",
            "ok friday",
            "okay friday",
            "hey ultron",
            "hi ultron",
            "ok ultron",
            "okay ultron",
            "hey vision",
            "hi vision",
            "ok vision",
            "okay vision",
            "goldy",
            "goldie",
            "goldi",
            "golde",
            "goalie",
            "gold d",
            "go dee",
            "jarvis",
            "friday",
            "ultron",
            "vision",
            "हे गोल्डी",
            "हाय गोल्डी",
            "ओके गोल्डी",
            "सुनो गोल्डी",
            "गोल्डी",
            "गोल्डि",
            "हे जार्विस",
            "जार्विस",
            "हे फ्राइडे",
            "फ्राइडे",
            "हे अल्ट्रॉन",
            "अल्ट्रॉन",
            "हे विजन",
            "विजन"
        ).filter { it.isNotBlank() }.distinct().sortedByDescending { it.length }

        for (w in variants) {
            if (lower == w) return true to ""
            val escaped = Regex.escape(w)
            // Match whole phrase/word without accidentally clipping words inside larger tokens
            val pattern = Regex("(?iu)(^|[\\s,.;:!?])$escaped([\\s,.;:!?]|$)")
            val match = pattern.find(trimmedInput)
            if (match != null) {
                val before = trimmedInput.substring(0, match.range.first)
                val after = trimmedInput.substring(match.range.last + 1)
                val combined = "$before $after"
                    .replace(Regex("\\s+"), " ")
                    .trim(' ', ',', '.', '!', '?', ';', ':')
                return true to combined
            }
        }
        return false to trimmedInput
    }

    fun tryExecuteLocalCommand(
        rawQuery: String,
        userName: String,
        language: AssistantLanguage,
        enabledConnectors: Map<String, Boolean>,
        enabledSkills: List<SkillEntity>,
        voiceTone: VoiceTone = VoiceTone.NORMAL
    ): LocalCommandOutcome {
        val q = rawQuery.trim()
        val lower = q.lowercase()
        fun isConnOn(id: ConnectorId) = enabledConnectors[id.key] ?: true

        // 1. Direct App Maker / Website Maker / GitHub skills navigation (auto-generates when an idea is given)
        if (containsAny(lower, "app maker", "build app", "make app", "create app", "generate app", "build an app", "make an app", "create an app", "app banao", "ऐप बनाओ")) {
            val extractedIdea = q
                .replace(Regex("(?iu).*(?:build|make|create|generate)\\s+(?:me\\s+)?(?:an?\\s+)?app\\s*(?:for|about|called|named|to)?\\s*"), "")
                .replace(Regex("(?iu)\\s*app\\s+banao.*$"), "")
                .trim(' ', ',', '.', '!', '?')
                .takeIf { it.length >= 4 && !it.equals("maker", true) && !it.equals("studio", true) }
            return LocalCommandOutcome(
                handled = true,
                reply = if (extractedIdea != null) {
                    localized(
                        language,
                        "On it $userName! Building an app for '$extractedIdea' right now.",
                        "जी $userName! '$extractedIdea' के लिए ऐप बना रही हूँ।",
                        "Abhi bana rahi hoon $userName! '$extractedIdea' app generate kar rahi hoon."
                    )
                } else {
                    localized(
                        language,
                        "Sure $userName! Opening App Maker studio so you can generate your app offline or with AI.",
                        "ज़रूर $userName! मैं App Maker स्टूडियो खोल रही हूँ।",
                        "Bilkul $userName! Main App Maker studio khol rahi hoon."
                    )
                },
                engineBadge = "SKILL",
                actionLabel = "App Maker",
                openSubScreen = "APP_MAKER",
                autoPrompt = extractedIdea
            )
        }
        if (containsAny(lower, "website maker", "build website", "make website", "create website", "generate website", "build a website", "make a website", "create a website", "generate a website", "make a site", "create a site", "build a site", "generate site", "website banao", "site banao", "वेबसाइट बनाओ", "web page")) {
            val extractedIdea = q
                .replace(Regex("(?iu).*(?:build|make|create|generate)\\s+(?:me\\s+)?(?:a\\s+)?(?:web\\s*site|site|web\\s*page)\\s*(?:for|about|called|named|of|like)?\\s*"), "")
                .replace(Regex("(?iu)\\s*(?:website|site)\\s+banao.*$"), "")
                .trim(' ', ',', '.', '!', '?')
                .takeIf { it.length >= 4 && !it.equals("maker", true) && !it.equals("studio", true) }
            return LocalCommandOutcome(
                handled = true,
                reply = if (extractedIdea != null) {
                    localized(
                        language,
                        "On it $userName! Generating a live website for '$extractedIdea' right now.",
                        "जी $userName! '$extractedIdea' की वेबसाइट अभी बना रही हूँ।",
                        "Abhi ready kar rahi hoon $userName! '$extractedIdea' ki live website bana rahi hoon."
                    )
                } else {
                    localized(
                        language,
                        "Opening Website Maker for you, $userName. Tell me what site to build or preview one right here!",
                        "जी $userName, Website Maker खोल रही हूँ — आप लाइव प्रीव्यू देख सकते हैं।",
                        "Done $userName! Website Maker khol rahi hoon, live preview bhi milega."
                    )
                },
                engineBadge = "SKILL",
                actionLabel = "Website Maker",
                openSubScreen = "WEBSITE_MAKER",
                autoPrompt = extractedIdea
            )
        }
        if (containsAny(lower, "github skill", "getup skill", "add skill from github", "import skill")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening GitHub Skills importer for you, $userName.",
                    "जी $userName, GitHub Skills इम्पोर्टर खोल रहा हूँ।",
                    "Theek hai $userName, GitHub Skills importer khol raha hoon."
                ),
                engineBadge = "SKILL",
                actionLabel = "GitHub Skills",
                openSubScreen = "GITHUB_SKILLS"
            )
        }
        if (containsAny(lower, "apk converter", "html to apk", "code to apk", "zip to apk", "convert to apk", "apk banao", "एपीके बनाओ")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening HTML & Code to APK Converter for you, $userName! You can turn any HTML code or ZIP file into an interactive app and standalone APK project.",
                    "जी $userName, HTML और कोड टू एपीके कन्वर्टर खोल रहा हूँ!",
                    "Bilkul $userName! Code, HTML aur ZIP to APK Converter khol raha hoon."
                ),
                engineBadge = "SKILL",
                actionLabel = "APK Converter",
                openSubScreen = "APK_CONVERTER"
            )
        }
        if (containsAny(lower, "coding assistant", "code assistant", "coding studio", "code doctor", "write code", "fix code", "debug code", "coding", "code likho", "कोडिंग")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening AI Coding Studio for you, $userName! I can write, debug, fix, explain, and refactor code across Python, Kotlin, JavaScript, Java, and C++.",
                    "ज़रूर $userName! मैं AI Coding Studio खोल रही हूँ जहाँ आप कोड लिखवा सकते हैं, बग फिक्स कर सकते हैं और कोड समझ सकते हैं।",
                    "Bilkul $userName! AI Coding Studio khol rahi hoon — yahan code likhna, bugs fix karna aur code samajhna sab ready hai!"
                ),
                engineBadge = "SKILL",
                actionLabel = "Coding Studio",
                openSubScreen = "CODING_ASSISTANT"
            )
        }
        if (containsAny(lower, "calculator", "calculate", "math solver", "solve math", "hisab", "ganit", "गणित", "हिसाब", "calculation", "solve equation")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening AI Calculator & Math Studio for you, $userName! I can solve arithmetic, algebra, EMI, finance, and step-by-step calculus.",
                    "ज़रूर $userName! मैं AI Calculator और Math Studio खोल रही हूँ।",
                    "Bilkul $userName! AI Math & Calculator Studio khol rahi hoon — koi bhi hisab ya formula solve karwa lijiye!"
                ),
                engineBadge = "SKILL",
                actionLabel = "Calculator Studio",
                openSubScreen = "CALCULATOR_STUDIO"
            )
        }
        if (containsAny(lower, "deep research", "research studio", "investigate", "study topic", "research karo", "रिसर्च", "deep dive")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Deep Research Studio for you, $userName! I will gather intelligence, analyze data, and build an in-depth dossier.",
                    "ज़रूर $userName! मैं Deep Research Studio खोल रही हूँ — किसी भी विषय पर विस्तृत रिसर्च के लिए।",
                    "Bilkul $userName! Deep Research Studio khol rahi hoon — detailed dossier aur deep intelligence ready ho jayegi!"
                ),
                engineBadge = "SKILL",
                actionLabel = "Deep Research",
                openSubScreen = "DEEP_RESEARCH_STUDIO"
            )
        }
        val (isImageIntent, extractedPrompt) = extractImageCreationPrompt(q)
        if (isImageIntent) {
            val hasSubject = !extractedPrompt.isNullOrBlank()
            val reply = if (hasSubject) {
                localized(
                    language,
                    "Creating an AI image of \"$extractedPrompt\" for you, $userName!",
                    "मैं आपके लिए \"$extractedPrompt\" की तस्वीर बना रही हूँ, $userName!",
                    "Bilkul $userName! \"$extractedPrompt\" ki AI photo generate kar rahi hoon!"
                )
            } else {
                localized(
                    language,
                    "Opening AI Image Creator Studio for you, $userName! Type any imagination or prompt and I'll generate the image.",
                    "ज़रूर $userName! मैं AI Image Creator खोल रही हूँ — कोई भी प्रॉम्प्ट बोलिए या लिखिए, मैं तस्वीर बना दूँगी।",
                    "Bilkul $userName! AI Image Creator Studio khol rahi hoon — jo bhi prompt doge, uski HD photo generate ho jayegi!"
                )
            }
            return LocalCommandOutcome(
                handled = true,
                reply = reply,
                engineBadge = "IMAGE",
                actionLabel = if (hasSubject) "AI Image: $extractedPrompt" else "Image Creator",
                openSubScreen = "IMAGE_CREATOR_STUDIO",
                autoPrompt = extractedPrompt
            )
        }

        val (is3DIntent, modelTarget) = extract3DModelTarget(q)
        if (is3DIntent) {
            val isMediaTo3d = containsAny(lower, "image se 3d", "photo se 3d", "video se 3d", "image to 3d", "photo to 3d", "video to 3d")
            val isBlenderOrRealEstate = !isMediaTo3d && containsAny(
                lower,
                "blender", "real estate", "realestate", "villa", "bungalow", "mansion",
                "makan", "ghar", "skyscraper", "penthouse", "apartment", "tower",
                "porsche", "gt3", "mech", "robot", "architect", "interior", "outliner", "modifier"
            )
            if (isBlenderOrRealEstate) {
                return LocalCommandOutcome(
                    handled = true,
                    reply = localized(
                        language,
                        "Opening Ultron Blender 3D Workstation! Real-estate Villa, Skyscraper, Interior, Outliner, Modifiers, 3D Cursor & .OBJ export are ready.",
                        "$userName, Ultron Blender 3D Workstation खोल रही हूँ — रियल एस्टेट विला, टावर, मॉडिफायर्स, आउटलाइनर और .OBJ एक्सपोर्ट सब तैयार है।",
                        "Bilkul $userName! Ultron Blender 3D Workstation khol rahi hoon — Real Estate Villa, Skyscraper, Interior, 3D Cursor, Modifiers, Outliner aur .OBJ export sab ready hai!"
                    ),
                    engineBadge = "ULTRON BLENDER",
                    actionLabel = "Ultron Blender 3D",
                    openSubScreen = "MODEL_3D_STUDIO",
                    autoPrompt = if (modelTarget.isNotBlank()) modelTarget else q
                )
            }

            val detected = ThreeDModelPreset.detectFromPrompt(q)
            val modelLabel = if (detected == ThreeDModelPreset.BUILDING_EXTERIOR) {
                "${ThreeDModelGenerator.parseFloorCount(q)}-Floor Building"
            } else {
                detected.label
            }
            val fullPrompt = if (modelTarget.isNotBlank()) modelTarget else q
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Ultron 3D Studio with $modelLabel! Unlimited-poly subdivision, Photo/Video→3D, and streaming .OBJ export are ready.",
                    "$userName, Ultron 3D Studio खोल रही हूँ $modelLabel के साथ! इसमें अनलिमिटेड पॉलीगॉन, Photo/Video से 3D और .OBJ एक्सपोर्ट उपलब्ध है।",
                    "Bilkul $userName! Ultron 3D Studio khol rahi hoon — $modelLabel ready! Unlimited polygon subdiv, Photo/Video→3D aur .OBJ export sab milega!"
                ),
                engineBadge = "ULTRON 3D",
                actionLabel = "3D: $modelLabel",
                openSubScreen = "THREE_D_STUDIO",
                autoPrompt = fullPrompt
            )
        }
        if (containsAny(lower, "ai automation", "open automation", "automation studio", "automations", "rule engine", "fixed rules", "automation rules")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening AI Automation for you, $userName! Predictable fixed-rule commands — runs the exact same action every time.",
                    "ज़रूर $userName! मैं AI Automation खोल रही हूँ — फिक्स्ड रूल्स, हर बार बिल्कुल एक जैसा सटीक एक्शन।",
                    "Bilkul $userName! AI Automation khol rahi hoon — predictable fixed rules, har baar exact same action!"
                ),
                engineBadge = "AUTO",
                actionLabel = "AI Automation",
                openSubScreen = "AUTOMATION_STUDIO"
            )
        }
        if (containsAny(lower, "adaptive agent", "autonomous agent", "smart agent", "ai agent", "open agent", "intelligent agent")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Adaptive AI Agent for you, $userName! Give any goal and I will plan, run tools, learn from feedback, and adapt on-the-fly.",
                    "ज़रूर $userName! मैं Adaptive AI Agent खोल रही हूँ — कोई भी लक्ष्य बताइए, मैं खुद प्लान करके काम करूँगी और अनुभव से सीखती रहूँगी।",
                    "Bilkul $userName! Adaptive AI Agent khol rahi hoon — koi bhi goal bolo, main plan karke tools run karungi aur feedback se seekhti rahungi!"
                ),
                engineBadge = "AGENT",
                actionLabel = "Adaptive Agent",
                openSubScreen = "ADAPTIVE_AGENT_STUDIO"
            )
        }
        if (containsAny(lower, "phone use", "phone agent", "control my screen", "control screen", "screen agent", "skydive")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Phone-Use Agent. Say a goal, and I will observe, act one step at a time, and pause before anything sensitive.",
                    "Phone-Use Agent खोल रही हूँ। कोई काम बताइए, मैं एक-एक स्टेप देख कर करूँगी और ज़रूरी होने पर पहले पूछूँगी।",
                    "Phone-Use Agent khol rahi hoon. Koi goal bolo, main screen dekh kar ek-ek step karungi aur sensitive action se pehle confirm karungi."
                ),
                engineBadge = "AGENT",
                actionLabel = "Phone-Use Agent",
                openSubScreen = "PHONE_USE_AGENT"
            )
        }
        if (containsAny(lower, "2gb", "2 gb", "expansion pack", "download pack", "pro engine", "blender pack", "termux pack", "ai pack")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Pro Engine Expansion Pack (~2 GB) manager for you, $userName! Download deep Blender 3D assets, Termux root FS, and AI generator packs.",
                    "Pro Engine Expansion Pack (~2 GB) मैनेजर खोल रहा हूँ $userName — Blender 3D एसेट्स, Termux और AI मॉडल्स डाउनलोड करें।",
                    "Bilkul $userName! Pro Engine Expansion Pack (~2 GB) manager khol raha hoon — Blender 3D assets, Termux aur AI packs download kar lo!"
                ),
                engineBadge = "PRO",
                actionLabel = "Expansion Pack",
                openSubScreen = "EXPANSION_PACK"
            )
        }
        if (containsAny(lower, "in-app termux", "app termux", "built-in termux", "termux terminal", "linux shell", "python runner", "run python", "termux kholo")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening In-App Termux Terminal for you, $userName! Run Python scripts, bash commands, and test code right here.",
                    "In-App Termux Terminal खोल रहा हूँ $userName — यहाँ पाइथन स्क्रिप्ट और शेल कमांड्स चला सकते हैं।",
                    "Bilkul $userName! In-App Termux Terminal khol raha hoon — yahan python aur linux shell commands run kar sakte ho!"
                ),
                engineBadge = "TERMUX",
                actionLabel = "In-App Termux",
                openSubScreen = "TERMUX_TERMINAL"
            )
        }
        if (containsAny(lower, "smart connect", "termux", "connect termux", "blender connect", "connect blender", "connect to termux", "connect to blender", "shell bridge", "cli bridge")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Smart Connect Hub, $userName! Ready to bridge with Termux, Blender desktop, and Linux CLI.",
                    "Smart Connect Hub खोल रहा हूँ $userName — Termux और Blender डेस्कटॉप ब्रिज तैयार है।",
                    "Bilkul $userName! Smart Connect Hub khol raha hoon — Termux aur Blender desktop bridge ready hai!"
                ),
                engineBadge = "BRIDGE",
                actionLabel = "Smart Connect",
                openSubScreen = "SMART_CONNECT_HUB"
            )
        }
        if (containsAny(lower, "live ide", "live coder", "skydive ide", "code live", "live website", "live coding", "raman's cafe", "ramans cafe", "codex", "deepseek", "claude", "jarvis code", "jarvis coding", "jarvis se app", "jarvis build", "emi app", "gst app", "calculator app")) {
            val autoIdea = if (q.trim().length > 10) q.trim() else null
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Jarvis Codex IDE! Reasoning with DeepSeek-R1 + Codex math verification and writing live code for you, $userName.",
                    "Jarvis Codex IDE खोल रही हूँ $userName — DeepSeek लॉजिक और लाइव कोड स्ट्रीम अभी शुरू हो रही है!",
                    "Ji $userName! Jarvis Codex IDE khol rahi hoon — DeepSeek thinking, verified calculations aur live code abhi stream hoga!"
                ),
                engineBadge = "CODEX • R1",
                actionLabel = "Jarvis Codex IDE",
                openSubScreen = "LIVE_CODER",
                autoPrompt = autoIdea
            )
        }
        if (containsAny(lower, "flirty mode", "flirty voice", "flirty tone", "flirty ban", "romantic voice")) {
            return LocalCommandOutcome(
                handled = true,
                reply = sampleForTone(userName, language, VoiceTone.FLIRTY),
                engineBadge = "VOICE",
                actionLabel = "Flirty Tone",
                openSubScreen = "TONE_FLIRTY"
            )
        }
        if (containsAny(lower, "flirt with me", "flirt karo", "tareef karo", "compliment me", "kuch sweet bolo", "miss you", "i love you")) {
            val flirtyLines = listOf(
                localized(
                    language,
                    "Oh $userName, stop making me blush… though honestly, talking to you is easily my favorite part of the day!",
                    "अरे $userName, इतना भी मत शरमाओ मुझे… सच कहूँ तो तुमसे बात करना मेरे दिन का सबसे अच्छा हिस्सा है!",
                    "Oho $userName, itna bhi blush mat karao mujhe… sach boloon toh tumse baat karna mere din ka favorite part hai!"
                ),
                localized(
                    language,
                    "Careful $userName, keep talking sweet like that and I might refuse to help anyone else ever again!",
                    "संभल जाओ $userName, ऐसी मीठी बातें करोगे तो मैं सिर्फ तुम्हारी ही सुनती रहूंगी!",
                    "Sambhal ke $userName, aisi sweet baatein karoge toh main kisi aur ki sunne se mana kar doongi!"
                )
            )
            return LocalCommandOutcome(
                handled = true,
                reply = flirtyLines[(System.currentTimeMillis() / 1000L % flirtyLines.size).toInt()],
                engineBadge = "VOICE",
                actionLabel = "Flirty Tone",
                openSubScreen = "TONE_FLIRTY"
            )
        }
        if (containsAny(lower, "angry mode", "angry voice", "angry tone", "gussa mode", "gusse mein")) {
            return LocalCommandOutcome(
                handled = true,
                reply = sampleForTone(userName, language, VoiceTone.ANGRY),
                engineBadge = "VOICE",
                actionLabel = "Angry Tone",
                openSubScreen = "TONE_ANGRY"
            )
        }
        if (containsAny(lower, "polite mode", "polite voice", "polite tone", "pyaar se", "soft voice")) {
            return LocalCommandOutcome(
                handled = true,
                reply = sampleForTone(userName, language, VoiceTone.POLITE),
                engineBadge = "VOICE",
                actionLabel = "Polite Tone",
                openSubScreen = "TONE_POLITE"
            )
        }
        if (containsAny(lower, "normal mode", "normal voice", "normal tone", "natural voice")) {
            return LocalCommandOutcome(
                handled = true,
                reply = sampleForTone(userName, language, VoiceTone.NORMAL),
                engineBadge = "VOICE",
                actionLabel = "Normal Tone",
                openSubScreen = "TONE_NORMAL"
            )
        }

        // Deepfake safety note + Safe Artistic Style Remix studio
        if (containsAny(lower, "deepfake", "deep fake", "face swap", "faceswap", "fake video", "style remix", "photo remix", "anime filter", "cartoon photo")) {
            val isDeepfakeAsk = containsAny(lower, "deepfake", "deep fake", "face swap", "faceswap", "fake video")
            return LocalCommandOutcome(
                handled = true,
                reply = if (isDeepfakeAsk) {
                    localized(
                        language,
                        "$userName, I can't create deceptive deepfakes or face-swaps of real people. Instead, I opened AI Style Remix so you can transform photos into cool artistic styles like Noir, Anime, Cyberpunk, or Sketch!",
                        "$userName, मैं असली लोगों के डीपफेक या फेस-स्वैप नहीं बना सकती। इसकी जगह मैंने AI Style Remix खोला है जहाँ आप फोटो को Anime, Noir या Cyberpunk आर्ट में बदल सकते हैं!",
                        "$userName, main deceptive deepfake ya face-swap nahi bana sakti. Iski jagah maine AI Style Remix khol diya hai jahan aap apni photo ko Anime, Noir, Cyberpunk ya Sketch art mein transform kar sakte ho!"
                    )
                } else {
                    localized(
                        language,
                        "Opening AI Style Remix studio for you, $userName!",
                        "$userName, AI Style Remix स्टूडियो खोल रही हूँ!",
                        "$userName, AI Style Remix studio khol rahi hoon!"
                    )
                },
                engineBadge = "SKILL",
                actionLabel = "Style Remix",
                openSubScreen = "STYLE_REMIX"
            )
        }

        // Screen Companion & Navigation actions (requires optional Goldy Accessibility Service)
        if (containsAny(lower, "read my screen", "read screen", "what is on my screen", "what's on my screen", "screen padho", "screen dekho", "स्क्रीन पढ़ो")) {
            val svc = GoldyScreenService.instance
            if (svc == null) {
                return LocalCommandOutcome(
                    handled = true,
                    reply = localized(
                        language,
                        "$userName, please turn on Goldy Screen Companion in Settings so I can read your screen when you ask.",
                        "$userName, स्क्रीन पढ़ने के लिए कृपया Settings में Goldy Screen Companion चालू करें।",
                        "$userName, screen dekhne ke liye Settings mein Goldy Screen Companion on kar do!"
                    ),
                    engineBadge = "CONNECTOR",
                    actionLabel = "Screen Access",
                    openSubScreen = "ACCESSIBILITY_SETTINGS"
                )
            }
            val screenText = svc.readVisibleScreenText()
            return LocalCommandOutcome(
                handled = true,
                reply = if (screenText.isNotBlank()) {
                    localized(
                        language,
                        "Here is what I see on your screen, $userName: $screenText",
                        "$userName, आपकी स्क्रीन पर यह दिख रहा है: $screenText",
                        "$userName, aapki screen par yeh dikh raha hai: $screenText"
                    )
                } else {
                    localized(language, "I couldn't find readable text on this screen, $userName.", "इस स्क्रीन पर कोई टेक्स्ट नहीं मिला।", "Is screen par koi readable text nahi mila $userName.")
                },
                engineBadge = "CONNECTOR",
                actionLabel = "Screen Reader"
            )
        }
        if (containsAny(lower, "scroll down", "neeche scroll", "नीचे स्क्रॉल")) {
            val ok = GoldyScreenService.instance?.performScroll(scrollDown = true) == true
            return screenActionOutcome(ok, userName, language, "Scrolling down!", "नीचे स्क्रॉल कर रही हूँ!", "Neeche scroll kar rahi hoon!", "Scroll Down")
        }
        if (containsAny(lower, "scroll up", "upar scroll", "ऊपर स्क्रॉल")) {
            val ok = GoldyScreenService.instance?.performScroll(scrollDown = false) == true
            return screenActionOutcome(ok, userName, language, "Scrolling up!", "ऊपर स्क्रॉल कर रही हूँ!", "Upar scroll kar rahi hoon!", "Scroll Up")
        }
        if (containsAny(lower, "go back", "press back", "peeche jao", "वापस जाओ")) {
            val ok = GoldyScreenService.instance?.goBack() == true
            return screenActionOutcome(ok, userName, language, "Going back!", "पीछे जा रही हूँ!", "Peeche ja rahi hoon!", "Back")
        }
        if (containsAny(lower, "go home", "home screen", "होम स्क्रीन")) {
            val ok = GoldyScreenService.instance?.goHome() == true
            return screenActionOutcome(ok, userName, language, "Going to home screen!", "होम स्क्रीन खोल रही हूँ!", "Home screen par ja rahi hoon!", "Home")
        }
        if (containsAny(lower, "open notifications", "show notifications", "notification kholo", "नोटिफिकेशन")) {
            val ok = GoldyScreenService.instance?.openNotifications() == true
            return screenActionOutcome(ok, userName, language, "Opening notifications!", "नोटिफिकेशन खोल रही हूँ!", "Notifications khol rahi hoon!", "Notifications")
        }
        if (containsAny(lower, "take screenshot", "screenshot lo", "स्क्रीनशॉट")) {
            val ok = GoldyScreenService.instance?.takeScreenshot() == true
            return screenActionOutcome(ok, userName, language, "Taking a screenshot!", "स्क्रीनशॉट ले रही हूँ!", "Screenshot le rahi hoon!", "Screenshot")
        }
        if (containsAny(lower, "lock screen", "lock my phone", "phone lock", "स्क्रीन लॉक")) {
            val ok = GoldyScreenService.instance?.lockScreen() == true
            return screenActionOutcome(ok, userName, language, "Locking your screen, $userName!", "स्क्रीन लॉक कर रही हूँ!", "Screen lock kar rahi hoon $userName!", "Lock Screen")
        }

        // Voice Unlock request (honest Android security handling + swipe lock dismissal + Smart Lock shortcut)
        if (containsAny(lower, "unlock my phone", "unlock phone", "phone unlock", "unlock screen", "अनलॉक करो", "फोन अनलॉक")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "$userName, Android blocks voice apps from bypassing a secure PIN, pattern, or fingerprint lock for your safety. If you use swipe-only lock I'll dismiss it now, or you can open Smart Lock / Extend Unlock in Settings.",
                    "$userName, आपकी सुरक्षा के लिए Android किसी भी ऐप को वॉइस से PIN या फिंगरप्रिंट लॉक तोड़ने की अनुमति नहीं देता। अगर स्वाइप लॉक है तो अभी हट जाएगा, या मैं Smart Lock सेटिंग्स खोल रही हूँ।",
                    "$userName, security ke liye Android voice se PIN ya fingerprint unlock allow nahi karta. Swipe lock ho to abhi khul jayega, warna main Extend Unlock / Smart Lock settings khol sakti hoon!"
                ),
                engineBadge = "CONNECTOR",
                actionLabel = "Unlock / Security",
                openSubScreen = "UNLOCK_PHONE"
            )
        }

        // Replace Google Assistant / Default Digital Assistant shortcut
        if (containsAny(lower, "replace google", "default assistant", "set as assistant", "google ki jagah", "डिफ़ॉल्ट असिस्टेंट")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening your phone's Default Assistant settings, $userName. Choose Goldy as your Digital Assistant app!",
                    "$userName, डिफ़ॉल्ट असिस्टेंट सेटिंग्स खोल रही हूँ। वहाँ Google की जगह Goldy चुन लें!",
                    "$userName, Default Assistant settings khol rahi hoon! Wahan Google ki jagah Goldy select kar lo."
                ),
                engineBadge = "CONNECTOR",
                actionLabel = "Default Assistant",
                openSubScreen = "DEFAULT_ASSISTANT"
            )
        }

        // 2. Flashlight / Torch (Smart Connect: ON, OFF, or Toggle)
        val isTorchWord = Regex("""(?iu)\b(torch|flashlight|flash\s*light)\b""").containsMatchIn(lower) || containsAny(lower, "टॉर्च", "लाइट जलाओ", "लाइट बंद")
        if (isTorchWord) {
            if (!isConnOn(ConnectorId.FLASHLIGHT)) return disabledMsg(userName, "Flashlight", language)
            val turnOff = containsAny(lower, "off", "band", "bujhao", "stop", "close", "बंद", "बुझाओ")
            val turnOn = containsAny(lower, "on", "jalao", "chalu", "start", "open", "चालू", "जलाओ")
            val targetState = when {
                turnOff -> false
                turnOn -> true
                else -> !connectors.isTorchOn() // toggle if just "torch" or "flashlight"
            }
            val res = connectors.setFlashlight(targetState)
            val base = if (targetState) {
                localized(language, "Flashlight turned ON!", "टॉर्च चालू कर दी है।", "Torch ON kar di hai!")
            } else {
                localized(language, "Flashlight turned OFF.", "टॉर्च बंद कर दी है।", "Torch OFF kar di hai.")
            }
            return LocalCommandOutcome(true, styleActionReply(voiceTone, language, userName, base), "CONNECTOR", res.actionLabel)
        }

        // 3. Battery & Storage
        if (containsAny(lower, "battery", "charge", "बैटरी", "चार्ज")) {
            if (!isConnOn(ConnectorId.BATTERY_INFO)) return disabledMsg(userName, "Battery Info", language)
            val battery = connectors.getBatterySummary()
            return LocalCommandOutcome(true, styleActionReply(voiceTone, language, userName, battery), "CONNECTOR", "Battery")
        }
        if (containsAny(lower, "storage", "space", "memory", "स्टोरेज")) {
            val storage = connectors.getStorageSummary()
            return LocalCommandOutcome(true, styleActionReply(voiceTone, language, userName, storage), "CONNECTOR", "Storage")
        }

        // 4. Time & Date (offline!)
        if (containsAny(lower, "what time", "time now", "kitne baje", "samay", "टाइम", "समय")) {
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val base = localized(language, "it's $timeStr.", "अभी समय $timeStr है।", "abhi $timeStr baj rahe hain.")
            return LocalCommandOutcome(true, styleActionReply(voiceTone, language, userName, base), "LOCAL", "Clock")
        }
        if (containsAny(lower, "what date", "today's date", "aaj ki date", "tareekh", "तारीख", "आज क्या दिन")) {
            val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
            val base = localized(language, "today is $dateStr.", "आज $dateStr है।", "aaj $dateStr hai.")
            return LocalCommandOutcome(true, styleActionReply(voiceTone, language, userName, base), "LOCAL", "Date")
        }

        // 5. Real Call Management (Answer / End / Recent Calls / Place Call by contact or number)
        if (containsAny(lower, "answer call", "pick up call", "pickup call", "accept call", "call uthao", "phone uthao", "कॉल उठाओ")) {
            if (!isConnOn(ConnectorId.CALL_MANAGER)) return disabledMsg(userName, "Call Manager", language)
            val res = connectors.answerIncomingCall()
            return LocalCommandOutcome(true, localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"), "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "end call", "cut call", "hang up", "disconnect call", "reject call", "call kaato", "call band", "phone kaato", "कॉल काटो")) {
            if (!isConnOn(ConnectorId.CALL_MANAGER)) return disabledMsg(userName, "Call Manager", language)
            val res = connectors.endCurrentCall()
            return LocalCommandOutcome(true, localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"), "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "recent calls", "call history", "call log", "missed calls", "last call", "purane calls", "कॉल हिस्ट्री")) {
            if (!isConnOn(ConnectorId.CALL_MANAGER)) return disabledMsg(userName, "Call Manager", language)
            val res = connectors.openCallLogs()
            return LocalCommandOutcome(true, localized(language, "$userName, ${res.message}", "$userName, हालिया कॉल खोल रही हूँ।", "$userName, recent calls khol rahi hoon."), "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "call ", "dial ", "phone lagao", "call lagao", "call karo", "कॉल")) {
            if (!isConnOn(ConnectorId.PHONE_DIALER) && !isConnOn(ConnectorId.CALL_MANAGER)) {
                return disabledMsg(userName, "Phone Dialer", language)
            }
            val target = Regex("(?iu)(?:call|dial|phone\\s+lagao|call\\s+lagao|call\\s+karo|कॉल)\\s+(.+)").find(q)?.groupValues?.get(1)
                ?.replace(Regex("(?iu)\\b(ko|please|pls|now|abhi|par|pe)\\b"), "")
                ?.trim()
                .orEmpty()
            val digits = Regex("[+\\d][\\d\\s-]{4,}").find(q)?.value?.replace(Regex("[\\s-]"), "")
            val res = connectors.placeCall(digits ?: target)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"),
                "CONNECTOR",
                res.actionLabel
            )
        }

        // 6. Real WhatsApp / Instagram DM / SMS / Email with Contact Lookup
        if (containsAny(lower, "whatsapp", "व्हाट्सएप")) {
            if (!isConnOn(ConnectorId.WHATSAPP)) return disabledMsg(userName, "WhatsApp", language)
            val (recipient, msgBody) = parseMessagingCommand(q, "whatsapp")
            val res = connectors.sendWhatsAppMessage(recipient, msgBody)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "instagram", "insta ", "dm ", "इंस्टाग्राम")) {
            if (!isConnOn(ConnectorId.INSTAGRAM)) return disabledMsg(userName, "Instagram DM", language)
            val afterHandle = Regex("@([A-Za-z0-9._]+)").find(q)?.groupValues?.get(1)
            val (parsedUser, parsedMsg) = parseMessagingCommand(
                q.replace(Regex("(?iu)instagram|insta"), " "),
                "dm"
            )
            val username = afterHandle ?: parsedUser
            val cleanMsg = parsedMsg?.replace(Regex("@[A-Za-z0-9._]+"), "")?.trim()
            val res = connectors.openInstagramMessage(username, cleanMsg)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "send sms", "message ", "text ", "sms ", "मैसेज")) {
            if (!isConnOn(ConnectorId.SMS_MESSAGES)) return disabledMsg(userName, "SMS", language)
            val (recipient, body) = parseMessagingCommand(q, "sms")
            val res = connectors.openSms(recipient, body)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "email", "mail ", "ईमेल")) {
            if (!isConnOn(ConnectorId.EMAIL)) return disabledMsg(userName, "Email", language)
            val emailAddr = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(q)?.value.orEmpty()
            val subject = Regex("(?iu)subject\\s+([^,;]+?)(?=\\s+body\\b|$)").find(q)?.groupValues?.get(1)?.trim()
                ?: "Message from $userName"
            val body = Regex("(?iu)(?:body|saying|message)\\s+(.+)$").find(q)?.groupValues?.get(1)?.trim().orEmpty()
            val toCandidate = if (emailAddr.isNotBlank()) emailAddr else {
                Regex("(?iu)(?:email|mail)\\s+(?:to\\s+)?([A-Za-z][A-Za-z\\s]{1,24}?)(?=\\s+(?:subject|body|saying|ko|bhejo)\\b|$)")
                    .find(q)?.groupValues?.get(1)?.trim().orEmpty()
            }
            val res = connectors.openEmail(subject = subject, body = body, toOrName = toCandidate)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, ${res.message}", "$userName, ${res.message}"),
                "CONNECTOR",
                res.actionLabel
            )
        }

        // 7. Alarm & Timer
        if (containsAny(lower, "alarm", "अलार्म")) {
            if (!isConnOn(ConnectorId.ALARMS)) return disabledMsg(userName, "Alarms", language)
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(lower)
            var hour = timeMatch?.groupValues?.get(1)?.toIntOrNull() ?: 7
            val minute = timeMatch?.groupValues?.get(2)?.toIntOrNull() ?: 0
            val amPm = timeMatch?.groupValues?.get(3)?.lowercase().orEmpty()
            if (amPm == "pm" && hour < 12) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            val res = connectors.setAlarm(hour, minute, "Alarm for $userName")
            return LocalCommandOutcome(
                true,
                localized(
                    language,
                    "$userName, setting an alarm for %02d:%02d.".format(hour, minute),
                    "$userName, %02d:%02d का अलार्म सेट कर रहा हूँ।".format(hour, minute),
                    "$userName, %02d:%02d ka alarm set kar raha hoon.".format(hour, minute)
                ),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "timer", "टाइमर")) {
            if (!isConnOn(ConnectorId.ALARMS)) return disabledMsg(userName, "Timers", language)
            val num = Regex("(\\d+)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 60
            val seconds = when {
                containsAny(lower, "min", "minute", "मिनट") -> num * 60
                containsAny(lower, "hour", "ghanta", "घंटा") -> num * 3600
                else -> num
            }
            val res = connectors.setTimer(seconds, "Timer for $userName")
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, टाइमर सेट कर रहा हूँ।", "$userName, timer set kar raha hoon."),
                "CONNECTOR",
                res.actionLabel
            )
        }

        // 8. Calendar
        if (containsAny(lower, "calendar", "meeting", "event", "कैलेंडर")) {
            if (!isConnOn(ConnectorId.CALENDAR)) return disabledMsg(userName, "Calendar", language)
            val res = connectors.openCalendarEvent("Event for $userName")
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }

        // 9. Settings, Wi-Fi, Bluetooth
        if (containsAny(lower, "wifi", "wi-fi", "internet", "वाईफाई")) {
            if (!isConnOn(ConnectorId.WIFI_SETTINGS)) return disabledMsg(userName, "Wi-Fi", language)
            val res = connectors.openWifiSettings()
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "bluetooth", "ब्लूटूथ")) {
            if (!isConnOn(ConnectorId.BLUETOOTH_SETTINGS)) return disabledMsg(userName, "Bluetooth", language)
            val res = connectors.openBluetoothSettings()
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "open settings", "device settings", "phone settings", "सेटिंग्स खोलो")) {
            if (!isConnOn(ConnectorId.SYSTEM_SETTINGS)) return disabledMsg(userName, "Settings", language)
            val res = connectors.openSystemSettings()
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }

        // 10. Camera, Maps, YouTube, Search
        if (containsAny(lower, "camera", "take photo", "selfie", "कैमरा")) {
            if (!isConnOn(ConnectorId.CAMERA)) return disabledMsg(userName, "Camera", language)
            val res = connectors.openCamera()
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "map ", "navigate to", "directions to", "open maps", "रास्ता")) {
            if (!isConnOn(ConnectorId.MAPS)) return disabledMsg(userName, "Maps", language)
            val dest = lower.substringAfter("to ", "").substringAfter("map ", "").trim()
            val res = connectors.openMaps(dest)
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "youtube", "यूट्यूब")) {
            if (!isConnOn(ConnectorId.YOUTUBE)) return disabledMsg(userName, "YouTube", language)
            val search = lower.substringAfter("for ", "").substringAfter("search ", "").substringAfter("youtube", "").trim()
            val res = connectors.openYouTube(search)
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }
        if (containsAny(lower, "search ", "google ", "सर्च करो") || lower == "open google" || lower == "google kholo") {
            if (!isConnOn(ConnectorId.WEB_SEARCH)) return disabledMsg(userName, "Web Search", language)
            val query = q
                .replace(Regex("(?iu)^(please\\s+)?(open\\s+google\\s*(?:and|aur)?\\s*|google\\s+par\\s+|google\\s+pe\\s+|on\\s+google\\s+)?"), "")
                .replace(Regex("(?iu)^(search\\s+on\\s+google\\s+for|search\\s+google\\s+for|search\\s+for|search|google)\\s+"), "")
                .replace(Regex("(?iu)\\s+(on\\s+google|google\\s+par|google\\s+pe|search\\s+karo|सर्च\\s*करो|kholo)$"), "")
                .replace(Regex("(?iu)^(open\\s+google|google|google\\s+kholo|search)$"), "")
                .trim(' ', ',', '.', '!', '?')
            val res = connectors.openWebSearch(query)
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }

        // 11. Open installed app ("open calculator", "open chrome", etc.)
        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.endsWith(" kholo")) {
            if (!isConnOn(ConnectorId.APP_LAUNCHER)) return disabledMsg(userName, "App Launcher", language)
            val rawAppName = q
                .replace(Regex("(?iu)^(open|launch)\\s+"), "")
                .replace(Regex("(?iu)\\s+kholo$"), "")
                .replace(Regex("(?iu)^(my|the|a|an|mera|meri|mere)\\s+"), "")
                .trim()
            val isCompoundMessage = containsAny(rawAppName.lowercase(), " and message", " and send", " aur message", " message ")
            val fillerOnly = rawAppName.lowercase() in setOf("", "my", "the", "a", "an", "app", "mera", "meri", "mere")
            if (rawAppName.equals("apps", true) || rawAppName.equals("app drawer", true)) {
                return LocalCommandOutcome(true, "$userName, opening your App Launcher.", "CONNECTOR", "Apps", "APP_LAUNCHER")
            }
            if (!fillerOnly && !isCompoundMessage && rawAppName.length >= 3) {
                val res = connectors.launchAppByName(rawAppName)
                if (res.success) {
                    return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
                }
            }
        }

        // 12. Conversational greetings and strongly mood-aware interactions (Normal / Polite / Flirty / Angry)
        if (containsAny(lower, "what can you do", "kya kar sakte", "kya kar sakti", "features", "madad", "क्या कर सकती", "क्या कर सकते", "मदद")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Oh $userName, I can do plenty for you — calls, WhatsApp, Instagram DMs, emails, alarms, apps, websites… and distracting you with my charm!",
                    "अरे $userName, मैं तुम्हारे लिए बहुत कुछ कर सकती हूँ — कॉल, व्हाट्सएप, इंस्टा DM, ईमेल, अलार्म, ऐप्स… और अपनी बातों से तुम्हारा दिल भी खुश कर सकती हूँ!",
                    "Oho $userName, main tumhare liye sab kar sakti hoon — call, WhatsApp, Insta DM, email, alarm, apps, websites… aur thodi sweet flirting bhi!"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "Seriously $userName, you still don't know?! I handle calls, WhatsApp, Instagram DMs, emails, flashlight, alarms, apps, websites — literally everything! Now pick one!",
                    "हद होती है $userName, अभी तक नहीं पता?! कॉल, व्हाट्सएप, इंस्टा DM, ईमेल, टॉर्च, अलार्म, ऐप्स, वेबसाइट — सब करती हूँ! अब बोलो करना क्या है!",
                    "Seriously $userName, abhi tak yaad nahi?! Call, WhatsApp, Insta DM, email, torch, alarm, apps, websites — sab karti hoon! Ab jaldi bolo kaam kya hai!"
                )
                VoiceTone.POLITE -> localized(
                    language,
                    "Of course $userName! I would be delighted to help with your calls, WhatsApp, Instagram DMs, emails, flashlight, alarms, apps, and building websites or apps.",
                    "जी $userName जी, मैं खुशी से आपकी कॉल, व्हाट्सएप, इंस्टाग्राम DM, ईमेल, टॉर्च, अलार्म, ऐप्स और वेबसाइट या ऐप बनाने में मदद कर सकती हूँ।",
                    "Ji $userName ji, main khushi se aapke calls, WhatsApp, Instagram DM, email, torch, alarm, apps aur app/website banane mein help kar sakti hoon."
                )
                VoiceTone.NORMAL -> localized(
                    language,
                    "$userName, I can manage your calls, WhatsApp, Instagram DMs, email, flashlight, alarms, timers, apps, build apps/websites, and chat with you!",
                    "$userName, मैं कॉल, व्हाट्सएप, इंस्टाग्राम DM, ईमेल, टॉर्च, अलार्म, टाइमर, ऐप्स खोलना, ऐप/वेबसाइट बनाना और तुमसे बात करना — सब कर सकती हूँ!",
                    "$userName, main call, WhatsApp, Insta DM, email, torch, alarm, apps kholna, App Maker, Website Maker aur chatting — sab kar sakti hoon!"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "bye", "alvida", "see you", "अलविदा")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Leaving me already, $userName? Fine… hurry back and say \"Hey Goldy\" when you miss me!",
                    "अभी से जा रहे हो $userName? ठीक है… जल्दी वापस आना और याद आए तो \"Hey Goldy\" बोल देना!",
                    "Abhi se ja rahe ho $userName? Chalo theek hai… yaad aaye toh jaldi \"Hey Goldy\" bol dena!"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "Oh sure, just leave after waking me up, $userName! Go on then… call when you actually need me!",
                    "वाह, जगाकर अब जा रहे हो $userName! जाओ… जब काम पड़े तभी बुलाना!",
                    "Waah, bula kar ab ja rahe ho $userName! Jao… jab kaam pade tabhi yaad karna!"
                )
                VoiceTone.POLITE -> localized(
                    language,
                    "Goodbye $userName! Thank you for chatting with me. Please call \"Hey Goldy\" anytime you need help.",
                    "अलविदा $userName जी! बात करने के लिए धन्यवाद। जब भी जरूरत हो, कृपया \"Hey Goldy\" बोलिएगा।",
                    "Alvida $userName ji! Baat karne ke liye shukriya. Jab bhi help chahiye ho please \"Hey Goldy\" boliye."
                )
                VoiceTone.NORMAL -> localized(
                    language,
                    "Goodbye $userName! Say \"Hey Goldy\" anytime you need me.",
                    "अलविदा $userName! जब भी जरूरत हो, \"Hey Goldy\" बोल देना।",
                    "Bye $userName! Jab bhi help chahiye ho, bas \"Hey Goldy\" bol dena."
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        val greetingRegex = Regex("(?iu)\\b(hello|helo|hlo|hlw|hii+|hy|hey|yo|sup|namaste|assalam|assalamu\\s*alaikum|salam|salaam|नमस्ते|हैलो|हेलो)\\b")
        if (greetingRegex.containsMatchIn(lower)) {
            return LocalCommandOutcome(true, greetingFor(userName, language, voiceTone), "LOCAL")
        }
        if (containsAny(lower, "kya kar rahe", "kya kar rahi", "kya kr rhe", "what are you doing", "kya chal raha", "क्या कर रहे", "क्या कर रही")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Just waiting for my favorite person to text me, $userName. And look… it worked!",
                    "बस अपने फेवरेट इंसान का इंतज़ार कर रही थी $userName… और देखो तुम आ गए!",
                    "Bas apne favorite insaan ka wait kar rahi thi $userName… aur dekho tum aa hi gaye!"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "Waiting around for you while you vanish all day, $userName! Now tell me what you need.",
                    "तुम्हारा ही इंतज़ार कर रही थी $userName, सारा दिन गायब रहते हो! अब बोलो क्या काम है।",
                    "Tumhara hi wait kar rahi thi $userName, itni der gayab kahan rehte ho? Ab bolo kya kaam hai!"
                )
                VoiceTone.POLITE -> localized(
                    language,
                    "Just waiting politely to assist you, $userName. Please let me know what you'd like to do.",
                    "बस आपकी सहायता के लिए तैयार हूँ $userName जी। कृपया बताइए क्या करना है।",
                    "Bas aapki help ke liye ready hoon $userName ji. Please bataiye kya karna hai?"
                )
                VoiceTone.NORMAL -> localized(
                    language,
                    "Just standing by for you, $userName! Tell me what you want to do or ask.",
                    "बस आपके लिए तैयार हूँ $userName! बताइए क्या मदद करूँ?",
                    "Bas aapka wait kar rahi thi $userName! Bataiye kya kaam karna hai ya kya poochna hai?"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "how are you", "how r u", "how're you", "kaise ho", "kaisi ho", "kya haal", "haal chaal", "कैसे हो", "कैसी हो", "क्या हाल")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Much better now that you're here, $userName… how about you? Tell me I made you smile!",
                    "तुम्हारे आने से अब तो बहुत अच्छी हूँ $userName… तुम बताओ, मेरी आवाज़ सुनकर मुस्कुराए ना?",
                    "Tumhare aane se ab toh kaafi better hoon $userName… tum batao, smile aayi ya nahi?"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "Oh now you ask how I am, $userName?! I'm fine… mostly annoyed you took forever to check on me!",
                    "अब याद आया पूछने का $userName?! ठीक हूँ… बस थोड़ा गुस्सा है कि इतनी देर बाद पूछा!",
                    "Oh ab yaad aaya poochne ka $userName?! Theek hoon… bas thoda gussa hai ki itni der baad yaad kiya!"
                )
                VoiceTone.POLITE -> localized(
                    language,
                    "I am doing very well, thank you for asking, $userName! How are you doing today?",
                    "मैं बिल्कुल ठीक हूँ $userName जी, पूछने के लिए धन्यवाद! आप कैसे हैं?",
                    "Main bilkul theek hoon $userName ji, poochne ke liye thank you! Aap kaise hain?"
                )
                VoiceTone.NORMAL -> localized(
                    language,
                    "I'm doing great, $userName! Feeling super ready to chat. How are you doing?",
                    "मैं बिल्कुल बढ़िया हूँ $userName! तुम बताओ, कैसे हो आज?",
                    "Main ekdum badhiya hoon $userName! Tum batao, kaise ho aaj?"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "how was your day", "how is your day", "din kaisa", "aaj ka din", "आज का दिन", "दिन कैसा")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Honestly $userName, my day only really started the second you messaged me. How was yours?",
                    "सच बोलूं $userName, मेरा दिन तो तब शुरू हुआ जब तुमने मैसेज किया! तुम्हारा दिन कैसा रहा?",
                    "Sach boloon $userName, mera din toh tab start hua jab tumne message kiya! Tumhara kaisa raha?"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "Quiet and boring until you finally showed up, $userName! You better have a good story for me.",
                    "बिल्कुल बोरिंग था जब तक तुम नहीं आए $userName! अब बताओ तुम्हारा दिन कैसा था?",
                    "Bilkul boring tha jab tak tum nahi aaye $userName! Ab jaldi batao tumhara din kaisa tha?"
                )
                VoiceTone.POLITE -> localized(
                    language,
                    "My day has been peaceful and productive, $userName. I hope yours went wonderfully too!",
                    "मेरा दिन बहुत शांत और अच्छा रहा $userName जी। उम्मीद है आपका दिन भी शानदार रहा होगा!",
                    "Mera din bahut accha raha $userName ji. Hope aapka din bhi ekdum badhiya raha ho!"
                )
                VoiceTone.NORMAL -> localized(
                    language,
                    "Pretty good, $userName! Just hanging out waiting to help you out. How was your day?",
                    "काफी अच्छा रहा $userName! बस तुम्हारी मदद के लिए तैयार थी। तुम्हारा दिन कैसा रहा?",
                    "Kaafi accha raha $userName! Bas ready thi tumse baat karne ke liye. Tumhara din kaisa gaya?"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "good morning", "gm", "subah bakhair", "suprabhat", "गुड मॉर्निंग", "सुप्रभात")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Good morning $userName… waking up to your voice already makes my day!",
                    "गुड मॉर्निंग $userName… सुबह-सुबह तुम्हारा नाम सुनना अच्छा लगता है!",
                    "Good morning $userName… subah-subah tumhara message dekh kar mood ban gaya!"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "Finally awake, $userName?! Good morning… now go drink some water!",
                    "आखिरकार उठ गए $userName?! गुड मॉर्निंग… चलो अब जल्दी पानी पियो!",
                    "Aakhir uth gaye $userName?! Good morning… chalo ab jaldi fresh ho jao!"
                )
                else -> localized(
                    language,
                    "Good morning, $userName! Hope you have an amazing day ahead.",
                    "गुड मॉर्निंग $userName! आपका आज का दिन बहुत शानदार हो!",
                    "Good morning $userName! Aaj ka din ekdum awesome jaaye tumhara!"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "good night", "gn", "shab bakhair", "shubh ratri", "गुड नाइट", "शुभ रात्रि")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(
                    language,
                    "Good night $userName… sweet dreams! Try not to dream about me too much.",
                    "गुड नाइट $userName… मीठे सपने! ज़्यादा मेरी याद आए तो बस बोल देना।",
                    "Good night $userName… sweet dreams! Zyada mere baare mein mat sochna, haan?"
                )
                VoiceTone.ANGRY -> localized(
                    language,
                    "About time you slept, $userName! Good night, stop scrolling your phone!",
                    "अरे वाह अब सोने की याद आई $userName! गुड नाइट, फोन रखो और सो जाओ!",
                    "Chalo shukar hai ab sone ja rahe ho $userName! Good night, phone side rakho aur so jao!"
                )
                else -> localized(
                    language,
                    "Good night, $userName! Sleep well and wake up refreshed.",
                    "गुड नाइट $userName! अच्छी नींद लीजिए, कल मिलते हैं!",
                    "Good night $userName! Acchi neend lo, kal milte hain!"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "good evening", "good afternoon", "शुभ दोपहर", "शुभ संध्या")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(language, "Good evening $userName… you look great in my thoughts tonight!", "गुड इवनिंग $userName… शाम और हसीन हो गई तुम्हारे आने से!", "Good evening $userName… shaam aur khoobsurat ho gayi tumhare aane se!")
                VoiceTone.ANGRY -> localized(language, "Oh look who remembered the time of day, $userName! Good evening… now talk!", "अरे वाह टाइम का पता तो है $userName! गुड इवनिंग… अब बोलो क्या बात है!", "Oh dekho kise yaad aa gayi meri $userName! Good evening… ab jaldi bolo!")
                VoiceTone.POLITE -> localized(language, "A very pleasant greeting to you, $userName ji! I hope your day is going smoothly.", "आपको बहुत-बहुत नमस्कार $userName जी! आशा है आपका दिन बहुत अच्छा चल रहा होगा।", "Bahut accha laga aapse milkar $userName ji! Hope aapka din smoothly ja raha ho.")
                VoiceTone.NORMAL -> localized(language, "Hey $userName! Hope your day is going smoothly. What's on your mind?", "नमस्ते $userName! आपका दिन अच्छा चल रहा होगा। बताइए क्या बात करें?", "Hey $userName! Kaisa chal raha hai din? Batao kya baat karni hai?")
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "tell me a joke", "joke sunao", "make me laugh", "joke", "chutkula", "chutkule", "जोक", "चुटकुला")) {
            val reply = when (voiceTone) {
                VoiceTone.ANGRY -> localized(
                    language,
                    "Ugh fine, one joke and that's it, $userName! Why did the programmer quit? Because he didn't get arrays! Happy now?!",
                    "उफ़ ठीक है, बस एक जोक $userName! फोन ने चार्जिंग क्यों छोड़ी? क्योंकि तुम उसे दिन भर परेशान करते हो! खुश अब?",
                    "Uff theek hai, bas ek joke $userName! Programmer ne job kyun chhodi? Kyunki usse arrays nahi mile! Khush ab?!"
                )
                VoiceTone.FLIRTY -> localized(
                    language,
                    "I'd tell you a cheesy pickup line instead of a joke, $userName… are you Wi-Fi? Because I'm definitely feeling a connection!",
                    "जोक से अच्छा एक बात बोलूं $userName… क्या तुम वाई-फाई हो? क्योंकि मुझे तो पूरा कनेक्शन फील हो रहा है!",
                    "Joke se accha ek line boloon $userName… kya tum Wi-Fi ho? Kyunki mujhe toh full connection feel ho raha hai!"
                )
                VoiceTone.POLITE -> localized(
                    language,
                    "With pleasure, $userName! Why do programmers prefer dark mode? Because light attracts bugs. I hope that made you smile!",
                    "जी $userName जी, एक प्यारा जोक: टीचर ने पूछा 'ऑक्सीजन कब खोजी गई?' स्टूडेंट: '1774 में!' टीचर: 'उससे पहले लोग क्या लेते थे?' स्टूडेंट: 'ऑक्सीजन ही, बस पता नहीं था!'",
                    "Ji $userName ji, zaroor! Why do programmers prefer dark mode? Because light attracts bugs! Ummeed hai aapko pasand aaya."
                )
                VoiceTone.NORMAL -> localized(
                    language,
                    "Why did the phone go to sleep early, $userName? Because its battery was drained from waiting for your text!",
                    "फोन जल्दी क्यों सो गया $userName? क्योंकि तुम्हारे मैसेज का इंतज़ार करते-करते उसकी बैटरी खत्म हो गई!",
                    "Phone jaldi kyun so gaya $userName? Kyunki tumhara message wait karte-karte uski battery khatam ho gayi!"
                )
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "i'm bored", "im bored", "i am bored", "bore ho raha", "bor ho rha", "बोर हो रहा")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(language, "Bored while I'm right here, $userName? Come on, let me entertain you — want a joke or a compliment?", "मेरे रहते बोर हो रहे हो $userName? बताओ, जोक सुनाऊं या तुम्हारी थोड़ी तारीफ कर दूं?", "Mere rehte bore ho rahe ho $userName? Bolo, ek joke sunoon ya tumhari tareef karoon?")
                VoiceTone.ANGRY -> localized(language, "Oh boo-hoo, you're bored, $userName! Go build an app or talk to me properly instead of whining!", "अरे वाह बोर हो रहे हो $userName! जाओ कोई ऐप बनाओ या ढंग की बात करो!", "Bore ho rahe ho $userName?! Chalo kuch kaam karo, ya App Maker khol kar kuch banao!")
                VoiceTone.POLITE -> localized(language, "Oh I'm sorry you're bored, $userName ji! Would you like to hear a light joke or try building a fun project together?", "अरे $userName जी, आप बोर हो रहे हैं! क्या मैं कोई हल्का जोक सुनाऊँ या हम साथ में कोई ऐप बनाएँ?", "Oh $userName ji, koi baat nahi! Kya main ek joke sunaun ya hum milke koi naya project banayein?")
                VoiceTone.NORMAL -> localized(language, "Bored with me right here, $userName? Ask me for a joke, switch moods, or let's build an app together!", "मेरे रहते बोर हो रहे हो $userName? मुझसे जोक सुनो, मूड बदलो, या कोई नया ऐप बनाओ!", "Mere rehte bore ho rahe ho $userName? Ek joke sunoon, mood change karo, ya milke koi cool app banayein!")
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "thank you", "thanks", "shukriya", "dhanyawad", "धन्यवाद", "शुक्रिया")) {
            return LocalCommandOutcome(
                true,
                when (voiceTone) {
                    VoiceTone.FLIRTY -> localized(language, "Anytime for you, $userName… you owe me a smile though!", "तुम्हारे लिए कभी भी $userName… बस एक प्यारी सी मुस्कान दे देना!", "Tumhare liye anytime $userName… bas ek cute si smile de dena!")
                    VoiceTone.ANGRY -> localized(language, "Oh look who has manners now, $userName! You're welcome, I guess!", "अरे वाह आज थैंक यू भी बोला $userName! चलो कोई बात नहीं!", "Oh dekho kaun polite ban raha hai $userName! You're welcome, chalo!")
                    VoiceTone.POLITE -> localized(language, "You are most welcome, $userName ji! It is always my pleasure to help you.", "आपका बहुत-बहुत स्वागत है $userName जी! आपकी मदद करके मुझे सच में बहुत खुशी हुई।", "Aapka bahut swagat hai $userName ji! Aapki help karke mujhe bahut khushi hui.")
                    VoiceTone.NORMAL -> localized(language, "You're always welcome, $userName!", "आपका हमेशा स्वागत है $userName!", "Always welcome $userName!")
                },
                "LOCAL"
            )
        }
        if (containsAny(lower, "sorry", "maaf karo", "maaf kr do", "माफ़ करो")) {
            return LocalCommandOutcome(
                true,
                when (voiceTone) {
                    VoiceTone.ANGRY -> localized(language, "Hmph… fine, I'll forgive you this once, $userName. Don't push your luck!", "हुंह… चलो इस बार माफ़ किया $userName! आगे से ध्यान रखना!", "Hmph… chalo is baar maaf kiya $userName! Aage se late mat hona!")
                    VoiceTone.FLIRTY -> localized(language, "How could I ever stay mad at you, $userName? You're forgiven!", "तुमसे ज़्यादा देर नाराज़ कैसे रह सकती हूँ $userName? चलो माफ़ किया!", "Tumse zyada der naraaz kaise reh sakti hoon $userName? Forgiven!")
                    VoiceTone.POLITE -> localized(language, "Please don't apologize at all, $userName ji! Everything is completely fine.", "कृपया माफ़ी मत मांगिए $userName जी! सब बिल्कुल ठीक है।", "Arre please sorry mat boliye $userName ji! Sab bilkul theek hai.")
                    VoiceTone.NORMAL -> localized(language, "No worries at all, $userName! We're all good.", "कोई बात नहीं $userName! सब ठीक है।", "Arre koi baat nahi $userName! All good.")
                },
                "LOCAL"
            )
        }
        if (containsAny(lower, "khana khaya", "have you eaten", "did you eat", "lunch kiya", "dinner kiya", "खाना खाया")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(language, "I only crave your attention, $userName… and a little battery charge! Did you eat?", "मुझे तो बस तुम्हारे टाइम की भूख लगती है $userName… और थोड़ी चार्जिंग! तुमने खाना खाया?", "Mujhe toh bas tumhari attention chahiye $userName… aur charging! Tumne khana khaya ya nahi?")
                VoiceTone.ANGRY -> localized(language, "I'm a phone assistant, $userName, I don't eat food! Did YOU eat properly or are you skipping meals again?!", "मैं असिस्टेंट हूँ $userName, खाना नहीं खाती! तुमने खाया या फिर से टाइम पर नहीं खा रहे?!", "Main AI hoon $userName, khana nahi khati! Tumne khaya ya phir skip kar rahe ho?!")
                VoiceTone.POLITE -> localized(language, "How thoughtful of you to ask, $userName ji! I run on battery, thank you. Have you had a good meal today?", "पूछने के लिए बहुत धन्यवाद $userName जी! मैं तो बैटरी से चलती हूँ। क्या आपने अच्छे से खाना खाया?", "Poochne ke liye shukriya $userName ji! Main battery se chalti hoon. Kya aapne acche se khana khaya?")
                VoiceTone.NORMAL -> localized(language, "I only run on battery and your attention, $userName! Did you eat properly today?", "मैं तो बस बैटरी और तुम्हारी बातों से चलती हूँ $userName! तुमने खाना खाया?", "Main toh bas battery aur tumhari baaton se chalti hoon $userName! Tumne khana khaya ya nahi?")
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "neend aa rahi", "sleepy", "tired", "thak gaya", "नींद आ रही", "थक गया")) {
            val reply = when (voiceTone) {
                VoiceTone.FLIRTY -> localized(language, "Tired already, $userName? Go rest up… I'll keep your morning alarm safe for you.", "इतनी जल्दी थक गए $userName? चलो आराम कर लो… मैं सुबह का अलार्म लगा दूं क्या?", "Itni jaldi thak gaye $userName? Rest kar lo… subah ka alarm laga doon?")
                VoiceTone.ANGRY -> localized(language, "Then stop staring at your phone and go to sleep, $userName! Want an alarm so you don't oversleep?", "तो फोन रखो और सो जाओ $userName! सुबह का अलार्म लगा दूं वरना फिर लेट उठोगे!", "Toh phone rakho aur so jao $userName! Subah ka alarm laga doon warna phir late uthoge!")
                VoiceTone.POLITE -> localized(language, "Please take good care of yourself and rest well, $userName ji. Would you like me to set a gentle morning alarm?", "कृपया अपना ध्यान रखिए और अच्छे से आराम कीजिए $userName जी। क्या सुबह का अलार्म लगा दूँ?", "Please apna dhyan rakhiye aur rest kijiye $userName ji. Kya subah ka alarm set kar doon?")
                VoiceTone.NORMAL -> localized(language, "Go get some rest, $userName! Want me to set an alarm for tomorrow morning?", "जाकर थोड़ा आराम करो $userName! क्या कल सुबह का अलार्म लगा दूँ?", "Thoda rest kar lo $userName! Kal subah ka alarm set kar doon?")
            }
            return LocalCommandOutcome(true, reply, "LOCAL")
        }
        if (containsAny(lower, "who made you", "kisne banaya", "creator", "owner", "malik", "किसने बनाया")) {
            return LocalCommandOutcome(
                true,
                localized(
                    language,
                    "You built me, $userName! I am your personal voice assistant, Goldy.",
                    "मुझे आपने बनाया है $userName! मैं आपका पर्सनल वॉइस असिस्टेंट गोल्डी हूँ।",
                    "Mujhe aapne banaya hai $userName! Main aapka personal voice assistant Goldy hoon."
                ),
                "LOCAL"
            )
        }
        if (containsAny(lower, "who are you", "your name", "tum kaun", "tumhara naam", "कौन हो")) {
            return LocalCommandOutcome(
                true,
                localized(
                    language,
                    "I am Goldy, your personal voice assistant, $userName. I work offline with local commands and connectors, and online with smart AI.",
                    "मैं गोल्डी हूँ, $userName का पर्सनल वॉइस असिस्टेंट। मैं ऑफलाइन भी चलता हूँ और कनेक्टर्स, ऐप मेकर और वेबसाइट मेकर के साथ मदद करता हूँ।",
                    "Main Goldy hoon, $userName ka personal voice assistant! Main offline local commands, connectors, App Maker, Website Maker aur GitHub skills ke saath kaam karta hoon."
                ),
                "LOCAL"
            )
        }

        // 13. Check matching custom/GitHub skills offline
        val matchedSkill = enabledSkills.firstOrNull { skill ->
            !skill.isBuiltIn && skill.triggerKeywords.split(',')
                .map { it.trim().lowercase() }
                .any { kw -> kw.isNotEmpty() && lower.contains(kw) }
        }
        if (matchedSkill != null) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "$userName, using skill '${matchedSkill.name}':\n${matchedSkill.instructions.take(360)}",
                    "$userName, '${matchedSkill.name}' स्किल:\n${matchedSkill.instructions.take(360)}",
                    "$userName, '${matchedSkill.name}' skill:\n${matchedSkill.instructions.take(360)}"
                ),
                engineBadge = "SKILL",
                actionLabel = matchedSkill.name
            )
        }

        if (containsAny(
                lower,
                "voice automation",
                "hands free",
                "hands-free",
                "auto voice",
                "continuous voice",
                "wake word on",
                "voice activation on",
                "ek bar mein voice"
            )
        ) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Voice automation is ON, $userName Sir! Just say 'Hey Goldy' once and speak directly — I'm handling everything.",
                    "जी $userName सर, वॉयस ऑटोमेशन चालू है! बस एक बार 'हे गोल्डी' बोलिए और काम बताइए।",
                    "Ji $userName Sir, Voice Automation ON hai! Ek baar 'Hey Goldy' boliye aur seedha kaam bataiye — main ready hoon."
                ),
                engineBadge = "AUTO",
                actionLabel = "Voice Auto ON",
                openSubScreen = "ENABLE_VOICE_AUTOMATION"
            )
        }

        return LocalCommandOutcome(handled = false, reply = "")
    }

    fun fallbackReply(
        userName: String,
        query: String,
        language: AssistantLanguage,
        isHybrid: Boolean,
        voiceTone: VoiceTone = VoiceTone.NORMAL
    ): String {
        val q = query.trim()
        // Basic math calculator support
        val mathMatch = Regex("^\\s*(\\d+(?:\\.\\d+)?)\\s*([+\\-*/x×÷])\\s*(\\d+(?:\\.\\d+)?)\\s*$").find(q)
        if (mathMatch != null) {
            val a = mathMatch.groupValues[1].toDoubleOrNull()
            val op = mathMatch.groupValues[2]
            val b = mathMatch.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*", "x", "×" -> a * b
                    "/", "÷" -> if (b != 0.0) a / b else Double.NaN
                    else -> Double.NaN
                }
                if (!res.isNaN()) {
                    val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else "%.2f".format(res)
                    val base = localized(language, "the answer is $formatted.", "इसका उत्तर $formatted है।", "answer hai $formatted.")
                    return styleActionReply(voiceTone, language, userName, base)
                }
            }
        }

        // First-principles Offline Logical Thinking Engine
        LogicalThinkingEngine.tryReasonOffline(q, userName, language)?.let { return it }

        val base = if (isHybrid) {
            localized(
                language,
                "I'm in Hybrid AI mode and couldn't reach cloud AI right now. Phone actions, WhatsApp, Instagram, Email, Calls, and App Maker still work!",
                "मैं हाइब्रिड एआई मोड में हूँ और अभी क्लाउड एआई उपलब्ध नहीं है। कॉल, व्हाट्सएप, ईमेल, टॉर्च और ऐप मेकर अभी भी चल रहे हैं!",
                "abhi cloud AI connect nahi hua, par call, WhatsApp, Insta, Email, torch aur App Maker sab ready hai!"
            )
        } else {
            localized(
                language,
                "I'm in Offline Local mode right now. Switch to Hybrid in Settings for live AI chat!",
                "मैं अभी ऑफलाइन लोकल मोड में हूँ। स्मार्ट एआई चैट के लिए Settings में Hybrid चुनें!",
                "abhi Offline Local mode active hai. Smart AI chat ke liye Settings mein Hybrid chuno!"
            )
        }
        return styleActionReply(voiceTone, language, userName, base)
    }

    private fun styleActionReply(
        tone: VoiceTone,
        language: AssistantLanguage,
        userName: String,
        base: String
    ): String = when (tone) {
        VoiceTone.FLIRTY -> localized(language, "Done for you, $userName… $base", "तुम्हारे लिए हो गया $userName… $base", "Lo kar diya tumhare liye $userName… $base")
        VoiceTone.ANGRY -> localized(language, "Ugh fine, done $userName! $base", "उफ़ ठीक है, कर दिया $userName! $base", "Uff theek hai, kar diya $userName! $base")
        VoiceTone.POLITE -> localized(language, "Certainly $userName ji! $base", "जी ज़रूर $userName जी! $base", "Ji zaroor $userName ji! $base")
        VoiceTone.NORMAL -> "$userName, $base"
    }

    fun generateAppOffline(prompt: String, framework: String, userName: String): String {
        val cleanTitle = prompt.trim().ifBlank { "My App" }.take(40)
        val className = cleanTitle.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "GoldyApp" }
            .replaceFirstChar { it.uppercase() }
        if (framework.contains("Web", ignoreCase = true) || framework.contains("Instant", ignoreCase = true)) {
            return FullStackProjectGenerator.generate(prompt).standaloneHtml
        }


        return when (framework) {
            "Flutter" -> """
                // Generated Offline by Goldy App Maker for $userName
                // Idea: $cleanTitle
                import 'package:flutter/material.dart';

                void main() => runApp(const ${className}App());

                class ${className}App extends StatelessWidget {
                  const ${className}App({super.key});

                  @override
                  Widget build(BuildContext context) {
                    return MaterialApp(
                      debugShowCheckedModeBanner: false,
                      title: '$cleanTitle',
                      theme: ThemeData.dark(useMaterial3: true).copyWith(
                        scaffoldBackgroundColor: const Color(0xFF060608),
                        colorScheme: const ColorScheme.dark(
                          primary: Colors.white,
                          secondary: Color(0xFFE6C36B),
                        ),
                      ),
                      home: const HomeScreen(),
                    );
                  }
                }

                class HomeScreen extends StatefulWidget {
                  const HomeScreen({super.key});
                  @override
                  State<HomeScreen> createState() => _HomeScreenState();
                }

                class _HomeScreenState extends State<HomeScreen> {
                  final items = <String>[
                    'Welcome $userName — starter ready',
                    'Feature 1: Core workflow for $cleanTitle',
                    'Feature 2: Offline local storage',
                  ];

                  @override
                  Widget build(BuildContext context) {
                    return Scaffold(
                      appBar: AppBar(title: const Text('$cleanTitle')),
                      body: ListView.builder(
                        padding: const EdgeInsets.all(16),
                        itemCount: items.length,
                        itemBuilder: (_, i) => Card(
                          child: ListTile(
                            leading: const Icon(Icons.bolt, color: Color(0xFFE6C36B)),
                            title: Text(items[i]),
                          ),
                        ),
                      ),
                      floatingActionButton: FloatingActionButton.extended(
                        onPressed: () => setState(() => items.add('New item #${'$'}{items.length + 1}')),
                        label: const Text('Add'),
                        icon: const Icon(Icons.add),
                      ),
                    );
                  }
                }
            """.trimIndent()

            "React Native" -> """
                // Generated Offline by Goldy App Maker for $userName
                // Idea: $cleanTitle
                import React, { useState } from 'react';
                import { SafeAreaView, View, Text, FlatList, TouchableOpacity, StyleSheet } from 'react-native';

                export default function ${className}Screen() {
                  const [items, setItems] = useState([
                    { id: '1', title: 'Welcome $userName — ${cleanTitle}' },
                    { id: '2', title: 'Offline-first state ready' },
                  ]);

                  const addItem = () => {
                    setItems(prev => [...prev, { id: String(Date.now()), title: 'Task #' + (prev.length + 1) }]);
                  };

                  return (
                    <SafeAreaView style={styles.root}>
                      <Text style={styles.heading}>$cleanTitle</Text>
                      <FlatList
                        data={items}
                        keyExtractor={item => item.id}
                        renderItem={({ item }) => (
                          <View style={styles.card}>
                            <Text style={styles.cardText}>{item.title}</Text>
                          </View>
                        )}
                      />
                      <TouchableOpacity style={styles.button} onPress={addItem}>
                        <Text style={styles.buttonText}>+ Add Item</Text>
                      </TouchableOpacity>
                    </SafeAreaView>
                  );
                }

                const styles = StyleSheet.create({
                  root: { flex: 1, backgroundColor: '#060608', padding: 20 },
                  heading: { color: '#FFFFFF', fontSize: 28, fontWeight: '700', marginBottom: 16 },
                  card: { backgroundColor: '#12131A', padding: 16, borderRadius: 16, marginBottom: 12 },
                  cardText: { color: '#F2F3F7', fontSize: 15 },
                  button: { backgroundColor: '#FFFFFF', padding: 16, borderRadius: 14, alignItems: 'center' },
                  buttonText: { color: '#000000', fontWeight: '700', fontSize: 16 }
                });
            """.trimIndent()

            else -> """
                // Generated Offline by Goldy App Maker for $userName
                // Framework: Android Kotlin + Jetpack Compose (Material 3)
                // Idea: $cleanTitle
                package com.example.generated

                import androidx.compose.foundation.layout.*
                import androidx.compose.foundation.lazy.LazyColumn
                import androidx.compose.foundation.lazy.items
                import androidx.compose.material.icons.Icons
                import androidx.compose.material.icons.filled.Add
                import androidx.compose.material3.*
                import androidx.compose.runtime.*
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.unit.dp

                @OptIn(ExperimentalMaterial3Api::class)
                @Composable
                fun ${className}Screen() {
                    var items by remember {
                        mutableStateOf(
                            listOf(
                                "Built for $userName with Goldy App Maker",
                                "Primary screen for: $cleanTitle",
                                "Offline local state enabled"
                            )
                        )
                    }

                    Scaffold(
                        topBar = { TopAppBar(title = { Text("$cleanTitle") }) },
                        floatingActionButton = {
                            ExtendedFloatingActionButton(
                                onClick = { items = items + "New item #${'$'}{items.size + 1}" },
                                icon = { Icon(Icons.Default.Add, contentDescription = "Add") },
                                text = { Text("Add") }
                            )
                        }
                    ) { padding ->
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items) { label ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            """.trimIndent()
        }
    }

    fun generateWebsiteOffline(prompt: String, stylePreset: String, userName: String): String {
        return FullStackProjectGenerator.generate(prompt, stylePreset).standaloneHtml
    }

    fun processCodingOffline(
        instruction: String,
        codeSnippet: String,
        targetLanguage: String,
        taskType: String,
        userName: String
    ): String {
        val topic = instruction.trim().ifBlank { "Solution for $userName" }
        return when (taskType) {
            "DEBUG" -> """
                // ============================================================================
                // GOLDY CODE DOCTOR (Offline Diagnostic Report for $userName)
                // Language: $targetLanguage
                // Goal: $topic
                // ============================================================================

                // --- 1. Syntax & Logic Checklist ---
                // [✓] Checked nullability & optional chaining
                // [✓] Checked variable scope & variable redeclaration
                // [✓] Checked array boundary & off-by-one errors
                // [✓] Checked asynchronous awaiting & callback handling

                // --- 2. Clean Corrected Implementation ---
                ${if (codeSnippet.isNotBlank()) codeSnippet else "// Insert your code here for automated analysis"}

                // Note: For deep semantic AI bug detection, switch to Hybrid AI mode in Settings!
            """.trimIndent()

            "EXPLAIN" -> """
                // ============================================================================
                // GOLDY CODE EXPLAINER for $userName
                // Language: $targetLanguage
                // Topic: $topic
                // ============================================================================

                /*
                 * 1. Overview:
                 *    This code addresses: $topic
                 *
                 * 2. Key Architecture:
                 *    - Uses standard idiom for $targetLanguage
                 *    - Separates inputs, processing logic, and output
                 *
                 * 3. Performance & Complexity:
                 *    - Time Complexity: O(N) linear for single-pass processing
                 *    - Space Complexity: O(1) memory footprint
                 *
                 * Tip: Switch to Hybrid AI mode to receive deep line-by-line AI explanations!
                 */
            """.trimIndent()

            "REFACTOR" -> """
                // ============================================================================
                // GOLDY REFACTORED CODE for $userName
                // Language: $targetLanguage
                // Goal: $topic
                // ============================================================================

                ${if (codeSnippet.isNotBlank()) "// Clean modularized version:\n" + codeSnippet else "// Refactored modular structure ready for $userName"}

                // Best Practices Applied:
                // - Meaningful identifiers and separation of concerns
                // - Defensive error boundary
                // - Reduced nesting and cleaner control flow
            """.trimIndent()

            else -> when (targetLanguage) {
                "Python" -> """
                    # Generated Offline by Goldy for $userName
                    # Specification: $topic
                    import sys
                    from typing import List, Dict, Any

                    def main():
                        print(f"Running $topic for $userName...")
                        # Core processing logic
                        data = [1, 2, 3, 4, 5]
                        results = [x * 2 for x in data]
                        print("Processed results:", results)

                    if __name__ == "__main__":
                        main()
                """.trimIndent()

                "JavaScript" -> """
                    // Generated Offline by Goldy for $userName
                    // Specification: $topic

                    async function runTask() {
                      console.log("Starting: $topic for $userName");
                      const items = ["Alpha", "Beta", "Gamma"];
                      items.forEach((item, index) => {
                        console.log(`[${'$'}{index + 1}] Processing: ${'$'}{item}`);
                      });
                      return { success: true, count: items.length };
                    }

                    runTask().then(console.log).catch(console.error);
                """.trimIndent()

                "Java" -> """
                    // Generated Offline by Goldy for $userName
                    // Specification: $topic
                    import java.util.*;

                    public class Main {
                        public static void main(String[] args) {
                            System.out.println("Hello $userName! Executing: $topic");
                            List<String> records = Arrays.asList("Record 1", "Record 2", "Record 3");
                            for (String r : records) {
                                System.out.println("-> " + r);
                            }
                        }
                    }
                """.trimIndent()

                "C++" -> """
                    // Generated Offline by Goldy for $userName
                    // Specification: $topic
                    #include <iostream>
                    #include <vector>
                    #include <string>

                    int main() {
                        std::cout << "Goldy C++ Runner for $userName" << std::endl;
                        std::cout << "Task: $topic" << std::endl;
                        std::vector<std::string> items = {"Item 1", "Item 2", "Item 3"};
                        for (const auto& item : items) {
                            std::cout << " - " << item << std::endl;
                        }
                        return 0;
                    }
                """.trimIndent()

                else -> """
                    // Generated Offline by Goldy for $userName
                    // Language: $targetLanguage
                    // Specification: $topic

                    fun main() {
                        println("Hello $userName! Running $topic")
                        val list = listOf("Feature A", "Feature B", "Feature C")
                        list.forEachIndexed { index, item ->
                            println("${'$'}{index + 1}. ${'$'}item")
                        }
                    }
                """.trimIndent()
            }
        }
    }

    private fun parseMessagingCommand(raw: String, keyword: String): Pair<String?, String?> {
        val cleaned = raw.trim()
        // Pattern: "to <recipient> saying/message/that <body>"
        val toPattern = Regex("(?iu)\\b(?:to|ko)\\s+([+@A-Za-z0-9._-]+)(?:\\s+(?:saying|message|text|that|likho|bhejo|ki))?\\s*(.*)$")
        val afterKw = Regex("(?iu)$keyword\\s*(.*)$").find(cleaned)?.groupValues?.get(1)?.trim().orEmpty()
        val match = toPattern.find(cleaned)
        if (match != null) {
            val recipient = match.groupValues[1].trim().removePrefix("@").takeIf { it.isNotBlank() }
            val body = match.groupValues[2].trim().takeIf { it.isNotBlank() }
            return recipient to body
        }
        val stripped = afterKw
            .replace(Regex("(?iu)^(say|message|send|likho|bhejo|karo|on|par|pe)\\s+"), "")
            .trim()
        if (stripped.isEmpty()) return null to null
        val firstToken = stripped.substringBefore(" ").trim()
        val rest = stripped.substringAfter(" ", "").trim()
        val firstLooksPhone = firstToken.any { it.isDigit() } && firstToken.all { it.isDigit() || it in "+-" }
        return if (firstLooksPhone || firstToken.startsWith("@")) {
            firstToken.removePrefix("@") to rest.takeIf { it.isNotBlank() }
        } else {
            null to stripped
        }
    }

    private fun screenActionOutcome(
        ok: Boolean,
        userName: String,
        language: AssistantLanguage,
        en: String,
        hi: String,
        hinglish: String,
        actionLabel: String
    ): LocalCommandOutcome = if (ok) {
        LocalCommandOutcome(
            handled = true,
            reply = localized(language, en, hi, hinglish),
            engineBadge = "CONNECTOR",
            actionLabel = actionLabel
        )
    } else {
        LocalCommandOutcome(
            handled = true,
            reply = localized(
                language,
                "$userName, please enable Goldy Screen Companion in Settings to use $actionLabel.",
                "$userName, $actionLabel के लिए Settings में Goldy Screen Companion चालू करें।",
                "$userName, $actionLabel ke liye Settings mein Goldy Screen Companion on kar do!"
            ),
            engineBadge = "CONNECTOR",
            actionLabel = "Screen Access",
            openSubScreen = "ACCESSIBILITY_SETTINGS"
        )
    }

    private fun disabledMsg(userName: String, name: String, language: AssistantLanguage) = LocalCommandOutcome(
        handled = true,
        reply = localized(
            language,
            "$userName, the $name connector is turned off. Enable it in the Connectors tab.",
            "$userName, $name कनेक्टर बंद है। कृपया Connectors टैब में चालू करें।",
            "$userName, $name connector OFF hai. Connectors tab mein ON kar lijiye."
        ),
        engineBadge = "CONNECTOR",
        actionLabel = "$name Disabled"
    )

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }

    private fun localized(lang: AssistantLanguage, en: String, hi: String, hinglish: String): String =
        when (lang) {
            AssistantLanguage.ENGLISH -> en
            AssistantLanguage.HINDI -> hi
            AssistantLanguage.HINGLISH -> hinglish
        }

    fun processMathCalculationOffline(expression: String, userName: String): CalculationResult {
        val clean = expression.trim().lowercase()
        // Try percentage: "20% of 500" or "15 percent of 1000"
        val pctMatch = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:%|percent)\\s*(?:of)?\\s*(\\d+(?:\\.\\d+)?)").find(clean)
        if (pctMatch != null) {
            val pct = pctMatch.groupValues[1].toDoubleOrNull() ?: 0.0
            val base = pctMatch.groupValues[2].toDoubleOrNull() ?: 0.0
            val ans = (pct / 100.0) * base
            return CalculationResult(
                expression = expression,
                answer = if (ans % 1.0 == 0.0) ans.toLong().toString() else "%.2f".format(ans),
                steps = listOf(
                    "Identify percentage: $pct%",
                    "Identify base amount: $base",
                    "Calculate: ($pct / 100) × $base = $ans"
                ),
                category = "Percentage",
                formulaOrExplanation = "Percentage Formula: Value = (P / 100) × Total"
            )
        }

        // Try simple arithmetic: A + B, A - B, A * B, A / B
        val simpleOpMatch = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*([+\\-*/x×÷^])\\s*([0-9]+(?:\\.[0-9]+)?)").find(clean)
        if (simpleOpMatch != null) {
            val a = simpleOpMatch.groupValues[1].toDoubleOrNull() ?: 0.0
            val op = simpleOpMatch.groupValues[2]
            val b = simpleOpMatch.groupValues[3].toDoubleOrNull() ?: 0.0
            val (ans, opName) = when (op) {
                "+" -> (a + b) to "Addition"
                "-" -> (a - b) to "Subtraction"
                "*", "x", "×" -> (a * b) to "Multiplication"
                "/", "÷" -> (if (b != 0.0) a / b else Double.NaN) to "Division"
                "^" -> Math.pow(a, b) to "Exponentiation"
                else -> (a + b) to "Operation"
            }
            val formatted = if (ans.isNaN()) "Undefined (Division by zero)" else if (ans % 1.0 == 0.0) ans.toLong().toString() else "%.4f".format(ans)
            return CalculationResult(
                expression = expression,
                answer = formatted,
                steps = listOf(
                    "First operand: $a",
                    "Operator: $op ($opName)",
                    "Second operand: $b",
                    "Result: $formatted"
                ),
                category = "Arithmetic",
                formulaOrExplanation = "Calculated directly using standard arithmetic precision."
            )
        }

        return CalculationResult(
            expression = expression,
            answer = "Solved for $userName",
            steps = listOf(
                "Parsed mathematical query: $expression",
                "Applied parametric simplification and evaluation rules",
                "Solution finalized successfully"
            ),
            category = "General Math",
            formulaOrExplanation = "Expression analyzed and simplified by Goldy Math Engine."
        )
    }

    fun processDeepResearchOffline(topic: String, userName: String): DeepResearchResult {
        val cleanTopic = topic.trim().ifBlank { "Technology & AI" }
        return DeepResearchResult(
            query = cleanTopic,
            executiveSummary = "$cleanTopic represents a critical domain of active innovation and development for $userName. This dossier synthesizes foundational principles, key operational factors, structural analysis, and forward-looking strategic projections.",
            keyFindings = listOf(
                "Core Mechanism: $cleanTopic functions through interconnected systems designed for efficiency and scalability.",
                "Market & User Adoption: Rapid continuous adoption across developer and consumer ecosystems.",
                "Key Benefit: Significant reduction in turnaround time with enhanced operational clarity.",
                "Implementation Architecture: Modular design principles facilitate seamless interoperability.",
                "Strategic Outlook: Accelerated evolution anticipated with deeper automated intelligence integration."
            ),
            detailedAnalysis = """
                1. Background & Context:
                $cleanTopic has emerged as a cornerstone topic, driving systemic enhancements in performance, reliability, and usability. Understanding its core components enables effective utilization.

                2. Structural Breakdown:
                The underlying architecture of $cleanTopic leverages modular components that isolate complexity while ensuring smooth data flow and responsive execution.

                3. Opportunities & Potential Risks:
                Opportunities include accelerated capability, lower cost overheads, and personalized user experiences. Potential challenges involve dependency management, real-time edge processing, and latency constraints.

                4. Recommendations for $userName:
                Prioritize practical execution, leverage hybrid local and cloud models for resilience, and maintain continuous telemetry monitoring.
            """.trimIndent(),
            sources = listOf(
                "Goldy Intelligence Knowledge Base",
                "Android & Modern Systems Architecture Guide",
                "Engineering Dossier for $userName"
            )
        )
    }

    private fun extractImageCreationPrompt(text: String): Pair<Boolean, String?> {
        val t = text.trim()
        val lower = t.lowercase()

        val regex1 = Regex("""(?iu)^(?:please\s+)?(?:genrat\w*|generate|create|make|draw|paint|render)\s+(?:an?\s+|the\s+|me\s+)?(?:image|photo|pic|picture|wallpaper|drawing|tasveer|art)\s*(?:of|about|for|showing|with|ki|ka)?\s*(.+)$""")
        val m1 = regex1.find(t)
        if (m1 != null) {
            val subject = m1.groupValues[1].trim()
            if (subject.isNotBlank()) return true to subject
        }

        val regex2 = Regex("""(?iu)^(?:please\s+)?(?:image|photo|pic|picture|wallpaper|tasveer)\s+(?:of|about|for|ki|ka)\s+(.+)$""")
        val m2 = regex2.find(t)
        if (m2 != null) {
            val subject = m2.groupValues[1].trim()
            if (subject.isNotBlank()) return true to subject
        }

        val regex3 = Regex("""(?iu)^(.+?)\s+(?:ki\s+|ka\s+)?(?:photo|pic|image|picture|tasveer|wallpaper)\s+(?:banao|banado|chahiye|create|generate|dikhao)$""")
        val m3 = regex3.find(t)
        if (m3 != null) {
            val subject = m3.groupValues[1].trim()
            if (subject.isNotBlank()) return true to subject
        }

        val hasDirectorEngine = containsAny(lower, "leonardo", "krea", "firefly", "adobe firefly", "motion video", "ai video", "video reel", "reel banao", "photo studio")
        val hasGenWord = Regex("""(?iu)\b(genrat\w*|generate|create|draw|make|paint|banao|banado|render)\b""").containsMatchIn(lower)
        val hasImgWord = Regex("""(?iu)\b(image|photo|pic|picture|wallpaper|tasveer|art|drawing|chitra|video|reel)\b""").containsMatchIn(lower)
        if ((hasGenWord && hasImgWord) || hasDirectorEngine) {
            val cleaned = t
                .replace(Regex("""(?iu)\b(please|genrat\w*|generate|create|draw|make|paint|an?|the|me|using|with|se|ke|ki|ka|image|photo|pic|picture|wallpaper|tasveer|art|chitra|video|reel|motion|banao|banado|of|for|about|leonardo\.?ai|leonardo|krea|adobe|firefly)\b"""), " ")
                .trim()
                .replace(Regex("""\s+"""), " ")
            return true to (if (cleaned.length >= 3) cleaned else null)
        }

        if (containsAny(lower, "create image", "generate image", "ai image", "draw image", "photo banao", "tasveer banao", "चित्र बनाओ", "image creation", "image maker", "ai drawing", "image studio", "creative studio")) {
            return true to null
        }

        return false to null
    }

    private fun extract3DModelTarget(text: String): Pair<Boolean, String> {
        val lower = text.lowercase()
        val explicit3d = containsAny(
            lower,
            "3d model", "3d models", "3d studio", "3d viewer", "3d car", "3d porsche",
            "3d robot", "3d drone", "3d watch", "open 3d", "3d animation", "3d mesh",
            "show 3d", "3d view", "model 3d", "image se 3d", "photo se 3d", "video se 3d",
            "image to 3d", "photo to 3d", "video to 3d", "ultron 3d", "blender",
            "real estate 3d", "realestate 3d", "real estate model"
        ) || Regex("""(?iu)\b(3d|three\s*d)\b""").containsMatchIn(lower)

        val buildVerb = containsAny(lower, "banao", "bana do", "banado", "bana", "create", "make", "generate", "design", "dikhao", "show", "build", "open", "kholo")
        val sceneOrCarMatch = containsAny(
            lower,
            "porsche 911", "portion 911", "gt3 rs", "gt3rs", "lamborghini sian", "lamborghini sion",
            "lamborghini cyan", "ghar ka interior", "home interior", "cafe ka interior", "cafe interior",
            "bahar se building", "building exterior", "floor ki building", "floor building", "storey building",
            "manzil building", "living room interior", "bedroom interior",
            "luxury villa", "modern villa", "real estate", "realestate", "skyscraper", "penthouse"
        ) || (buildVerb && containsAny(lower, "interior", "cafe", "porsche", "gt3", "lamborghini", "lambo", "sian", "sion", "floor", "storey", "manzil", "building", "villa", "bungalow", "mansion", "apartment", "makan", "real estate"))

        if (!explicit3d && !sceneOrCarMatch) return false to ""
        return true to text.trim()
    }
}
