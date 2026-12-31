package com.example.data.repository

import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConnectorConfigEntity
import com.example.data.local.GeneratedProjectEntity
import com.example.data.local.GoldyDatabase
import com.example.data.local.SkillEntity
import kotlinx.coroutines.flow.Flow

class GoldyRepository(private val db: GoldyDatabase) {
    val messages: Flow<List<ChatMessageEntity>> = db.chatDao().observeMessages()
    val skills: Flow<List<SkillEntity>> = db.skillDao().observeSkills()
    val connectorConfigs: Flow<List<ConnectorConfigEntity>> = db.connectorConfigDao().observeConfigs()
    val projects: Flow<List<GeneratedProjectEntity>> = db.generatedProjectDao().observeProjects()

    suspend fun seedBuiltInSkillsIfNeeded() {
        if (db.skillDao().count() > 0) return
        val defaults = listOf(
            SkillEntity(
                name = "App Maker",
                description = "Generates Android Kotlin/Compose, Flutter, or React Native starter apps & architecture blueprints.",
                category = "BUILT_IN",
                triggerKeywords = "make app,build app,create app,app maker,app banao,ऐप बनाओ",
                instructions = "Act as a senior mobile architect. Produce clean, ready-to-paste starter code and screen structure for the requested app idea.",
                isEnabled = true,
                isBuiltIn = true
            ),
            SkillEntity(
                name = "Website Maker",
                description = "Creates single-file responsive HTML/CSS/JS websites with live preview inside Goldy.",
                category = "BUILT_IN",
                triggerKeywords = "make website,build website,create website,website maker,website banao,वेबसाइट बनाओ",
                instructions = "Produce a complete, responsive, modern single-file HTML5 document with embedded CSS and JavaScript ready for live WebView preview.",
                isEnabled = true,
                isBuiltIn = true
            ),
            SkillEntity(
                name = "Translator EN ↔ HI",
                description = "Translates text cleanly between English, Hindi, and natural Hinglish.",
                category = "BUILT_IN",
                triggerKeywords = "translate,anuvad,meaning in hindi,english to hindi,hindi to english,hinglish mein",
                instructions = "Translate naturally preserving tone and nuance across English, Hindi (Devanagari), and Hinglish.",
                isEnabled = true,
                isBuiltIn = true
            ),
            SkillEntity(
                name = "Message Writer",
                description = "Drafts WhatsApp replies, emails, and professional messages ready to send.",
                category = "BUILT_IN",
                triggerKeywords = "write message,draft email,reply likho,message likho,whatsapp draft,ईमेल लिखो",
                instructions = "Draft concise, polite, ready-to-send messages or emails tailored to the requested tone and language.",
                isEnabled = true,
                isBuiltIn = true
            ),
            SkillEntity(
                name = "Study Tutor",
                description = "Explains coding, science, math, and general topics step-by-step simply.",
                category = "BUILT_IN",
                triggerKeywords = "explain,teach me,samjhao,kya hota hai,step by step,समझाओ",
                instructions = "Explain complex concepts clearly using simple analogies, examples, and short structured steps.",
                isEnabled = true,
                isBuiltIn = true
            ),
            SkillEntity(
                name = "Daily Planner",
                description = "Organizes your day into focused time blocks and actionable checklists.",
                category = "BUILT_IN",
                triggerKeywords = "plan my day,schedule,routine banao,daily plan,time table",
                instructions = "Create a realistic, prioritized daily schedule with breaks and clear milestones.",
                isEnabled = true,
                isBuiltIn = true
            )
        )
        db.skillDao().insertAll(defaults)
    }

    suspend fun addMessage(
        role: String,
        text: String,
        languageCode: String,
        engineBadge: String,
        connectorAction: String? = null
    ): Long = db.chatDao().insert(
        ChatMessageEntity(
            role = role,
            text = text,
            languageCode = languageCode,
            engineBadge = engineBadge,
            connectorAction = connectorAction
        )
    )

    suspend fun deleteMessage(id: Long) = db.chatDao().deleteById(id)

    suspend fun clearChat() = db.chatDao().clearAll()

    suspend fun getEnabledSkills(): List<SkillEntity> = db.skillDao().getEnabledSkills()

    suspend fun addSkill(skill: SkillEntity): Long = db.skillDao().insert(skill)

    suspend fun setSkillEnabled(id: Long, enabled: Boolean) = db.skillDao().setEnabled(id, enabled)

    suspend fun deleteCustomSkill(id: Long) = db.skillDao().deleteCustomSkill(id)

    suspend fun setConnectorEnabled(key: String, enabled: Boolean) {
        db.connectorConfigDao().upsert(
            ConnectorConfigEntity(
                connectorKey = key,
                isEnabled = enabled,
                lastUsedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markConnectorUsed(key: String) {
        val current = db.connectorConfigDao().isEnabled(key) ?: true
        db.connectorConfigDao().upsert(
            ConnectorConfigEntity(
                connectorKey = key,
                isEnabled = current,
                lastUsedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun isConnectorEnabled(key: String): Boolean =
        db.connectorConfigDao().isEnabled(key) ?: true

    suspend fun saveProject(project: GeneratedProjectEntity): Long =
        db.generatedProjectDao().insert(project)

    suspend fun getProject(id: Long): GeneratedProjectEntity? =
        db.generatedProjectDao().getById(id)

    suspend fun deleteProject(id: Long) = db.generatedProjectDao().deleteById(id)

    suspend fun clearProjects() = db.generatedProjectDao().clearAll()
}
