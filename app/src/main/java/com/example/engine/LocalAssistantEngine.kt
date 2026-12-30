package com.example.engine

import com.example.data.AssistantLanguage
import com.example.data.ConnectorId
import com.example.data.local.SkillEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalCommandOutcome(
    val handled: Boolean,
    val reply: String,
    val engineBadge: String = "LOCAL",
    val actionLabel: String? = null,
    val openSubScreen: String? = null // "APP_MAKER" or "WEBSITE_MAKER" or "GITHUB_SKILLS" or "APP_LAUNCHER"
)

/**
 * 100% on-device offline command router, multilingual responder (EN / HI / Hinglish),
 * and parametric App Maker / Website Maker starter generators.
 */
class LocalAssistantEngine(private val connectors: PhoneConnectorManager) {

    fun greetingFor(userName: String, language: AssistantLanguage): String = when (language) {
        AssistantLanguage.ENGLISH -> "Yes $userName, I am ready. How can I help you?"
        AssistantLanguage.HINDI -> "हाँ $userName, मैं तैयार हूँ। बताइए मैं आपकी क्या मदद करूँ?"
        AssistantLanguage.HINGLISH -> "Haan $userName, boliye! Main aapki kya madad kar sakta hoon?"
    }

    fun wakeReply(userName: String, language: AssistantLanguage): String = when (language) {
        AssistantLanguage.ENGLISH -> "Yes $userName, I'm listening!"
        AssistantLanguage.HINDI -> "जी $userName, मैं सुन रहा हूँ!"
        AssistantLanguage.HINGLISH -> "Haan $userName, main sun raha hoon!"
    }

    fun stripWakeWord(input: String, customWakeWord: String): Pair<Boolean, String> {
        val lower = input.lowercase().trim()
        val variants = listOf(
            customWakeWord.lowercase().trim(),
            "hey goldy",
            "hi goldy",
            "hello goldy",
            "ok goldy",
            "goldy",
            "हे गोल्डी",
            "हाय गोल्डी",
            "गोल्डी"
        ).filter { it.isNotBlank() }.distinct()

        for (w in variants) {
            if (lower == w) return true to ""
            if (lower.startsWith("$w ")) {
                return true to input.trim().substring(w.length).trim(' ', ',', '.', '!', '?')
            }
            if (lower.startsWith("$w,")) {
                return true to input.trim().substring(w.length + 1).trim(' ', ',', '.', '!', '?')
            }
            val idx = lower.indexOf(w)
            if (idx >= 0) {
                val remainder = input.substring(idx + w.length).trim(' ', ',', '.', '!', '?')
                return true to remainder
            }
        }
        return false to input.trim()
    }

