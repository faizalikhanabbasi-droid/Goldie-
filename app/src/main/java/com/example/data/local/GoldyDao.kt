package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface SkillDao {
    @Query("SELECT * FROM skills ORDER BY isBuiltIn DESC, createdAt DESC")
    fun observeSkills(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills WHERE isEnabled = 1")
    suspend fun getEnabledSkills(): List<SkillEntity>

    @Query("SELECT COUNT(*) FROM skills")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(skill: SkillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(skills: List<SkillEntity>)

    @Update
    suspend fun update(skill: SkillEntity)

    @Query("UPDATE skills SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM skills WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomSkill(id: Long)
}

@Dao
interface ConnectorConfigDao {
    @Query("SELECT * FROM connector_configs")
    fun observeConfigs(): Flow<List<ConnectorConfigEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: ConnectorConfigEntity)

    @Query("SELECT isEnabled FROM connector_configs WHERE connectorKey = :key")
    suspend fun isEnabled(key: String): Boolean?
}

@Dao
interface GeneratedProjectDao {
    @Query("SELECT * FROM generated_projects ORDER BY createdAt DESC")
    fun observeProjects(): Flow<List<GeneratedProjectEntity>>

    @Query("SELECT * FROM generated_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): GeneratedProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: GeneratedProjectEntity): Long

    @Query("DELETE FROM generated_projects WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM generated_projects")
    suspend fun clearAll()
}
