package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ScanSessionEntity::class, DeviceNoteEntity::class, WifiApEntity::class],
    version = 2,
    exportSchema = false
)
abstract class WireScopeDatabase : RoomDatabase() {
    abstract fun wireScopeDao(): WireScopeDao

    companion object {
        @Volatile
        private var instance: WireScopeDatabase? = null

        fun getInstance(context: Context): WireScopeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WireScopeDatabase::class.java,
                    "wirescope_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
