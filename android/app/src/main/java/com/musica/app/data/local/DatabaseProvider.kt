package com.musica.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {

    @Volatile
    private var INSTANCE: MusicaDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `downloaded_songs` (
                    `videoId` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artists` TEXT NOT NULL,
                    `album` TEXT,
                    `duration` TEXT,
                    `thumbnail` TEXT,
                    `filePath` TEXT NOT NULL,
                    `fileSizeBytes` INTEGER NOT NULL,
                    `downloadedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`videoId`)
                )
                """.trimIndent()
            )
        }
    }

    fun getDatabase(context: Context): MusicaDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                MusicaDatabase::class.java,
                "musica.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
                .also {
                    INSTANCE = it
                }
        }
    }
}