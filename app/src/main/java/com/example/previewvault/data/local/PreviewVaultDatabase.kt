package com.example.previewvault.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [CapturedMessageEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class PreviewVaultDatabase : RoomDatabase() {
    abstract fun capturedMessageDao(): CapturedMessageDao

    companion object {
        const val FILE_NAME = "previewvault.db"

        /**
         * Named migrations go here when the schema changes. `fallbackToDestructiveMigration` is
         * intentionally NOT used: the saved history must never be silently wiped by an app update.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun create(context: Context): PreviewVaultDatabase =
            Room.databaseBuilder(context.applicationContext, PreviewVaultDatabase::class.java, FILE_NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