    fun tryExecuteLocalCommand(
        rawQuery: String,
        userName: String,
        language: AssistantLanguage,
        enabledConnectors: Map<String, Boolean>,
        enabledSkills: List<SkillEntity>
    ): LocalCommandOutcome {
        val q = rawQuery.trim()
        val lower = q.lowercase()
        fun isConnOn(id: ConnectorId) = enabledConnectors[id.key] ?: true

        // 1. Direct App Maker / Website Maker / GitHub skills navigation
        if (containsAny(lower, "app maker", "build app", "make app", "create app", "app banao", "ऐप बनाओ")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Sure $userName! Opening App Maker studio so you can generate your app offline or with AI.",
                    "ज़रूर $userName! मैं App Maker स्टूडियो खोल रहा हूँ।",
                    "Bilkul $userName! Main App Maker studio khol raha hoon."
                ),
                engineBadge = "SKILL",
                actionLabel = "App Maker",
                openSubScreen = "APP_MAKER"
            )
        }
        if (containsAny(lower, "website maker", "build website", "make website", "create website", "website banao", "वेबसाइट बनाओ", "web page")) {
            return LocalCommandOutcome(
                handled = true,
                reply = localized(
                    language,
                    "Opening Website Maker for you, $userName. You can preview the site live right here!",
                    "जी $userName, Website Maker खोल रहा हूँ — आप लाइव प्रीव्यू देख सकते हैं।",
                    "Done $userName! Website Maker khol raha hoon, live preview bhi milega."
                ),
                engineBadge = "SKILL",
                actionLabel = "Website Maker",
                openSubScreen = "WEBSITE_MAKER"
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

        // 2. Flashlight / Torch
        if (containsAny(lower, "flashlight on", "torch on", "light on", "torch jalao", "flashlight jalao", "टॉर्च ऑन", "लाइट जलाओ")) {
            if (!isConnOn(ConnectorId.FLASHLIGHT)) return disabledMsg(userName, "Flashlight", language)
            val res = connectors.setFlashlight(true)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, टॉर्च चालू कर दी है।", "$userName, torch ON kar di hai!"),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "flashlight off", "torch off", "light off", "torch band", "flashlight band", "टॉर्च बंद", "लाइट बंद")) {
            if (!isConnOn(ConnectorId.FLASHLIGHT)) return disabledMsg(userName, "Flashlight", language)
            val res = connectors.setFlashlight(false)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, टॉर्च बंद कर दी है।", "$userName, torch OFF kar di hai."),
                "CONNECTOR",
                res.actionLabel
            )
        }

        // 3. Battery & Storage
        if (containsAny(lower, "battery", "charge", "बैटरी", "चार्ज")) {
            if (!isConnOn(ConnectorId.BATTERY_INFO)) return disabledMsg(userName, "Battery Info", language)
            val battery = connectors.getBatterySummary()
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, $battery", "$userName, $battery", "$userName, $battery"),
                "CONNECTOR",
                "Battery"
            )
        }
        if (containsAny(lower, "storage", "space", "memory", "स्टोरेज")) {
            val storage = connectors.getStorageSummary()
            return LocalCommandOutcome(true, "$userName, $storage", "CONNECTOR", "Storage")
        }

        // 4. Time & Date (offline!)
        if (containsAny(lower, "what time", "time now", "kitne baje", "samay", "टाइम", "समय")) {
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, it's $timeStr.", "$userName, अभी समय $timeStr है।", "$userName, abhi $timeStr baj rahe hain."),
                "LOCAL",
                "Clock"
            )
        }
        if (containsAny(lower, "what date", "today's date", "aaj ki date", "tareekh", "तारीख", "आज क्या दिन")) {
            val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, today is $dateStr.", "$userName, आज $dateStr है।", "$userName, aaj $dateStr hai."),
                "LOCAL",
                "Date"
            )
        }

        // 5. Call / Dialer
        if (containsAny(lower, "call ", "dial ", "phone lagao", "call lagao", "कॉल")) {
            if (!isConnOn(ConnectorId.PHONE_DIALER)) return disabledMsg(userName, "Phone Dialer", language)
            val digits = Regex("[+\\d][\\d\\s-]{4,}").find(q)?.value?.replace(Regex("[\\s-]"), "")
            val res = connectors.openDialer(digits)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, डायलर खोल रहा हूँ।", "$userName, dialer khol raha hoon."),
                "CONNECTOR",
                res.actionLabel
            )
        }

        // 6. WhatsApp / SMS / Email
        if (containsAny(lower, "whatsapp", "व्हाट्सएप")) {
            if (!isConnOn(ConnectorId.WHATSAPP)) return disabledMsg(userName, "WhatsApp", language)
            val msg = q.substringAfter("whatsapp", "").replace(Regex("^(say|message|send|likho|bhejo)\\s*", RegexOption.IGNORE_CASE), "").trim()
            val res = connectors.openWhatsApp(msg)
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, व्हाट्सएप खोल रहा हूँ।", "$userName, WhatsApp khol raha hoon."),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "send sms", "message ", "text ", "sms ", "मैसेज")) {
            if (!isConnOn(ConnectorId.SMS_MESSAGES)) return disabledMsg(userName, "SMS", language)
            val res = connectors.openSms()
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, मैसेज ऐप खोल रहा हूँ।", "$userName, Messages app khol raha hoon."),
                "CONNECTOR",
                res.actionLabel
            )
        }
        if (containsAny(lower, "email", "mail ", "ईमेल")) {
            if (!isConnOn(ConnectorId.EMAIL)) return disabledMsg(userName, "Email", language)
            val res = connectors.openEmail(subject = "Message from $userName")
            return LocalCommandOutcome(
                true,
                localized(language, "$userName, ${res.message}", "$userName, ईमेल खोल रहा हूँ।", "$userName, Email khol raha hoon."),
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
        if (containsAny(lower, "search ", "google ", "सर्च करो")) {
            if (!isConnOn(ConnectorId.WEB_SEARCH)) return disabledMsg(userName, "Web Search", language)
            val query = q.replace(Regex("^(search|google|search for|google par)\\s+", RegexOption.IGNORE_CASE), "").trim()
            val res = connectors.openWebSearch(query)
            return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
        }

        // 11. Open installed app ("open calculator", "open chrome", etc.)
        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.endsWith(" kholo")) {
            if (!isConnOn(ConnectorId.APP_LAUNCHER)) return disabledMsg(userName, "App Launcher", language)
            val appName = q
                .removePrefix("open ").removePrefix("Open ")
                .removePrefix("launch ").removePrefix("Launch ")
                .removeSuffix(" kholo").removeSuffix(" Kholo")
                .trim()
            if (appName.equals("apps", true) || appName.equals("app drawer", true)) {
                return LocalCommandOutcome(true, "$userName, opening your App Launcher.", "CONNECTOR", "Apps", "APP_LAUNCHER")
            }
            if (appName.isNotBlank()) {
                val res = connectors.launchAppByName(appName)
                if (res.success) {
                    return LocalCommandOutcome(true, "$userName, ${res.message}", "CONNECTOR", res.actionLabel)
                }
            }
        }

        // 12. Check offline greetings
        if (containsAny(lower, "hello", "hi", "hey", "namaste", "assalam", "salam", "नमस्ते", "हैलो")) {
            return LocalCommandOutcome(true, greetingFor(userName, language), "LOCAL")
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
                    "$userName, using skill '${matchedSkill.name}' (Offline):\n${matchedSkill.instructions.take(360)}",
                    "$userName, '${matchedSkill.name}' स्किल (ऑफलाइन):\n${matchedSkill.instructions.take(360)}",
                    "$userName, '${matchedSkill.name}' skill (Offline):\n${matchedSkill.instructions.take(360)}"
                ),
                engineBadge = "SKILL",
                actionLabel = matchedSkill.name
            )
        }

        return LocalCommandOutcome(handled = false, reply = "")
    }

    fun offlineFallbackReply(userName: String, query: String, language: AssistantLanguage): String {
        val q = query.trim()
        // Basic offline math calculator support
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
                    return localized(
                        language,
                        "$userName, the answer is $formatted.",
                        "$userName, इसका उत्तर $formatted है।",
                        "$userName, answer hai $formatted."
                    )
                }
            }
        }

        return localized(
            language,
            "$userName, I am in Offline Local mode right now. I can open apps, toggle flashlight, set alarms/timers, check battery/time, dial calls, launch App Maker or Website Maker, and run saved GitHub skills. Switch to Hybrid AI in Settings for open-ended cloud answers!",
            "$userName, मैं अभी ऑफलाइन लोकल मोड में हूँ। मैं टॉर्च, अलार्म, टाइमर, बैटरी, कॉल, मैसेज, ऐप लॉन्च, App Maker, Website Maker और सेव की गई GitHub स्किल्स चला सकता हूँ।",
            "$userName, abhi main Offline Local mode mein hoon. Main torch, alarm, timer, battery, time, call, WhatsApp, app launch, App Maker, Website Maker aur saved GitHub skills offline chala sakta hoon. Open-ended AI answers ke liye Settings mein Hybrid AI ON karein!"
        )
    }

    fun generateAppOffline(prompt: String, framework: String, userName: String): String {
        val cleanTitle = prompt.trim().ifBlank { "My App" }.take(40)
        val className = cleanTitle.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "GoldyApp" }
            .replaceFirstChar { it.uppercase() }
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
        val safeTitle = prompt.trim().ifBlank { "$userName's Website" }
            .replace("<", "&lt;").replace(">", "&gt;")
        val (bg, surface, ink, accent) = when (stylePreset) {
            "Neon Tech" -> listOf("#070914", "#11162A", "#F4F7FF", "#38BDF8")
            "Warm Business" -> listOf("#FAF7F2", "#FFFFFF", "#1F1D1A", "#262626")
            "Portfolio" -> listOf("#050505", "#111111", "#FFFFFF", "#D4D4D4")
            else -> listOf("#000000", "#0A0A0A", "#FFFFFF", "#FFFFFF")
        }
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$safeTitle</title>
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                body {
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                  background: $bg; color: $ink; line-height: 1.6;
                }
                header {
                  display: flex; justify-content: space-between; align-items: center;
                  padding: 20px 24px; border-bottom: 1px solid rgba(128,128,128,0.2);
                }
                .brand { display: flex; align-items: center; gap: 10px; font-weight: 700; font-size: 18px; }
                .logo {
                  width: 34px; height: 34px; border-radius: 9px; background: #000; color: #fff;
                  display: grid; place-items: center; font-weight: 800; border: 1px solid rgba(255,255,255,0.2);
                }
                .hero { padding: 56px 24px 40px; max-width: 720px; margin: auto; text-align: center; }
                .badge {
                  display: inline-block; padding: 6px 14px; border-radius: 999px;
                  background: rgba(230,195,107,0.14); color: $accent; font-size: 12px; font-weight: 600;
                  margin-bottom: 18px;
                }
                h1 { font-size: clamp(28px, 6vw, 48px); line-height: 1.15; margin-bottom: 16px; }
                p.lead { opacity: 0.78; font-size: 16px; margin-bottom: 28px; }
                .btn {
                  display: inline-block; padding: 14px 28px; border-radius: 12px;
                  background: $accent; color: #000; font-weight: 700; border: none; cursor: pointer;
                }
                .grid {
                  display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
                  gap: 16px; max-width: 900px; margin: 20px auto 48px; padding: 0 24px;
                }
                .card {
                  background: $surface; border: 1px solid rgba(128,128,128,0.18);
                  border-radius: 18px; padding: 22px;
                }
                .card h3 { margin-bottom: 8px; font-size: 17px; color: $accent; }
                footer {
                  text-align: center; padding: 28px 16px; opacity: 0.65; font-size: 13px;
                  border-top: 1px solid rgba(128,128,128,0.16);
                }
              </style>
            </head>
            <body>
              <header>
                <div class="brand"><div class="logo">G</div><span>$safeTitle</span></div>
                <span style="font-size:13px; opacity:0.7;">By $userName</span>
              </header>
              <section class="hero">
                <div class="badge">Built Offline by Goldy Website Maker</div>
                <h1>$safeTitle</h1>
                <p class="lead">Clean, responsive, mobile-ready web experience created for $userName. Customize the sections, colors, and call-to-action anytime.</p>
                <button class="btn" onclick="alert('Hello $userName! Your interactive button works.')">Get Started</button>
              </section>
              <section class="grid">
                <div class="card"><h3>Fast & Responsive</h3><p>Looks sharp across phones, tablets, and desktops automatically.</p></div>
                <div class="card"><h3>Modern Design</h3><p>Balanced typography, clean cards, and high-contrast readability.</p></div>
                <div class="card"><h3>Ready to Share</h3><p>Copy or export this single HTML file anywhere with zero build tools.</p></div>
              </section>
              <footer>Created with Goldy for $userName &bull; $stylePreset Theme</footer>
            </body>
            </html>
        """.trimIndent()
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
}
