package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" or "goldy"
    val text: String,
    val languageCode: String,
    val engineBadge: String, // "LOCAL", "GEMINI", "CONNECTOR", "SKILL"
    val connectorAction: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val category: String, // "BUILT_IN", "GITHUB", "CUSTOM"
    val triggerKeywords: String, // comma-separated
    val instructions: String,
    val sourceUrl: String? = null,
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "connector_configs")
data class ConnectorConfigEntity(
    @PrimaryKey val connectorKey: String,
    val isEnabled: Boolean = true,
    val lastUsedAt: Long = 0L
)

@Entity(tableName = "generated_projects")
data class GeneratedProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "APP" or "WEBSITE"
    val title: String,
    val prompt: String,
    val framework: String,
    val codeContent: String,
    val engineBadge: String, // "GEMINI" or "LOCAL"
    val createdAt: Long = System.currentTimeMillis()
)
