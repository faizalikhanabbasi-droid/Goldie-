package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        SkillEntity::class,
        ConnectorConfigEntity::class,
        GeneratedProjectEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GoldyDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun skillDao(): SkillDao
    abstract fun connectorConfigDao(): ConnectorConfigDao
    abstract fun generatedProjectDao(): GeneratedProjectDao

    companion object {
        @Volatile
        private var INSTANCE: GoldyDatabase? = null

        fun getInstance(context: Context): GoldyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GoldyDatabase::class.java,
                    "goldy_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
    }
}
